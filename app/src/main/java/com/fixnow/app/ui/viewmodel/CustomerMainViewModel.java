package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.model.OnlineTechnician;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ViewModel cho màn hình chính Khách hàng / Chủ trọ ({@code CustomerMainActivity}).
 */
public class CustomerMainViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final RepairRepository repairRepository;
    @Nullable
    private final GeoTechnicianRepository geoRepository;

    private final MutableLiveData<NguoiDung> userProfile = new MutableLiveData<>();
    private final MutableLiveData<List<NhaTro>> landlordProperties = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<NhaTro> selectedProperty = new MutableLiveData<>();
    private final MutableLiveData<YeuCauSuaChua> activeRequest = new MutableLiveData<>();
    private final MutableLiveData<List<OnlineTechnician>> nearbyOnlineTechnicians = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> isSavingProperty = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> propertyAddedEvent = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();

    private final AtomicInteger onlineTechGeneration = new AtomicInteger(0);
    private ListenerRegistration activeRequestListener;
    private boolean isLoadingProfile = false;

    public CustomerMainViewModel() {
        this(AuthRepository.getInstance(), RepairRepository.getInstance(), GeoTechnicianRepository.getInstance());
    }

    public CustomerMainViewModel(@NonNull AuthRepository authRepository,
                                 @NonNull RepairRepository repairRepository) {
        this(authRepository, repairRepository, null);
    }

    public CustomerMainViewModel(@NonNull AuthRepository authRepository,
                                 @NonNull RepairRepository repairRepository,
                                 @Nullable GeoTechnicianRepository geoRepository) {
        this.authRepository = authRepository;
        this.repairRepository = repairRepository;
        this.geoRepository = geoRepository;
    }

    public LiveData<NguoiDung> getUserProfile() {
        return userProfile;
    }

    public LiveData<List<NhaTro>> getLandlordProperties() {
        return landlordProperties;
    }

    public LiveData<NhaTro> getSelectedProperty() {
        return selectedProperty;
    }

    public LiveData<YeuCauSuaChua> getActiveRequest() {
        return activeRequest;
    }

    public LiveData<List<OnlineTechnician>> getNearbyOnlineTechnicians() {
        return nearbyOnlineTechnicians;
    }

    public LiveData<Boolean> getIsSavingProperty() {
        return isSavingProperty;
    }

    public LiveData<Boolean> getPropertyAddedEvent() {
        return propertyAddedEvent;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public void loadUserProfile() {
        loadUserProfile(false);
    }

    public void reloadUserProfile() {
        loadUserProfile(true);
    }

    private void loadUserProfile(boolean forceRefresh) {
        if (isLoadingProfile || (!forceRefresh && userProfile.getValue() != null)) {
            return;
        }
        isLoadingProfile = true;
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                isLoadingProfile = false;
                if (user == null) {
                    return;
                }
                updateLiveData(userProfile, user);
                if (Constants.ROLE_CHU_TRO.equals(user.getVaiTro())) {
                    List<NhaTro> valid = filterValidProperties(user.getDanhSachNhaTro());
                    updateLiveData(landlordProperties, valid);
                    NhaTro currentSelected = selectedProperty.getValue();
                    NhaTro matched = findMatchingProperty(valid, currentSelected);
                    if (matched != null) {
                        updateLiveData(selectedProperty, matched);
                    } else {
                        updateLiveData(selectedProperty, valid.isEmpty() ? null : valid.get(0));
                    }
                } else {
                    updateLiveData(landlordProperties, Collections.emptyList());
                    updateLiveData(selectedProperty, null);
                }
            }

            @Override
            public void onError(Exception exception) {
                isLoadingProfile = false;
            }
        });
    }

    @Nullable
    private static NhaTro findMatchingProperty(List<NhaTro> properties, @Nullable NhaTro target) {
        if (properties == null || target == null) {
            return null;
        }
        String targetName = target.getTenNhaTro() != null ? target.getTenNhaTro().trim() : "";
        String targetAddr = target.getDiaChi() != null ? target.getDiaChi().trim() : "";
        for (NhaTro candidate : properties) {
            if (candidate == null) {
                continue;
            }
            String candName = candidate.getTenNhaTro() != null ? candidate.getTenNhaTro().trim() : "";
            String candAddr = candidate.getDiaChi() != null ? candidate.getDiaChi().trim() : "";
            if (targetName.equals(candName) && targetAddr.equals(candAddr)) {
                return candidate;
            }
        }
        return null;
    }

    public void selectProperty(@Nullable NhaTro property) {
        updateLiveData(selectedProperty, property);
    }

    public void updateBaseAddress(@Nullable String diaChiGoc,
                                  double lat,
                                  double lng,
                                  @Nullable String geohash) {
        String sanitizedAddr = AuthRepository.sanitizeBaseAddress(diaChiGoc);
        if (sanitizedAddr.isEmpty()) {
            updateLiveData(toastMessage, "Vui lòng nhập hoặc lấy địa chỉ từ GPS");
            return;
        }
        String uid = getCurrentUserId();
        if (uid == null || uid.trim().isEmpty()) {
            updateLiveData(toastMessage, "Phiên đăng nhập không hợp lệ");
            return;
        }

        authRepository.updateBaseAddress(uid, sanitizedAddr, lat, lng, geohash, new AuthRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                NguoiDung current = userProfile.getValue();
                if (current != null) {
                    current.setDiaChiGoc(sanitizedAddr);
                    current.setViDo(lat);
                    current.setKinhDo(lng);
                    current.setGeohash(geohash != null ? geohash : "");
                    updateLiveData(userProfile, current);
                }
                updateLiveData(toastMessage, "Đã cập nhật địa chỉ gốc");
                if (lat != 0.0 || lng != 0.0) {
                    loadNearbyOnlineTechnicians(lat, lng);
                }
            }

            @Override
            public void onError(Exception exception) {
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không thể lưu địa chỉ gốc";
                updateLiveData(toastMessage, msg);
            }
        });
    }

    public void addLandlordProperty(String name, String address, double lat, double lng) {
        String trimmedName = name != null ? name.trim() : "";
        String trimmedAddress = address != null ? address.trim() : "";

        if (trimmedName.isEmpty()) {
            updateLiveData(toastMessage, "Vui lòng nhập tên nhà trọ");
            return;
        }
        if (trimmedAddress.isEmpty()) {
            updateLiveData(toastMessage, "Vui lòng nhập địa chỉ khu trọ");
            return;
        }

        String uid = getCurrentUserId();
        if (uid == null || uid.trim().isEmpty()) {
            updateLiveData(toastMessage, "Phiên đăng nhập không hợp lệ");
            return;
        }

        if (Boolean.TRUE.equals(isSavingProperty.getValue())) {
            return;
        }

        updateLiveData(isSavingProperty, true);
        NhaTro newProperty = new NhaTro(trimmedName, trimmedAddress, lat, lng, "");
        authRepository.addLandlordProperty(uid, newProperty, new AuthRepository.Callback<List<NhaTro>>() {
            @Override
            public void onSuccess(List<NhaTro> updatedList) {
                updateLiveData(isSavingProperty, false);
                List<NhaTro> valid = filterValidProperties(updatedList);
                NguoiDung currentUser = userProfile.getValue();
                if (currentUser != null) {
                    currentUser.setDanhSachNhaTro(valid);
                }
                updateLiveData(landlordProperties, valid);
                updateLiveData(selectedProperty, valid.isEmpty() ? null : valid.get(valid.size() - 1));
                updateLiveData(toastMessage, "Đã thêm khu trọ vào danh sách quản lý");
                updateLiveData(propertyAddedEvent, true);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isSavingProperty, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không thể lưu khu trọ";
                updateLiveData(toastMessage, msg);
            }
        });
    }

    public void startListeningActiveRequest() {
        String uid = getCurrentUserId();
        if (uid == null || uid.trim().isEmpty()) {
            return;
        }
        stopListeningActiveRequest();
        activeRequestListener = repairRepository.listenToCustomerActiveRequest(
                uid,
                new RepairRepository.RequestListener() {
                    @Override
                    public void onUpdate(@Nullable YeuCauSuaChua request) {
                        updateLiveData(activeRequest, request);
                    }

                    @Override
                    public void onError(Exception error) {
                        // Không làm gián đoạn màn hình chính khi listener lỗi tạm thời
                    }
                }
        );
    }

    public void stopListeningActiveRequest() {
        RepairRepository.safeRemoveListener(activeRequestListener);
        activeRequestListener = null;
    }

    public void loadNearbyOnlineTechnicians(double lat, double lng) {
        final int token = onlineTechGeneration.incrementAndGet();
        if (geoRepository == null) {
            return;
        }
        geoRepository.getNearbyOnlineTechnicians(
                lat,
                lng,
                Constants.DEFAULT_SEARCH_RADIUS_KM,
                new GeoTechnicianRepository.Callback<List<OnlineTechnician>>() {
                    @Override
                    public void onSuccess(List<OnlineTechnician> technicians) {
                        if (onlineTechGeneration.get() != token) {
                            return;
                        }
                        updateLiveData(nearbyOnlineTechnicians,
                                technicians != null ? technicians : Collections.emptyList());
                    }

                    @Override
                    public void onError(Exception exception) {
                        if (onlineTechGeneration.get() != token) {
                            return;
                        }
                        updateLiveData(nearbyOnlineTechnicians, Collections.emptyList());
                    }
                }
        );
    }

    @Nullable
    public String getCurrentUserId() {
        return authRepository.getCurrentUserId();
    }

    public void logout() {
        stopListeningActiveRequest();
        authRepository.logout();
    }

    public void clearPropertyAddedEvent() {
        updateLiveData(propertyAddedEvent, null);
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopListeningActiveRequest();
    }

    private static List<NhaTro> filterValidProperties(@Nullable List<NhaTro> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<NhaTro> valid = new ArrayList<>();
        for (NhaTro property : raw) {
            if (property != null && property.getTenNhaTro() != null && !property.getTenNhaTro().trim().isEmpty()) {
                valid.add(property);
            }
        }
        return valid;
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
