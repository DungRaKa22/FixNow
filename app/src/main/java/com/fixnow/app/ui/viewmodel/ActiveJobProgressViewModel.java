package com.fixnow.app.ui.viewmodel;

import android.content.Context;
import android.net.Uri;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.remote.media.MediaCompressor;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.utils.Constants;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ViewModel điều phối tiến độ sửa chữa tại nhà và gửi nghiệm thu của thợ ({@code ActiveJobProgressActivity}).
 */
public class ActiveJobProgressViewModel extends ViewModel {

    public interface ImageFileCompressor {
        File compressToTempFile(Context appContext, Uri uri) throws IOException;
    }

    public interface ImageUploader {
        void uploadFile(File file, CloudinaryUploader.Callback callback);
    }

    private final RepairRepository repairRepository;
    private final ImageFileCompressor imageFileCompressor;
    private final ImageUploader imageUploader;
    private final Executor backgroundExecutor;

    private final MutableLiveData<String> jobStatus = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isStartingRepair = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isCompleting = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> completionSuccess = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final MutableLiveData<String> finalPriceError = new MutableLiveData<>();

    public ActiveJobProgressViewModel() {
        this(
                RepairRepository.getInstance(),
                (appContext, uri) -> {
                    if (appContext == null || uri == null) {
                        throw new IOException("Thiếu ngữ cảnh hoặc ảnh nghiệm thu");
                    }
                    File tempFile = File.createTempFile("after_repair_", ".jpg", appContext.getCacheDir());
                    return MediaCompressor.compressImageToFile(
                            appContext,
                            uri,
                            tempFile,
                            1280,
                            720,
                            80
                    );
                },
                CloudinaryUploader::uploadFile,
                Executors.newSingleThreadExecutor()
        );
    }

    public ActiveJobProgressViewModel(@NonNull RepairRepository repairRepository,
                                      @NonNull ImageFileCompressor imageFileCompressor,
                                      @NonNull ImageUploader imageUploader,
                                      @NonNull Executor backgroundExecutor) {
        this.repairRepository = repairRepository;
        this.imageFileCompressor = imageFileCompressor;
        this.imageUploader = imageUploader;
        this.backgroundExecutor = backgroundExecutor;
    }

    public LiveData<String> getJobStatus() {
        return jobStatus;
    }

    public LiveData<Boolean> getIsStartingRepair() {
        return isStartingRepair;
    }

    public LiveData<Boolean> getIsCompleting() {
        return isCompleting;
    }

    public LiveData<Boolean> getCompletionSuccess() {
        return completionSuccess;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public LiveData<String> getFinalPriceError() {
        return finalPriceError;
    }

    public void initJobStatus(@Nullable String status) {
        if (jobStatus.getValue() == null && status != null && !status.trim().isEmpty()) {
            updateLiveData(jobStatus, status);
        }
    }

    public void startRepair(@Nullable String requestId) {
        if (requestId == null || requestId.trim().isEmpty()) {
            updateLiveData(toastMessage, "Mã yêu cầu không hợp lệ");
            return;
        }
        if (Boolean.TRUE.equals(isStartingRepair.getValue())) {
            return;
        }

        updateLiveData(isStartingRepair, true);
        repairRepository.markRepairInProgress(requestId, new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateLiveData(isStartingRepair, false);
                updateLiveData(jobStatus, Constants.STATUS_DANG_SUA);
                updateLiveData(toastMessage, "Đã cập nhật: Đang tiến hành sửa chữa");
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isStartingRepair, false);
                String msg = (exception != null && exception.getMessage() != null)
                        ? exception.getMessage()
                        : "Không xác định";
                updateLiveData(toastMessage, "Lỗi cập nhật: " + msg);
            }
        });
    }

    public void completeRepair(@Nullable Context context,
                               @Nullable String requestId,
                               @Nullable String rawFinalPrice,
                               int warrantyMonths,
                               @Nullable String warrantyTerms,
                               @Nullable Uri afterPhotoUri) {
        String priceStr = rawFinalPrice != null ? rawFinalPrice.trim() : "";
        updateLiveData(finalPriceError, null);

        if (priceStr.isEmpty()) {
            updateLiveData(finalPriceError, "Vui lòng nhập chi phí cuối cùng");
            return;
        }

        long finalPrice;
        try {
            finalPrice = Long.parseLong(priceStr.replace(".", "").replace(",", ""));
            if (finalPrice <= 0L) {
                updateLiveData(finalPriceError, "Chi phí phải lớn hơn 0");
                return;
            }
        } catch (NumberFormatException e) {
            updateLiveData(finalPriceError, "Chi phí không hợp lệ");
            return;
        }

        if (requestId == null || requestId.trim().isEmpty()) {
            updateLiveData(toastMessage, "Mã yêu cầu không hợp lệ");
            return;
        }

        if (Boolean.TRUE.equals(isCompleting.getValue())) {
            return;
        }

        updateLiveData(isCompleting, true);

        final String safeTerms = warrantyTerms != null ? warrantyTerms.trim() : "";
        if (hasAfterPhoto(afterPhotoUri)) {
            final Context appContext = context != null ? context.getApplicationContext() : null;
            backgroundExecutor.execute(() -> {
                try {
                    File tempFile = imageFileCompressor.compressToTempFile(appContext, afterPhotoUri);
                    if (tempFile == null) {
                        submitCompletion(requestId, finalPrice, warrantyMonths, safeTerms, "");
                        return;
                    }
                    imageUploader.uploadFile(tempFile, new CloudinaryUploader.Callback() {
                        @Override
                        public void onSuccess(String secureUrl, String publicId) {
                            String safeUrl = secureUrl != null ? secureUrl : "";
                            submitCompletion(requestId, finalPrice, warrantyMonths, safeTerms, safeUrl);
                        }

                        @Override
                        public void onProgress(long bytes, long totalBytes) {
                        }

                        @Override
                        public void onError(String error) {
                            submitCompletion(requestId, finalPrice, warrantyMonths, safeTerms, "");
                        }
                    });
                } catch (Exception e) {
                    submitCompletion(requestId, finalPrice, warrantyMonths, safeTerms, "");
                }
            });
        } else {
            submitCompletion(requestId, finalPrice, warrantyMonths, safeTerms, "");
        }
    }

    private void submitCompletion(String requestId,
                                  long finalPrice,
                                  int warrantyMonths,
                                  String warrantyTerms,
                                  String photoUrl) {
        repairRepository.submitRepairForReview(
                requestId,
                finalPrice,
                warrantyMonths,
                warrantyTerms,
                photoUrl,
                new RepairRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        updateLiveData(isCompleting, false);
                        updateLiveData(jobStatus, Constants.STATUS_CHO_NGHIEM_THU);
                        updateLiveData(toastMessage, "Đã gửi nghiệm thu tới khách hàng!");
                        updateLiveData(completionSuccess, true);
                    }

                    @Override
                    public void onError(Exception exception) {
                        updateLiveData(isCompleting, false);
                        String msg = (exception != null && exception.getMessage() != null)
                                ? exception.getMessage()
                                : "Không xác định";
                        updateLiveData(toastMessage, "Gửi nghiệm thu thất bại: " + msg);
                    }
                }
        );
    }

    protected boolean hasAfterPhoto(@Nullable Uri afterPhotoUri) {
        return afterPhotoUri != null;
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearCompletionSuccess() {
        updateLiveData(completionSuccess, null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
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
