package com.fixnow.app.data.remote.media;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fixnow.app.BuildConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Tải ảnh/video trực tiếp lên Cloudinary qua OkHttp Multipart HTTP POST với timeout rõ ràng.
 * Tránh dùng WorkManager của Cloudinary MediaManager (dễ bị treo vĩnh viễn ở trạng thái
 * onReschedule / backoff 120s hoặc bị ROM Android tối ưu pin trì hoãn trên mạng 4G).
 */
public class CloudinaryUploader {

    public static final long MAX_VIDEO_SIZE_BYTES = 25L * 1024L * 1024L;

    private static volatile Context appContext;

    private static final ExecutorService UPLOAD_EXECUTOR = Executors.newFixedThreadPool(2);

    private static final OkHttpClient IMAGE_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build();

    private static final OkHttpClient VIDEO_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(75, TimeUnit.SECONDS)
            .build();

    public interface Callback {
        void onSuccess(String secureUrl, String publicId);
        void onProgress(long bytes, long totalBytes);
        void onError(String error);
    }

    public static final class UploadResult {
        @Nullable
        public final String secureUrl;
        @Nullable
        public final String publicId;
        @Nullable
        public final String errorMessage;

        public UploadResult(@Nullable String secureUrl,
                            @Nullable String publicId,
                            @Nullable String errorMessage) {
            this.secureUrl = secureUrl;
            this.publicId = publicId;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() {
            return secureUrl != null && !secureUrl.trim().isEmpty();
        }
    }

    public static void init(@Nullable Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
        }
    }

    public static boolean isVideoSizeAllowed(long sizeBytes) {
        return sizeBytes > 0 && sizeBytes <= MAX_VIDEO_SIZE_BYTES;
    }

    @NonNull
    public static String getCloudName() {
        String cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME;
        if (cloudName == null || cloudName.trim().isEmpty()) {
            return "fixnow";
        }
        return cloudName.trim();
    }

    @NonNull
    public static String getUploadPreset() {
        String preset = BuildConfig.CLOUDINARY_UPLOAD_PRESET;
        if (preset == null || preset.trim().isEmpty()) {
            return "fixnow_unsigned";
        }
        return preset.trim();
    }

    @NonNull
    public static String buildUploadUrl(@NonNull String cloudName, @NonNull String resourceType) {
        String safeCloud = cloudName.trim().isEmpty() ? "fixnow" : cloudName.trim();
        String safeType = "video".equalsIgnoreCase(resourceType) ? "video" : "image";
        return "https://api.cloudinary.com/v1_1/" + safeCloud + "/" + safeType + "/upload";
    }

