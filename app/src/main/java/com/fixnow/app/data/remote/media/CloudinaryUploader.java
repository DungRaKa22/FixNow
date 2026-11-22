package com.fixnow.app.data.remote.media;

import android.net.Uri;

import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.fixnow.app.BuildConfig;

import java.io.File;
import java.util.Map;

public class CloudinaryUploader {

    public static final long MAX_VIDEO_SIZE_BYTES = 25L * 1024L * 1024L;

    public interface Callback {
        void onSuccess(String secureUrl, String publicId);
        void onProgress(long bytes, long totalBytes);
        void onError(String error);
    }

    public static boolean isVideoSizeAllowed(long sizeBytes) {
        return sizeBytes > 0 && sizeBytes <= MAX_VIDEO_SIZE_BYTES;
    }

    public static String getUploadPreset() {
        String preset = BuildConfig.CLOUDINARY_UPLOAD_PRESET;
        if (preset == null || preset.trim().isEmpty()) {
            return "fixnow_unsigned";
        }
        return preset;
    }

    public static void uploadImage(Uri uri, Callback callback) {
        String preset = getUploadPreset();
        MediaManager.get().upload(uri)
                .unsigned(preset)
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        if (callback != null) {
                            callback.onProgress(bytes, totalBytes);
                        }
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        if (callback != null) {
                            String secureUrl = resultData != null && resultData.get("secure_url") != null
                                    ? resultData.get("secure_url").toString()
                                    : "";
                            String publicId = resultData != null && resultData.get("public_id") != null
                                    ? resultData.get("public_id").toString()
                                    : "";
                            callback.onSuccess(secureUrl, publicId);
                        }
                    }

                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        if (callback != null) {
                            String msg = error != null ? error.getDescription() : "Tải ảnh lên Cloudinary thất bại";
                            callback.onError(msg);
                        }
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                    }
                })
                .dispatch();
    }

    public static void uploadFile(File file, Callback callback) {
        String preset = getUploadPreset();
        MediaManager.get().upload(file.getAbsolutePath())
                .unsigned(preset)
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        if (callback != null) {
                            callback.onProgress(bytes, totalBytes);
                        }
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        if (callback != null) {
                            String secureUrl = resultData != null && resultData.get("secure_url") != null
                                    ? resultData.get("secure_url").toString()
                                    : "";
                            String publicId = resultData != null && resultData.get("public_id") != null
                                    ? resultData.get("public_id").toString()
                                    : "";
                            callback.onSuccess(secureUrl, publicId);
                        }
                    }

                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        if (callback != null) {
                            String msg = error != null ? error.getDescription() : "Tải tệp lên Cloudinary thất bại";
                            callback.onError(msg);
                        }
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                    }
                })
                .dispatch();
    }

    public static void uploadVideo(Uri uri, Callback callback) {
        if (uri == null) {
            if (callback != null) {
                callback.onError("Không tìm thấy tệp video để tải lên");
            }
            return;
        }
        String preset = getUploadPreset();
        MediaManager.get().upload(uri)
                .unsigned(preset)
                .option("resource_type", "video")
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        if (callback != null) {
                            callback.onProgress(bytes, totalBytes);
                        }
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        if (callback != null) {
                            String secureUrl = resultData != null && resultData.get("secure_url") != null
                                    ? resultData.get("secure_url").toString()
                                    : "";
                            String publicId = resultData != null && resultData.get("public_id") != null
                                    ? resultData.get("public_id").toString()
                                    : "";
                            callback.onSuccess(secureUrl, publicId);
                        }
                    }

                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        if (callback != null) {
                            String msg = error != null ? error.getDescription() : "Tải video lên Cloudinary thất bại";
                            callback.onError(msg);
                        }
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                    }
                })
                .dispatch();
    }
}
