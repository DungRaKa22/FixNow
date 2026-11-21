package com.fixnow.app.ui.viewmodel;

import android.content.Context;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;

import java.util.Collections;
import java.util.List;

/**
 * ViewModel đồng bộ và hiển thị sổ bảo hành điện tử ({@code WarrantyHistoryActivity}).
 */
public class WarrantyHistoryViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final ReviewWarrantyRepository reviewWarrantyRepository;

    private final MutableLiveData<List<BaoHanhDanhGia>> warranties = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> offlineNotice = new MutableLiveData<>();

    private boolean hasLoadedOnce = false;

    public WarrantyHistoryViewModel() {
        this(AuthRepository.getInstance(), ReviewWarrantyRepository.getInstance());
    }

    public WarrantyHistoryViewModel(@NonNull AuthRepository authRepository,
                                    @NonNull ReviewWarrantyRepository reviewWarrantyRepository) {
        this.authRepository = authRepository;
        this.reviewWarrantyRepository = reviewWarrantyRepository;
    }

    public LiveData<List<BaoHanhDanhGia>> getWarranties() {
        return warranties;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<String> getOfflineNotice() {
        return offlineNotice;
    }

    public void loadWarrantyHistory(@Nullable Context context) {
        if (hasLoadedOnce || Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }
        fetchWarrantyHistory(context);
    }

    public void refreshWarrantyHistory(@Nullable Context context) {
        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }
        fetchWarrantyHistory(context);
    }

    private void fetchWarrantyHistory(@Nullable Context context) {
        String uid = authRepository.getCurrentUserId();
        if (uid == null || uid.trim().isEmpty()) {
            updateLiveData(isLoading, false);
            updateLiveData(warranties, Collections.emptyList());
            hasLoadedOnce = true;
            return;
        }

        final Context appContext = context != null ? context.getApplicationContext() : null;
        updateLiveData(isLoading, true);
        updateLiveData(offlineNotice, null);

        reviewWarrantyRepository.syncWarrantyRecords(
                appContext,
                uid,
                new ReviewWarrantyRepository.Callback<List<BaoHanhDanhGia>>() {
                    @Override
                    public void onSuccess(List<BaoHanhDanhGia> result) {
                        hasLoadedOnce = true;
                        updateLiveData(isLoading, false);
                        updateLiveData(warranties, result != null ? result : Collections.emptyList());
                    }

                    @Override
                    public void onError(Exception exception) {
                        updateLiveData(isLoading, false);
                        if (warranties.getValue() == null) {
                            updateLiveData(warranties, Collections.emptyList());
                        }
                        updateLiveData(offlineNotice, "Đang hiển thị bản lưu ngoại tuyến");
                    }
                }
        );
    }

    public void clearOfflineNotice() {
        updateLiveData(offlineNotice, null);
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
