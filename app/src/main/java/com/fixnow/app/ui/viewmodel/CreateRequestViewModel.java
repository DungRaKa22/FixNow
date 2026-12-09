package com.fixnow.app.ui.viewmodel;

import android.content.Context;
import android.net.Uri;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.remote.ai.AiDiagnosticService;
import com.fixnow.app.data.remote.ai.AiProviderManager;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.remote.media.MediaCompressor;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ViewModel cho luồng nén ảnh, chẩn đoán AI Vision và tạo yêu cầu sửa chữa.
 */
public class CreateRequestViewModel extends ViewModel {

    public interface ImageEncoder {
        String encodeToBase64(Context appContext, Uri uri) throws IOException;
    }

    public interface ImageFileCompressor {
        File compressToTempFile(Context appContext, Uri uri) throws IOException;
    }

    public interface ImageUploader {
        void uploadFile(File file, CloudinaryUploader.Callback callback);
    }

    public interface VideoUploader {
        void uploadVideo(Uri uri, CloudinaryUploader.Callback callback);
    }

    private final AuthRepository authRepository;
    private final RepairRepository repairRepository;
    private final AiDiagnosticService aiDiagnosticService;
    private final ImageEncoder imageEncoder;
    private final ImageFileCompressor imageFileCompressor;
    private final ImageUploader imageUploader;
    private final VideoUploader videoUploader;
    private final Executor backgroundExecutor;

    private final MutableLiveData<NguoiDung> userProfile = new MutableLiveData<>();
    private final MutableLiveData<String> base64Image = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isAiScanning = new MutableLiveData<>(false);
    private final MutableLiveData<KetQuaChanDoanAi> aiResult = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isSubmitting = new MutableLiveData<>(false);
    private final MutableLiveData<String> createdRequestId = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final MutableLiveData<String> descriptionError = new MutableLiveData<>();
    private final MutableLiveData<String> addressError = new MutableLiveData<>();

    private final AtomicInteger imageGeneration = new AtomicInteger(0);
    private final ScheduledExecutorService timeoutScheduler = Executors.newSingleThreadScheduledExecutor();
    private long firestoreTimeoutMs = 25_000L;
    private boolean isPreloadingProfile = false;

    public CreateRequestViewModel() {
        this(
                AuthRepository.getInstance(),
                RepairRepository.getInstance(),
                AiProviderManager.getInstance(),
                (appContext, uri) -> {
                    if (appContext == null || uri == null) {
                        throw new IOException("Thiếu ngữ cảnh hoặc ảnh để nén");
                    }
                    return MediaCompressor.compressImageToBase64(
                            appContext,
                            uri,
                            MediaCompressor.DEFAULT_MAX_WIDTH,
                            MediaCompressor.DEFAULT_MAX_HEIGHT,
                            MediaCompressor.DEFAULT_JPEG_QUALITY
                    );
                },
                (appContext, uri) -> {
                    if (appContext == null || uri == null) {
                        throw new IOException("Thiếu ngữ cảnh hoặc ảnh để tải lên");
                    }
                    File tempFile = File.createTempFile("fixnow_upload_", ".jpg", appContext.getCacheDir());
                    return MediaCompressor.compressImageToFile(
                            appContext,
                            uri,
                            tempFile,
                            MediaCompressor.DEFAULT_MAX_WIDTH,
                            MediaCompressor.DEFAULT_MAX_HEIGHT,
                            MediaCompressor.DEFAULT_JPEG_QUALITY
                    );
                },
                CloudinaryUploader::uploadFile,
                CloudinaryUploader::uploadVideo,
                Executors.newFixedThreadPool(2)
        );
    }

    public CreateRequestViewModel(@NonNull AuthRepository authRepository,
                                  @NonNull RepairRepository repairRepository,
                                  @NonNull AiDiagnosticService aiDiagnosticService,
                                  @NonNull ImageEncoder imageEncoder,
                                  @NonNull ImageFileCompressor imageFileCompressor,
                                  @NonNull ImageUploader imageUploader,
                                  @NonNull Executor backgroundExecutor) {
        this(
                authRepository,
                repairRepository,
                aiDiagnosticService,
                imageEncoder,
                imageFileCompressor,
                imageUploader,
                CloudinaryUploader::uploadVideo,
                backgroundExecutor
        );
    }

