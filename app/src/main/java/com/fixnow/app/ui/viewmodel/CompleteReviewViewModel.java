package com.fixnow.app.ui.viewmodel;

import android.content.Context;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;

/**
 * ViewModel thực thi Transaction nghiệm thu, đánh giá sao và lưu phiếu bảo hành ({@code CompleteAndReviewDialog}).
 */
public class CompleteReviewViewModel extends ViewModel {

    private final ReviewWarrantyRepository reviewWarrantyRepository;

    private final MutableLiveData<Boolean> isSubmitting = new MutableLiveData<>(false);
    private final MutableLiveData<BaoHanhDanhGia> completedWarranty = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public CompleteReviewViewModel() {
        this(ReviewWarrantyRepository.getInstance());
    }

    public CompleteReviewViewModel(@NonNull ReviewWarrantyRepository reviewWarrantyRepository) {
        this.reviewWarrantyRepository = reviewWarrantyRepository;
    }

    public LiveData<Boolean> getIsSubmitting() {
        return isSubmitting;
    }

    public LiveData<BaoHanhDanhGia> getCompletedWarranty() {
        return completedWarranty;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public void submitReview(@Nullable Context context,
                             @Nullable YeuCauSuaChua request,
                             float rating,
                             @Nullable String comment) {
        if (request == null
                || request.getMaYeuCau() == null || request.getMaYeuCau().trim().isEmpty()
                || request.getMaThoDuocChon() == null || request.getMaThoDuocChon().trim().isEmpty()) {
            updateLiveData(errorMessage, "Dữ liệu nghiệm thu không hợp lệ");
            return;
        }

        if (Boolean.TRUE.equals(isSubmitting.getValue())) {
            return;
        }

        float safeRating = rating < 1.0f ? 1.0f : Math.min(rating, 5.0f);
        String safeComment = comment != null ? comment.trim() : "";
        final Context appContext = context != null ? context.getApplicationContext() : null;

        updateLiveData(errorMessage, null);
        updateLiveData(isSubmitting, true);

        reviewWarrantyRepository.completeJobAndReviewTransaction(
                appContext,
                request,
                safeRating,
                safeComment,
                new ReviewWarrantyRepository.Callback<BaoHanhDanhGia>() {
                    @Override
                    public void onSuccess(BaoHanhDanhGia result) {
                        updateLiveData(isSubmitting, false);
                        updateLiveData(completedWarranty, result);
                    }

                    @Override
                    public void onError(Exception exception) {
                        updateLiveData(isSubmitting, false);
                        String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                                ? exception.getMessage()
                                : "Không xác định";
                        updateLiveData(errorMessage, "Nghiệm thu thất bại: " + msg);
                    }
                }
        );
    }

    public void clearErrorMessage() {
        updateLiveData(errorMessage, null);
    }

    public void clearCompletedWarranty() {
        updateLiveData(completedWarranty, null);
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
