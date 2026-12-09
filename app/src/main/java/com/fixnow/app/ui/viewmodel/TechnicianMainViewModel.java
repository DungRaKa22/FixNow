package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ViewModel cho màn hình Radar tìm việc của thợ ({@code TechnicianMainActivity}).
 */
public class TechnicianMainViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final GeoTechnicianRepository geoRepository;

    private final MutableLiveData<NguoiDung> technicianProfile = new MutableLiveData<>();
    private final MutableLiveData<List<YeuCauSuaChua>> nearbyJobs = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> isScanningRadar = new MutableLiveData<>(false);
    private final MutableLiveData<String> radarError = new MutableLiveData<>();
    private final MutableLiveData<YeuCauSuaChua> activeAssignedJob = new MutableLiveData<>();
    private final MutableLiveData<Boolean> onlineStatusResult = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();

    private final AtomicInteger scanGeneration = new AtomicInteger(0);
    private ListenerRegistration activeJobListener;
    private boolean isLoadingProfile = false;

    public TechnicianMainViewModel() {
        this(AuthRepository.getInstance(), GeoTechnicianRepository.getInstance());
    }

    public TechnicianMainViewModel(@NonNull AuthRepository authRepository,
                                   @NonNull GeoTechnicianRepository geoRepository) {
        this.authRepository = authRepository;
        this.geoRepository = geoRepository;
    }

    public LiveData<NguoiDung> getTechnicianProfile() {
        return technicianProfile;
    }

    public LiveData<List<YeuCauSuaChua>> getNearbyJobs() {
        return nearbyJobs;
    }

    public LiveData<Boolean> getIsScanningRadar() {
        return isScanningRadar;
    }

    public LiveData<String> getRadarError() {
        return radarError;
    }

    public LiveData<YeuCauSuaChua> getActiveAssignedJob() {
        return activeAssignedJob;
    }

    public LiveData<Boolean> getOnlineStatusResult() {
        return onlineStatusResult;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public void loadTechnicianProfile() {
        loadTechnicianProfile(false);
    }

    public void reloadTechnicianProfile() {
        loadTechnicianProfile(true);
    }

    private void loadTechnicianProfile(boolean forceRefresh) {
        if (isLoadingProfile || (!forceRefresh && technicianProfile.getValue() != null)) {
            return;
        }
        isLoadingProfile = true;
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                isLoadingProfile = false;
                updateLiveData(technicianProfile, user);
                if (user != null) {
                    updateLiveData(onlineStatusResult, user.isTrangThaiTrucTuyen());
                }
            }

            @Override
            public void onError(Exception exception) {
                isLoadingProfile = false;
            }
        });
    }

    public void scanNearbyJobs(double lat, double lng) {
        final int token = scanGeneration.incrementAndGet();
        updateLiveData(isScanningRadar, true);
        updateLiveData(radarError, null);

        NguoiDung tech = technicianProfile.getValue();
        List<String> skills = (tech != null && tech.getKyNang() != null)
                ? tech.getKyNang()
                : Collections.emptyList();

        geoRepository.getNearbyRequests(lat, lng, skills, new GeoTechnicianRepository.Callback<List<YeuCauSuaChua>>() {
            @Override
            public void onSuccess(List<YeuCauSuaChua> jobs) {
                if (scanGeneration.get() != token) {
                    return;
                }
                updateLiveData(isScanningRadar, false);
                updateLiveData(radarError, null);
                updateLiveData(nearbyJobs, jobs != null ? jobs : Collections.emptyList());
            }

            @Override
            public void onError(Exception exception) {
                if (scanGeneration.get() != token) {
                    return;
                }
                updateLiveData(isScanningRadar, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không xác định";
                updateLiveData(radarError, msg);
            }
        });
    }

    public void updateOnlineStatus(boolean isOnline, double lat, double lng) {
        NguoiDung tech = technicianProfile.getValue();
        if (tech == null || tech.getUid() == null || tech.getUid().trim().isEmpty()) {
            updateLiveData(toastMessage, "Đang tải hồ sơ thợ, vui lòng thử lại");
            updateLiveData(onlineStatusResult, !isOnline);
            return;
        }

        geoRepository.updateTechnicianOnlineStatus(
                tech,
                isOnline,
                lat,
                lng,
                new GeoTechnicianRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        tech.setTrangThaiTrucTuyen(isOnline);
                        if (lat != 0.0 || lng != 0.0) {
                            tech.setViDo(lat);
                            tech.setKinhDo(lng);
                            tech.setGeohash(RepairRepository.computeGeoHash(lat, lng));
                        }
                        updateLiveData(onlineStatusResult, isOnline);
                        updateLiveData(toastMessage, isOnline ? "Đang trực tuyến nhận đơn" : "Đã chuyển ngoại tuyến");
                    }

                    @Override
                    public void onError(Exception exception) {
                        updateLiveData(onlineStatusResult, !isOnline);
                        updateLiveData(toastMessage, "Cập nhật trạng thái thất bại");
                    }
                }
        );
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
        NguoiDung tech = technicianProfile.getValue();
        String uid = (tech != null && tech.getUid() != null && !tech.getUid().trim().isEmpty())
                ? tech.getUid()
                : authRepository.getCurrentUserId();
        if (uid == null || uid.trim().isEmpty()) {
            updateLiveData(toastMessage, "Đang tải hồ sơ thợ, vui lòng thử lại");
            return;
        }

        authRepository.updateBaseAddress(uid, sanitizedAddr, lat, lng, geohash, new AuthRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (tech != null) {
                    tech.setDiaChiGoc(sanitizedAddr);
                    tech.setViDo(lat);
                    tech.setKinhDo(lng);
                    tech.setGeohash(geohash != null ? geohash : "");
                    updateLiveData(technicianProfile, tech);
                    if (tech.isTrangThaiTrucTuyen() && (lat != 0.0 || lng != 0.0)) {
                        geoRepository.updateTechnicianOnlineStatus(
                                tech, true, lat, lng,
                                new GeoTechnicianRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void unused) {
                                    }

                                    @Override
                                    public void onError(Exception ignored) {
                                    }
                                }
                        );
                    }
                }
                updateLiveData(toastMessage, "Đã cập nhật địa chỉ gốc");
                if (lat != 0.0 || lng != 0.0) {
                    scanNearbyJobs(lat, lng);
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

    public void startListeningActiveAssignedJob() {
        NguoiDung tech = technicianProfile.getValue();
        String techId = (tech != null && tech.getUid() != null && !tech.getUid().trim().isEmpty())
                ? tech.getUid()
                : authRepository.getCurrentUserId();

        if (techId == null || techId.trim().isEmpty()) {
            return;
        }

        stopListeningActiveAssignedJob();
        activeJobListener = geoRepository.listenToTechnicianActiveJob(
                techId,
                new GeoTechnicianRepository.ActiveJobListener() {
                    @Override
                    public void onUpdate(@Nullable YeuCauSuaChua job) {
                        updateLiveData(activeAssignedJob, job);
                    }

                    @Override
                    public void onError(Exception error) {
                        // Bỏ qua lỗi tạm thời từ snapshot listener
                    }
                }
        );
    }

    public void stopListeningActiveAssignedJob() {
        RepairRepository.safeRemoveListener(activeJobListener);
        activeJobListener = null;
    }

    public void logout() {
        stopListeningActiveAssignedJob();
        authRepository.logout();
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopListeningActiveAssignedJob();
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
