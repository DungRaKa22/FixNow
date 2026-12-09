package com.fixnow.app.ui.viewmodel;

import android.content.Context;
import android.net.Uri;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.remote.media.MediaCompressor;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.utils.Constants;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ViewModel điều phối chỉnh sửa hồ sơ cá nhân, ảnh đại diện Cloudinary,
 * danh sách nhà trọ (CHU_TRO) và kỹ năng chuyên môn (THO) cho {@code ProfileActivity}.
 */
public class ProfileViewModel extends ViewModel {

    public interface ImageFileCompressor {
        @Nullable
        File compressToTempFile(@Nullable Context context, @Nullable Uri uri) throws IOException;
    }

    public interface ImageUploader {
        void uploadFile(File file, CloudinaryUploader.Callback callback);
    }

    private final AuthRepository authRepository;
    @Nullable
    private final GeoTechnicianRepository geoTechnicianRepository;
    private final ImageFileCompressor imageFileCompressor;
    private final ImageUploader imageUploader;
    private final Executor backgroundExecutor;

    private final MutableLiveData<NguoiDung> userProfile = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isSaving = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isUploadingAvatar = new MutableLiveData<>(false);
    private final MutableLiveData<String> avatarUrl = new MutableLiveData<>("");
    private final MutableLiveData<List<NhaTro>> landlordProperties = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<String>> selectedSkills = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> nameError = new MutableLiveData<>();
    private final MutableLiveData<String> phoneError = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saveSuccess = new MutableLiveData<>(false);

    public ProfileViewModel() {
        this(
                AuthRepository.getInstance(),
                GeoTechnicianRepository.getInstance(),
                (context, uri) -> {
                    if (context == null || uri == null) {
                        return null;
                    }
                    File tempFile = File.createTempFile("avatar_", ".jpg", context.getCacheDir());
                    return MediaCompressor.compressImageToFile(context, uri, tempFile, 512, 512, 85);
                },
                CloudinaryUploader::uploadFile,
                Executors.newSingleThreadExecutor()
        );
    }

    public ProfileViewModel(@NonNull AuthRepository authRepository,
                            @NonNull ImageFileCompressor imageFileCompressor,
                            @NonNull ImageUploader imageUploader,
                            @NonNull Executor backgroundExecutor) {
        this(authRepository, null, imageFileCompressor, imageUploader, backgroundExecutor);
    }

    public ProfileViewModel(@NonNull AuthRepository authRepository,
                            @Nullable GeoTechnicianRepository geoTechnicianRepository,
                            @NonNull ImageFileCompressor imageFileCompressor,
                            @NonNull ImageUploader imageUploader,
                            @NonNull Executor backgroundExecutor) {
        this.authRepository = authRepository;
        this.geoTechnicianRepository = geoTechnicianRepository;
        this.imageFileCompressor = imageFileCompressor;
        this.imageUploader = imageUploader;
        this.backgroundExecutor = backgroundExecutor;
    }