    public CreateRequestViewModel(@NonNull AuthRepository authRepository,
                                  @NonNull RepairRepository repairRepository,
                                  @NonNull AiDiagnosticService aiDiagnosticService,
                                  @NonNull ImageEncoder imageEncoder,
                                  @NonNull ImageFileCompressor imageFileCompressor,
                                  @NonNull ImageUploader imageUploader,
                                  @NonNull VideoUploader videoUploader,
                                  @NonNull Executor backgroundExecutor) {
        this.authRepository = authRepository;
        this.repairRepository = repairRepository;
        this.aiDiagnosticService = aiDiagnosticService;
        this.imageEncoder = imageEncoder;
        this.imageFileCompressor = imageFileCompressor;
        this.imageUploader = imageUploader;
        this.videoUploader = videoUploader;
        this.backgroundExecutor = backgroundExecutor;
    }

    public LiveData<NguoiDung> getUserProfile() {
        return userProfile;
    }

    public LiveData<String> getBase64Image() {
        return base64Image;
    }

    public LiveData<Boolean> getIsAiScanning() {
        return isAiScanning;
    }

    public LiveData<KetQuaChanDoanAi> getAiResult() {
        return aiResult;
    }

    public LiveData<Boolean> getIsSubmitting() {
        return isSubmitting;
    }