    @NonNull
    public static UploadResult parseCloudinaryResponseJson(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) {
            return new UploadResult(null, null, "Phản hồi rỗng từ Cloudinary");
        }
        try {
            JsonElement rootEl = JsonParser.parseString(json);
            if (!rootEl.isJsonObject()) {
                return new UploadResult(null, null, "Định dạng phản hồi Cloudinary không hợp lệ");
            }
            JsonObject root = rootEl.getAsJsonObject();
            if (root.has("secure_url") && !root.get("secure_url").isJsonNull()) {
                String secureUrl = root.get("secure_url").getAsString().trim();
                String publicId = (root.has("public_id") && !root.get("public_id").isJsonNull())
                        ? root.get("public_id").getAsString().trim()
                        : "";
                if (!secureUrl.isEmpty()) {
                    return new UploadResult(secureUrl, publicId, null);
                }
            }
            if (root.has("error") && root.get("error").isJsonObject()) {
                JsonObject errObj = root.getAsJsonObject("error");
                if (errObj.has("message") && !errObj.get("message").isJsonNull()) {
                    return new UploadResult(null, null, errObj.get("message").getAsString().trim());
                }
            }
            return new UploadResult(null, null, "Không nhận được liên kết tệp từ Cloudinary");
        } catch (Exception e) {
            return new UploadResult(null, null, "Lỗi đọc phản hồi Cloudinary");
        }
    }

    public static void uploadImage(@Nullable Uri uri, @Nullable Callback callback) {
        uploadUriInternal(appContext, uri, "image", "image/jpeg", ".jpg", IMAGE_HTTP_CLIENT, callback);
    }

    public static void uploadFile(@Nullable File file, @Nullable Callback callback) {
        if (file == null || !file.exists() || !file.isFile() || file.length() <= 0) {
            notifyError(callback, "Không tìm thấy tệp ảnh hợp lệ để tải lên");
            return;
        }
        UPLOAD_EXECUTOR.execute(() -> executeMultipartUpload(
                file,
                "image",
                "image/jpeg",
                IMAGE_HTTP_CLIENT,
                callback,
                false
        ));
    }

    public static void uploadVideo(@Nullable Uri uri, @Nullable Callback callback) {
        uploadUriInternal(appContext, uri, "video", "video/mp4", ".mp4", VIDEO_HTTP_CLIENT, callback);
    }

    private static void uploadUriInternal(@Nullable Context context,
                                          @Nullable Uri uri,
                                          @NonNull String resourceType,
                                          @NonNull String fallbackMimeType,
                                          @NonNull String tempSuffix,
                                          @NonNull OkHttpClient client,
                                          @Nullable Callback callback) {
        if (uri == null) {
            notifyError(callback, "Không tìm thấy tệp phương tiện để tải lên");
            return;
        }
        if (context == null) {
            notifyError(callback, "Dịch vụ tải phương tiện chưa được khởi tạo");
            return;
        }
        UPLOAD_EXECUTOR.execute(() -> {
            File tempFile = null;
            try {
                String mimeType = context.getContentResolver().getType(uri);
                if (mimeType == null || mimeType.trim().isEmpty()) {
                    mimeType = fallbackMimeType;
                }
                tempFile = copyUriToTempFile(context, uri, tempSuffix);
                if (tempFile == null || tempFile.length() <= 0) {
                    notifyError(callback, "Không thể đọc dữ liệu tệp đã chọn");
                    return;
                }
                if ("video".equals(resourceType) && !isVideoSizeAllowed(tempFile.length())) {
                    deleteQuietly(tempFile);
                    notifyError(callback, "Video vượt quá giới hạn 25MB");
                    return;
                }
                executeMultipartUpload(tempFile, resourceType, mimeType, client, callback, true);
            } catch (Throwable t) {
                deleteQuietly(tempFile);
                String msg = t.getMessage() != null && !t.getMessage().trim().isEmpty()
                        ? t.getMessage().trim()
                        : "Tải phương tiện lên Cloudinary thất bại";
                notifyError(callback, msg);
            }
        });
    }

    private static void executeMultipartUpload(@NonNull File file,
                                               @NonNull String resourceType,
                                               @NonNull String mimeType,
                                               @NonNull OkHttpClient client,
                                               @Nullable Callback callback,
                                               boolean deleteAfterUpload) {
        try {
            String url = buildUploadUrl(getCloudName(), resourceType);
            String preset = getUploadPreset();
            MediaType mediaType = MediaType.parse(mimeType);
            if (mediaType == null) {
                mediaType = MediaType.parse("application/octet-stream");
            }

            MultipartBody requestBody = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("upload_preset", preset)
                    .addFormDataPart("file", file.getName(), RequestBody.create(file, mediaType))
                    .build();

            Request request = new Request.Builder()
                    .url(url)
                    .post(requestBody)
                    .build();

            try (Response response = client.newCall(request).execute()) {
                ResponseBody responseBody = response.body();
                String bodyStr = responseBody != null ? responseBody.string() : "";
                UploadResult parsed = parseCloudinaryResponseJson(bodyStr);
                if (response.isSuccessful() && parsed.isSuccess()) {
                    notifySuccess(callback, parsed.secureUrl, parsed.publicId != null ? parsed.publicId : "");
                } else {
                    String err = (parsed.errorMessage != null && !parsed.errorMessage.isEmpty())
                            ? parsed.errorMessage
                            : ("Lỗi Cloudinary HTTP " + response.code());
                    notifyError(callback, err);
                }
            }
        } catch (Throwable t) {
            String msg = t.getMessage() != null && !t.getMessage().trim().isEmpty()
                    ? t.getMessage().trim()
                    : "Kết nối tải tệp lên Cloudinary thất bại hoặc quá thời gian";
            notifyError(callback, msg);
        } finally {
            if (deleteAfterUpload) {
                deleteQuietly(file);
            }
        }
    }

    @Nullable
    private static File copyUriToTempFile(@NonNull Context context,
                                          @NonNull Uri uri,
                                          @NonNull String suffix) throws IOException {
        File tempFile = File.createTempFile("fixnow_cld_", suffix, context.getCacheDir());
        try (InputStream is = context.getContentResolver().openInputStream(uri);
             FileOutputStream fos = new FileOutputStream(tempFile)) {
            if (is == null) {
                deleteQuietly(tempFile);
                return null;
            }
            byte[] buffer = new byte[16 * 1024];
            long total = 0;
            int read;
            while ((read = is.read(buffer)) != -1) {
                fos.write(buffer, 0, read);
                total += read;
                if (total > MAX_VIDEO_SIZE_BYTES + 1024L) {
                    break;
                }
            }
            fos.flush();
            return tempFile;
        } catch (IOException e) {
            deleteQuietly(tempFile);
            throw e;
        }
    }

    private static void deleteQuietly(@Nullable File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static void notifySuccess(@Nullable Callback callback,
                                      @NonNull String secureUrl,
                                      @NonNull String publicId) {
        if (callback == null) {
            return;
        }
        dispatchMain(() -> callback.onSuccess(secureUrl, publicId));
    }

    private static void notifyError(@Nullable Callback callback, @NonNull String error) {
        if (callback == null) {
            return;
        }
        dispatchMain(() -> callback.onError(error));
    }

    private static void dispatchMain(@NonNull Runnable runnable) {
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            runnable.run();
        } else {
            new Handler(mainLooper).post(runnable);
        }
    }
}