    public LiveData<NguoiDung> getUserProfile() {
        return userProfile;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<Boolean> getIsSaving() {
        return isSaving;
    }

    public LiveData<Boolean> getIsUploadingAvatar() {
        return isUploadingAvatar;
    }

    public LiveData<String> getAvatarUrl() {
        return avatarUrl;
    }

    public LiveData<List<NhaTro>> getLandlordProperties() {
        return landlordProperties;
    }

    public LiveData<List<String>> getSelectedSkills() {
        return selectedSkills;
    }

    public LiveData<String> getNameError() {
        return nameError;
    }

    public LiveData<String> getPhoneError() {
        return phoneError;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public LiveData<Boolean> getSaveSuccess() {
        return saveSuccess;
    }

    public void loadProfile() {
        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }
        updateLiveData(isLoading, true);
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                updateLiveData(isLoading, false);
                if (user != null) {
                    updateLiveData(userProfile, user);
                    updateLiveData(avatarUrl, user.getAnhDaiDien() != null ? user.getAnhDaiDien().trim() : "");
                    List<NhaTro> props = user.getDanhSachNhaTro() != null
                            ? new ArrayList<>(user.getDanhSachNhaTro())
                            : Collections.emptyList();
                    updateLiveData(landlordProperties, props);
                    List<String> skills = AuthRepository.normalizeSkillsForRole(user.getKyNang());
                    updateLiveData(selectedSkills, skills);
                }
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isLoading, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không thể tải hồ sơ người dùng";
                updateLiveData(toastMessage, msg);
            }
        });
    }

    public void uploadAvatar(@Nullable Context context, @Nullable Uri imageUri) {
        uploadAvatar(context, imageUri, false);
    }

    void uploadAvatar(@Nullable Context context, @Nullable Uri imageUri, boolean allowNullUriForTest) {
        if (!allowNullUriForTest && imageUri == null) {
            return;
        }
        if (Boolean.TRUE.equals(isUploadingAvatar.getValue())) {
            return;
        }
        updateLiveData(isUploadingAvatar, true);
        final Context appContext = context != null ? context.getApplicationContext() : null;
        backgroundExecutor.execute(() -> {
            try {
                File tempFile = imageFileCompressor.compressToTempFile(appContext, imageUri);
                if (tempFile == null) {
                    updateLiveData(isUploadingAvatar, false);
                    updateLiveData(toastMessage, "Không thể xử lý ảnh đại diện đã chọn");
                    return;
                }
                imageUploader.uploadFile(tempFile, new CloudinaryUploader.Callback() {
                    @Override
                    public void onSuccess(String secureUrl, String publicId) {
                        updateLiveData(isUploadingAvatar, false);
                        if (secureUrl != null && !secureUrl.trim().isEmpty()) {
                            updateLiveData(avatarUrl, secureUrl.trim());
                            updateLiveData(toastMessage, "Đã tải ảnh đại diện lên! Nhấn Lưu thay đổi để cập nhật.");
                        } else {
                            updateLiveData(toastMessage, "Tải ảnh đại diện thất bại");
                        }
                    }

                    @Override
                    public void onProgress(long bytes, long totalBytes) {
                    }

                    @Override
                    public void onError(String error) {
                        updateLiveData(isUploadingAvatar, false);
                        updateLiveData(toastMessage, (error != null && !error.trim().isEmpty())
                                ? "Lỗi tải ảnh: " + error
                                : "Tải ảnh đại diện thất bại");
                    }
                });
            } catch (Exception e) {
                updateLiveData(isUploadingAvatar, false);
                updateLiveData(toastMessage, "Không thể tải ảnh đại diện lên");
            }
        });
    }

    public void addProperty(@Nullable NhaTro newProperty) {
        NhaTro normalized = AuthRepository.normalizeLandlordProperty(newProperty);
        if (normalized == null) {
            updateLiveData(toastMessage, "Tên cơ sở nhà trọ không được để trống");
            return;
        }
        List<NhaTro> merged = AuthRepository.mergeLandlordProperty(landlordProperties.getValue(), normalized);
        updateLiveData(landlordProperties, merged);
    }

    public void editProperty(int index, @Nullable NhaTro updatedProperty) {
        NhaTro normalized = AuthRepository.normalizeLandlordProperty(updatedProperty);
        if (normalized == null) {
            updateLiveData(toastMessage, "Tên cơ sở nhà trọ không được để trống");
            return;
        }
        List<NhaTro> replaced = AuthRepository.replaceLandlordProperty(landlordProperties.getValue(), index, normalized);
        updateLiveData(landlordProperties, replaced);
    }

    public void deleteProperty(int index) {
        List<NhaTro> remaining = AuthRepository.removeLandlordProperty(landlordProperties.getValue(), index);
        if (remaining == null) {
            updateLiveData(toastMessage, "Chủ trọ cần giữ ít nhất 1 cơ sở nhà trọ");
            return;
        }
        updateLiveData(landlordProperties, remaining);
    }

    public void setSelectedSkills(@Nullable List<String> skills) {
        updateLiveData(selectedSkills, AuthRepository.normalizeSkillsForRole(skills));
    }

    public void saveProfile(@Nullable String rawName, @Nullable String rawPhone, @Nullable String rawBio) {
        saveProfile(rawName, rawPhone, rawBio, null, null, null, null);
    }

    public void saveProfile(@Nullable String rawName,
                            @Nullable String rawPhone,
                            @Nullable String rawBio,
                            @Nullable String rawBaseAddress,
                            @Nullable Double baseLat,
                            @Nullable Double baseLng,
                            @Nullable String baseGeohash) {
        NguoiDung current = userProfile.getValue();
        if (current == null || Boolean.TRUE.equals(isLoading.getValue())) {
            updateLiveData(toastMessage, "Đang tải hồ sơ, vui lòng thử lại");
            return;
        }

        String trimmedName = rawName != null ? rawName.trim() : "";
        String trimmedPhone = rawPhone != null ? rawPhone.trim() : "";
        String trimmedBio = rawBio != null ? rawBio.trim() : "";

        updateLiveData(nameError, null);
        updateLiveData(phoneError, null);

        if (trimmedName.isEmpty() || trimmedName.length() > 100) {
            updateLiveData(nameError, "Vui lòng nhập họ tên hợp lệ (1-100 ký tự)");
            return;
        }
        if (trimmedPhone.isEmpty() || trimmedPhone.length() > 20) {
            updateLiveData(phoneError, "Vui lòng nhập số điện thoại hợp lệ");
            return;
        }
        if (trimmedBio.length() > 1000) {
            updateLiveData(toastMessage, "Giới thiệu tối đa 1000 ký tự");
            return;
        }

        String uid = current.getUid() != null && !current.getUid().trim().isEmpty()
                ? current.getUid()
                : authRepository.getCurrentUserId();
        String role = current.getVaiTro() != null
                ? current.getVaiTro()
                : Constants.ROLE_KHACH_HANG;

        if (uid == null || uid.trim().isEmpty()) {
            updateLiveData(toastMessage, "Phiên đăng nhập không hợp lệ");
            return;
        }

        List<String> techSkills = null;
        if (Constants.ROLE_THO.equals(role)) {
            techSkills = AuthRepository.normalizeSkillsForRole(selectedSkills.getValue());
            if (techSkills.isEmpty()) {
                updateLiveData(toastMessage, "Thợ sửa chữa cần chọn ít nhất 1 chuyên môn");
                return;
            }
        }

        List<NhaTro> props = null;
        if (Constants.ROLE_CHU_TRO.equals(role)) {
            props = landlordProperties.getValue();
            if (props == null || props.isEmpty()) {
                updateLiveData(toastMessage, "Chủ trọ cần giữ ít nhất 1 cơ sở nhà trọ");
                return;
            }
        }

        if (Boolean.TRUE.equals(isSaving.getValue()) || Boolean.TRUE.equals(isUploadingAvatar.getValue())) {
            return;
        }

        updateLiveData(isSaving, true);
        String currentAvatar = avatarUrl.getValue() != null ? avatarUrl.getValue().trim() : "";
        AuthRepository.Callback<Void> callback = new AuthRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                current.setHoTen(trimmedName);
                current.setSoDienThoai(trimmedPhone);
                current.setGioiThieu(trimmedBio);
                current.setAnhDaiDien(currentAvatar);
                if (rawBaseAddress != null) {
                    current.setDiaChiGoc(AuthRepository.sanitizeBaseAddress(rawBaseAddress));
                }
                if (baseLat != null && baseLng != null) {
                    current.setViDo(baseLat);
                    current.setKinhDo(baseLng);
                    current.setGeohash(baseGeohash != null ? baseGeohash : "");
                }

                // Đồng bộ vị trí online nếu thợ đang trực tuyến và có tọa độ địa chỉ gốc hợp lệ
                if (Constants.ROLE_THO.equals(role)
                        && current.isTrangThaiTrucTuyen()
                        && geoTechnicianRepository != null
                        && baseLat != null && baseLng != null
                        && (baseLat != 0.0 || baseLng != 0.0)) {
                    geoTechnicianRepository.updateTechnicianOnlineStatus(
                            current, true, baseLat, baseLng,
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

                updateLiveData(isSaving, false);
                updateLiveData(toastMessage, "Đã cập nhật hồ sơ thành công!");
                updateLiveData(saveSuccess, true);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isSaving, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không thể cập nhật hồ sơ";
                updateLiveData(toastMessage, msg);
            }
        };

        if (rawBaseAddress == null && baseLat == null && baseLng == null && baseGeohash == null) {
            authRepository.updateUserProfile(
                    uid, role, trimmedName, trimmedPhone, trimmedBio,
                    currentAvatar, techSkills, props, callback
            );
        } else {
            authRepository.updateUserProfile(
                    uid, role, trimmedName, trimmedPhone, trimmedBio,
                    currentAvatar, techSkills, props,
                    rawBaseAddress, baseLat, baseLng, baseGeohash, callback
            );
        }
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearSaveSuccess() {
        updateLiveData(saveSuccess, false);
    }

    @Override
    protected void onCleared() {
        if (backgroundExecutor instanceof ExecutorService) {
            ((ExecutorService) backgroundExecutor).shutdownNow();
        }
        super.onCleared();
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