    public LiveData<String> getCreatedRequestId() {
        return createdRequestId;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public LiveData<String> getDescriptionError() {
        return descriptionError;
    }

    public LiveData<String> getAddressError() {
        return addressError;
    }

    public void preloadUserProfile() {
        if (isPreloadingProfile || userProfile.getValue() != null) {
            return;
        }
        if (authRepository.getCurrentUserId() == null) {
            return;
        }
        isPreloadingProfile = true;
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                isPreloadingProfile = false;
                if (user != null) {
                    updateLiveData(userProfile, user);
                }
            }

            @Override
            public void onError(Exception exception) {
                isPreloadingProfile = false;
            }
        });
    }

    public void processSelectedImage(@Nullable Context context, @Nullable Uri uri) {
        final int token = imageGeneration.incrementAndGet();
        updateLiveData(base64Image, null);

        if (!hasSelectedImage(uri)) {
            return;
        }

        final Context appContext = context != null ? context.getApplicationContext() : null;
        backgroundExecutor.execute(() -> {
            try {
                String encoded = imageEncoder.encodeToBase64(appContext, uri);
                if (imageGeneration.get() == token) {
                    updateLiveData(base64Image, encoded);
                }
            } catch (Exception ignored) {
                // Giữ null để người dùng vẫn có thể thử nén lại khi bấm chẩn đoán
            }
        });
    }

    public void diagnoseIssue(@Nullable Context context,
                              @Nullable Uri imageUri,
                              @Nullable String description) {
        String trimmedDesc = description != null ? description.trim() : "";
        String currentBase64 = base64Image.getValue();
        boolean hasImage = hasSelectedImage(imageUri);

        if ((currentBase64 == null || currentBase64.isEmpty()) && !hasImage && trimmedDesc.isEmpty()) {
            updateLiveData(toastMessage, "Vui lòng chụp ảnh sự cố hoặc nhập mô tả để AI chẩn đoán");
            return;
        }

        if (Boolean.TRUE.equals(isAiScanning.getValue())) {
            return;
        }

        updateLiveData(isAiScanning, true);

        if ((currentBase64 == null || currentBase64.isEmpty()) && hasImage) {
            final Context appContext = context != null ? context.getApplicationContext() : null;
            final int token = imageGeneration.incrementAndGet();
            backgroundExecutor.execute(() -> {
                String encoded = null;
                try {
                    encoded = imageEncoder.encodeToBase64(appContext, imageUri);
                    if (imageGeneration.get() == token) {
                        updateLiveData(base64Image, encoded);
                    }
                } catch (Exception ignored) {
                    // Tiếp tục chẩn đoán dựa trên mô tả nếu không đọc được ảnh
                }
                invokeAiDiagnosticService(encoded, trimmedDesc);
            });
        } else {
            invokeAiDiagnosticService(currentBase64, trimmedDesc);
        }
    }

    private void invokeAiDiagnosticService(@Nullable String encodedImage, String description) {
        try {
            aiDiagnosticService.diagnoseIssue(encodedImage, description, new AiDiagnosticService.Callback() {
                @Override
                public void onSuccess(KetQuaChanDoanAi result) {
                    updateLiveData(isAiScanning, false);
                    updateLiveData(aiResult, result);
                }

                @Override
                public void onError(Exception error) {
                    updateLiveData(isAiScanning, false);
                    String msg = (error != null && error.getMessage() != null && !error.getMessage().trim().isEmpty())
                            ? error.getMessage()
                            : "Không thể phân tích";
                    updateLiveData(toastMessage, "AI gặp lỗi: " + msg);
                }
            });
        } catch (Exception error) {
            updateLiveData(isAiScanning, false);
            String msg = error.getMessage() != null && !error.getMessage().trim().isEmpty()
                    ? error.getMessage()
                    : "Không thể phân tích";
            updateLiveData(toastMessage, "AI gặp lỗi: " + msg);
        }
    }

    public void submitRequest(@Nullable Context context,
                              @Nullable Uri imageUri,
                              @Nullable String description,
                              @Nullable String address,
                              double lat,
                              double lng,
                              @Nullable String preselectedCategory) {
        submitRequest(context, imageUri, description, address, lat, lng, preselectedCategory, null);
    }

    public void submitRequest(@Nullable Context context,
                              @Nullable Uri imageUri,
                              @Nullable String description,
                              @Nullable String address,
                              double lat,
                              double lng,
                              @Nullable String preselectedCategory,
                              @Nullable Uri videoUri) {
        String trimmedDesc = description != null ? description.trim() : "";
        String trimmedAddress = address != null ? address.trim() : "";

        clearErrors();

        if (trimmedDesc.isEmpty()) {
            updateLiveData(descriptionError, "Vui lòng mô tả sự cố");
            return;
        }

        if (trimmedAddress.isEmpty()) {
            updateLiveData(addressError, "Vui lòng nhập địa chỉ sửa chữa");
            return;
        }

        if (Boolean.TRUE.equals(isSubmitting.getValue())) {
            return;
        }

        if (context != null) {
            CloudinaryUploader.init(context);
        }

        updateLiveData(isSubmitting, true);

        if (hasSelectedImage(imageUri)) {
            final Context appContext = context != null ? context.getApplicationContext() : null;
            backgroundExecutor.execute(() -> {
                try {
                    File tempFile = imageFileCompressor.compressToTempFile(appContext, imageUri);
                    if (tempFile == null) {
                        uploadVideoThenCreateRequest(trimmedDesc, trimmedAddress, lat, lng, preselectedCategory, "", videoUri);
                        return;
                    }
                    imageUploader.uploadFile(tempFile, new CloudinaryUploader.Callback() {
                        @Override
                        public void onSuccess(String secureUrl, String publicId) {
                            String safeUrl = secureUrl != null ? secureUrl : "";
                            uploadVideoThenCreateRequest(trimmedDesc, trimmedAddress, lat, lng, preselectedCategory, safeUrl, videoUri);
                        }

                        @Override
                        public void onProgress(long bytes, long totalBytes) {
                        }

                        @Override
                        public void onError(String error) {
                            updateLiveData(toastMessage, "Tải ảnh không thành công, tiếp tục đăng đơn...");
                            uploadVideoThenCreateRequest(trimmedDesc, trimmedAddress, lat, lng, preselectedCategory, "", videoUri);
                        }
                    });
                } catch (Throwable e) {
                    updateLiveData(toastMessage, "Tải ảnh không thành công, tiếp tục đăng đơn...");
                    uploadVideoThenCreateRequest(trimmedDesc, trimmedAddress, lat, lng, preselectedCategory, "", videoUri);
                }
            });
        } else {
            uploadVideoThenCreateRequest(trimmedDesc, trimmedAddress, lat, lng, preselectedCategory, "", videoUri);
        }
    }

    private void uploadVideoThenCreateRequest(String description,
                                              String address,
                                              double lat,
                                              double lng,
                                              @Nullable String preselectedCategory,
                                              String imageUrl,
                                              @Nullable Uri videoUri) {
        if (hasSelectedVideo(videoUri)) {
            try {
                videoUploader.uploadVideo(videoUri, new CloudinaryUploader.Callback() {
                    @Override
                    public void onSuccess(String secureUrl, String publicId) {
                        String safeVideoUrl = secureUrl != null ? secureUrl : "";
                        resolveProfileAndCreateRequest(description, address, lat, lng, preselectedCategory, imageUrl, safeVideoUrl);
                    }

                    @Override
                    public void onProgress(long bytes, long totalBytes) {
                    }

                    @Override
                    public void onError(String error) {
                        updateLiveData(toastMessage, "Tải video không thành công, tiếp tục đăng đơn...");
                        resolveProfileAndCreateRequest(description, address, lat, lng, preselectedCategory, imageUrl, "");
                    }
                });
            } catch (Throwable e) {
                updateLiveData(toastMessage, "Tải video không thành công, tiếp tục đăng đơn...");
                resolveProfileAndCreateRequest(description, address, lat, lng, preselectedCategory, imageUrl, "");
            }
        } else {
            resolveProfileAndCreateRequest(description, address, lat, lng, preselectedCategory, imageUrl, "");
        }
    }

    private void resolveProfileAndCreateRequest(String description,
                                                String address,
                                                double lat,
                                                double lng,
                                                @Nullable String preselectedCategory,
                                                String imageUrl,
                                                String videoUrl) {
        NguoiDung cached = userProfile.getValue();
        if (cached != null) {
            createFirestoreRequest(cached, description, address, lat, lng, preselectedCategory, imageUrl, videoUrl);
            return;
        }

        if (authRepository.getCurrentUserId() == null) {
            createFirestoreRequest(null, description, address, lat, lng, preselectedCategory, imageUrl, videoUrl);
            return;
        }

        final AtomicBoolean profileDone = new AtomicBoolean(false);
        final ScheduledFuture<?> profileTimeoutTask = scheduleGuard(Math.min(firestoreTimeoutMs, 10_000L), () -> {
            if (profileDone.compareAndSet(false, true)) {
                createFirestoreRequest(null, description, address, lat, lng, preselectedCategory, imageUrl, videoUrl);
            }
        });

        try {
            authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
                @Override
                public void onSuccess(NguoiDung user) {
                    cancelQuietly(profileTimeoutTask);
                    if (!profileDone.compareAndSet(false, true)) {
                        return;
                    }
                    if (user != null) {
                        updateLiveData(userProfile, user);
                    }
                    createFirestoreRequest(user, description, address, lat, lng, preselectedCategory, imageUrl, videoUrl);
                }

                @Override
                public void onError(Exception exception) {
                    cancelQuietly(profileTimeoutTask);
                    if (!profileDone.compareAndSet(false, true)) {
                        return;
                    }
                    createFirestoreRequest(null, description, address, lat, lng, preselectedCategory, imageUrl, videoUrl);
                }
            });
        } catch (Throwable ignored) {
            cancelQuietly(profileTimeoutTask);
            if (profileDone.compareAndSet(false, true)) {
                createFirestoreRequest(null, description, address, lat, lng, preselectedCategory, imageUrl, videoUrl);
            }
        }
    }

    private void createFirestoreRequest(@Nullable NguoiDung user,
                                        String description,
                                        String address,
                                        double lat,
                                        double lng,
                                        @Nullable String preselectedCategory,
                                        String imageUrl,
                                        String videoUrl) {
        final AtomicBoolean submitDone = new AtomicBoolean(false);
        ScheduledFuture<?> submitTimeoutTask = null;
        try {
            YeuCauSuaChua req = new YeuCauSuaChua();
            req.setMoTaSuCo(description);
            req.setDiaChiText(address);

            double safeLat = isValidCoordinate(lat, -90.0, 90.0) ? lat : LocationHelper.DEFAULT_LAT;
            double safeLng = isValidCoordinate(lng, -180.0, 180.0) ? lng : LocationHelper.DEFAULT_LNG;
            req.setViDo(safeLat);
            req.setKinhDo(safeLng);

            if (imageUrl != null && !imageUrl.isEmpty()) {
                req.setDanhSachAnh(Collections.singletonList(imageUrl));
            }
            req.setVideoUrl(videoUrl != null ? videoUrl : "");

            KetQuaChanDoanAi currentAi = aiResult.getValue();
            String aiCategory = (currentAi != null && currentAi.getCategoryCode() != null)
                    ? currentAi.getCategoryCode().trim()
                    : "";
            if (currentAi != null) {
                req.setChanDoanAi(currentAi);
            }
            if (!aiCategory.isEmpty()) {
                req.setChuyenMon(aiCategory);
            } else if (preselectedCategory != null && !preselectedCategory.trim().isEmpty()) {
                req.setChuyenMon(preselectedCategory.trim());
            } else {
                req.setChuyenMon(Constants.CAT_GIA_DUNG);
            }

            String authUid = authRepository.getCurrentUserId();
            String uid = (authUid != null && !authUid.trim().isEmpty()) ? authUid : "guest_user";
            String customerName = (user != null && user.getHoTen() != null && !user.getHoTen().trim().isEmpty())
                    ? user.getHoTen().trim()
                    : "Khách hàng FixNow";
            String customerPhone = (user != null && user.getSoDienThoai() != null && !user.getSoDienThoai().trim().isEmpty())
                    ? user.getSoDienThoai().trim()
                    : "";

            RepairRepository.prepareRequestForSubmission(req, uid, customerName, customerPhone);

            submitTimeoutTask = scheduleGuard(firestoreTimeoutMs, () -> {
                if (submitDone.compareAndSet(false, true)) {
                    updateLiveData(isSubmitting, false);
                    updateLiveData(toastMessage, "Kết nối máy chủ quá lâu. Vui lòng kiểm tra mạng và thử lại!");
                }
            });
            final ScheduledFuture<?> timeoutHandle = submitTimeoutTask;

            repairRepository.createRepairRequest(req, new RepairRepository.Callback<String>() {
                @Override
                public void onSuccess(String requestId) {
                    cancelQuietly(timeoutHandle);
                    if (!submitDone.compareAndSet(false, true)) {
                        return;
                    }
                    updateLiveData(isSubmitting, false);
                    updateLiveData(toastMessage, "Đăng yêu cầu thành công! Đang phát sóng tìm thợ...");
                    updateLiveData(createdRequestId, requestId);
                }

                @Override
                public void onError(Exception exception) {
                    cancelQuietly(timeoutHandle);
                    if (!submitDone.compareAndSet(false, true)) {
                        return;
                    }
                    updateLiveData(isSubmitting, false);
                    String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                            ? exception.getMessage()
                            : "Đăng đơn thất bại";
                    updateLiveData(toastMessage, msg);
                }
            });
        } catch (Throwable error) {
            cancelQuietly(submitTimeoutTask);
            if (submitDone.compareAndSet(false, true)) {
                updateLiveData(isSubmitting, false);
                String msg = (error.getMessage() != null && !error.getMessage().trim().isEmpty())
                        ? error.getMessage()
                        : "Đăng đơn thất bại";
                updateLiveData(toastMessage, msg);
            }
        }
    }

    void setFirestoreTimeoutMsForTest(long timeoutMs) {
        this.firestoreTimeoutMs = Math.max(10L, timeoutMs);
    }

    private static boolean isValidCoordinate(double val, double min, double max) {
        return !Double.isNaN(val) && !Double.isInfinite(val) && val >= min && val <= max;
    }

    @Nullable
    private ScheduledFuture<?> scheduleGuard(long delayMs, @NonNull Runnable action) {
        if (timeoutScheduler.isShutdown()) {
            return null;
        }
        try {
            return timeoutScheduler.schedule(action, delayMs, TimeUnit.MILLISECONDS);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void cancelQuietly(@Nullable ScheduledFuture<?> future) {
        if (future != null) {
            future.cancel(false);
        }
    }

    protected boolean hasSelectedImage(@Nullable Uri imageUri) {
        return imageUri != null;
    }

    protected boolean hasSelectedVideo(@Nullable Uri videoUri) {
        return videoUri != null;
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearErrors() {
        updateLiveData(descriptionError, null);
        updateLiveData(addressError, null);
    }

    public void clearCreatedRequestId() {
        updateLiveData(createdRequestId, null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        timeoutScheduler.shutdownNow();
        if (backgroundExecutor instanceof ExecutorService) {
            ((ExecutorService) backgroundExecutor).shutdownNow();
        }
    }

    private static <T> void updateLiveData(MutableLiveData<T> liveData, T value) {
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            liveData.setValue(value);
        } else {
            liveData.postValue(value);
        }
    }
}
