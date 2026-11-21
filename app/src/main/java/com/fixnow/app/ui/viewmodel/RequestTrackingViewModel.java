package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Collections;
import java.util.List;

/**
 * ViewModel theo dõi tiến độ đơn sửa chữa và sàn báo giá theo thời gian thực.
 */
public class RequestTrackingViewModel extends ViewModel {

    private final RepairRepository repairRepository;

    private final MutableLiveData<YeuCauSuaChua> request = new MutableLiveData<>();
    private final MutableLiveData<List<BaoGia>> quotations = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> isProcessing = new MutableLiveData<>(false);
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> cancelSuccess = new MutableLiveData<>();
    private final MutableLiveData<Boolean> acceptSuccess = new MutableLiveData<>();

    private ListenerRegistration requestRegistration;
    private ListenerRegistration quotesRegistration;

    public RequestTrackingViewModel() {
        this(RepairRepository.getInstance());
    }

    public RequestTrackingViewModel(@NonNull RepairRepository repairRepository) {
        this.repairRepository = repairRepository;
    }

    public LiveData<YeuCauSuaChua> getRequest() {
        return request;
    }

    public LiveData<List<BaoGia>> getQuotations() {
        return quotations;
    }

    public LiveData<Boolean> getIsProcessing() {
        return isProcessing;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public LiveData<Boolean> getCancelSuccess() {
        return cancelSuccess;
    }

    public LiveData<Boolean> getAcceptSuccess() {
        return acceptSuccess;
    }

    public void startListening(@Nullable String requestId) {
        if (requestId == null || requestId.trim().isEmpty()) {
            return;
        }
        stopListening();

        requestRegistration = repairRepository.listenToRequest(requestId, new RepairRepository.RequestListener() {
            @Override
            public void onUpdate(@Nullable YeuCauSuaChua updatedRequest) {
                updateLiveData(request, updatedRequest);
            }

            @Override
            public void onError(Exception error) {
                String msg = (error != null && error.getMessage() != null) ? error.getMessage() : "Không xác định";
                updateLiveData(toastMessage, "Lỗi lắng nghe yêu cầu: " + msg);
            }
        });

        quotesRegistration = repairRepository.listenToQuotations(requestId, new RepairRepository.QuotationsListener() {
            @Override
            public void onUpdate(List<BaoGia> updatedQuotes) {
                updateLiveData(quotations, updatedQuotes != null ? updatedQuotes : Collections.emptyList());
            }

            @Override
            public void onError(Exception error) {
                String msg = (error != null && error.getMessage() != null) ? error.getMessage() : "Không xác định";
                updateLiveData(toastMessage, "Lỗi danh sách báo giá: " + msg);
            }
        });
    }

    public void stopListening() {
        RepairRepository.safeRemoveListener(requestRegistration);
        requestRegistration = null;
        RepairRepository.safeRemoveListener(quotesRegistration);
        quotesRegistration = null;
    }

    public void acceptQuotation(@Nullable String requestId, @Nullable BaoGia quote) {
        if (requestId == null || requestId.trim().isEmpty()
                || quote == null || quote.getMaBaoGia() == null || quote.getMaBaoGia().trim().isEmpty()) {
            updateLiveData(toastMessage, "Dữ liệu chốt báo giá không hợp lệ");
            return;
        }
        if (Boolean.TRUE.equals(isProcessing.getValue())) {
            return;
        }

        updateLiveData(isProcessing, true);
        repairRepository.acceptQuotation(requestId, quote, new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateLiveData(isProcessing, false);
                updateLiveData(toastMessage, "Đã chốt thợ thành công!");
                updateLiveData(acceptSuccess, true);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isProcessing, false);
                String msg = (exception != null && exception.getMessage() != null) ? exception.getMessage() : "Không xác định";
                updateLiveData(toastMessage, "Không thể chốt thợ: " + msg);
            }
        });
    }

    public void cancelRequest(@Nullable String requestId) {
        if (requestId == null || requestId.trim().isEmpty()) {
            updateLiveData(toastMessage, "Mã yêu cầu không hợp lệ");
            return;
        }
        if (Boolean.TRUE.equals(isProcessing.getValue())) {
            return;
        }

        updateLiveData(isProcessing, true);
        repairRepository.cancelRequest(requestId, new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateLiveData(isProcessing, false);
                updateLiveData(toastMessage, "Đã hủy yêu cầu sửa chữa");
                updateLiveData(cancelSuccess, true);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isProcessing, false);
                String msg = (exception != null && exception.getMessage() != null) ? exception.getMessage() : "Không xác định";
                updateLiveData(toastMessage, "Không thể hủy: " + msg);
            }
        });
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearActionEvents() {
        updateLiveData(cancelSuccess, null);
        updateLiveData(acceptSuccess, null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopListening();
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
