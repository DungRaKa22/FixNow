package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ViewModel quản lý chọn vai trò, lời thoại FixBot, kiểm tra hợp lệ và đăng ký tài khoản.
 */
public class RegisterRoleViewModel extends ViewModel {

    private final AuthRepository authRepository;

    private final MutableLiveData<String> selectedRole = new MutableLiveData<>(Constants.ROLE_KHACH_HANG);
    private final MutableLiveData<String> mascotSpeech = new MutableLiveData<>(
            FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_KHACH_HANG)
    );
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<NguoiDung> registeredUser = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final MutableLiveData<String> fullNameError = new MutableLiveData<>();
    private final MutableLiveData<String> phoneError = new MutableLiveData<>();
    private final MutableLiveData<String> emailError = new MutableLiveData<>();
    private final MutableLiveData<String> passwordError = new MutableLiveData<>();
    private final MutableLiveData<String> propertyNameError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isGoogleOnboardingMode = new MutableLiveData<>(false);

    private String prefillName = "";
    private String prefillAvatarUrl = "";

    public RegisterRoleViewModel() {
        this(AuthRepository.getInstance());
    }

    public RegisterRoleViewModel(@NonNull AuthRepository authRepository) {
        this.authRepository = authRepository;
    }

    public LiveData<String> getSelectedRole() {
        return selectedRole;
    }

    public LiveData<String> getMascotSpeech() {
        return mascotSpeech;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<NguoiDung> getRegisteredUser() {
        return registeredUser;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public LiveData<String> getFullNameError() {
        return fullNameError;
    }

    public LiveData<String> getPhoneError() {
        return phoneError;
    }

    public LiveData<String> getEmailError() {
        return emailError;
    }

    public LiveData<String> getPasswordError() {
        return passwordError;
    }

    public LiveData<String> getPropertyNameError() {
        return propertyNameError;
    }

    public LiveData<Boolean> getIsGoogleOnboardingMode() {
        return isGoogleOnboardingMode;
    }

    public void enableGoogleOnboardingMode(@Nullable String prefillName,
                                           @Nullable String prefillAvatarUrl) {
        this.prefillName = AuthRepository.sanitizeDisplayName(prefillName);
        this.prefillAvatarUrl = AuthRepository.sanitizeAvatarUrl(prefillAvatarUrl);
        updateLiveData(isGoogleOnboardingMode, true);
        updateLiveData(emailError, null);
        updateLiveData(passwordError, null);
    }

    @NonNull
    public String getPrefillAvatarUrl() {
        return prefillAvatarUrl;
    }

    @NonNull
    public String getPrefillName() {
        return prefillName;
    }

    public void cancelGoogleOnboarding() {
        authRepository.signOut();
    }

    public void selectRole(String role) {
        String normalizedRole = role != null ? role : Constants.ROLE_KHACH_HANG;
        updateLiveData(selectedRole, normalizedRole);
        updateLiveData(mascotSpeech, FixBotFeedbackHelper.getRoleWelcomeSpeech(normalizedRole));
        if (!Constants.ROLE_CHU_TRO.equals(normalizedRole)) {
            updateLiveData(propertyNameError, null);
        }
    }

    public void register(String fullName,
                         String phone,
                         String email,
                         String password,
                         List<String> skills,
                         String propName,
                         String propAddress) {
        register(fullName, phone, email, password, skills, propName, propAddress, "", 0.0, 0.0, "");
    }

    public void register(String fullName,
                         String phone,
                         String email,
                         String password,
                         List<String> skills,
                         String propName,
                         String propAddress,
                         @Nullable String baseAddress,
                         double baseLat,
                         double baseLng,
                         @Nullable String baseGeohash) {
        String trimmedFullName = fullName != null ? fullName.trim() : "";
        String trimmedPhone = phone != null ? phone.trim() : "";
        String trimmedEmail = email != null ? email.trim() : "";
        String rawPassword = password != null ? password : "";
        String trimmedPropName = propName != null ? propName.trim() : "";
        String trimmedPropAddr = propAddress != null ? propAddress.trim() : "";
        String sanitizedBaseAddr = AuthRepository.sanitizeBaseAddress(baseAddress);

        clearErrors();

        if (trimmedFullName.isEmpty()) {
            updateLiveData(fullNameError, "Vui lòng nhập họ và tên");
            return;
        }

        if (trimmedPhone.isEmpty()) {
            updateLiveData(phoneError, "Vui lòng nhập số điện thoại");
            return;
        }

        if (!AuthRepository.isValidPhone(trimmedPhone)) {
            updateLiveData(phoneError, "Vui lòng nhập số điện thoại hợp lệ (tối đa 20 ký tự)");
            return;
        }

        boolean googleMode = Boolean.TRUE.equals(isGoogleOnboardingMode.getValue());
        if (!googleMode) {
            if (!AuthRepository.isValidEmail(trimmedEmail)) {
                updateLiveData(emailError, "Vui lòng nhập email hợp lệ");
                return;
            }

            if (!AuthRepository.isValidPassword(rawPassword)) {
                updateLiveData(passwordError, "Mật khẩu phải từ 6 ký tự trở lên");
                return;
            }
        }

        NguoiDung profile = new NguoiDung();
        profile.setHoTen(AuthRepository.sanitizeDisplayName(trimmedFullName));
        profile.setSoDienThoai(trimmedPhone);
        profile.setDiaChiGoc(sanitizedBaseAddr);
        if (!Double.isNaN(baseLat) && !Double.isNaN(baseLng)
                && baseLat >= -90.0 && baseLat <= 90.0
                && baseLng >= -180.0 && baseLng <= 180.0
                && (baseLat != 0.0 || baseLng != 0.0)) {
            profile.setViDo(baseLat);
            profile.setKinhDo(baseLng);
            String cleanHash = baseGeohash != null ? baseGeohash.trim() : "";
            profile.setGeohash(cleanHash.length() > 20 ? cleanHash.substring(0, 20) : cleanHash);
        } else {
            profile.setViDo(0.0);
            profile.setKinhDo(0.0);
            profile.setGeohash("");
        }

        if (googleMode) {
            profile.setAnhDaiDien(AuthRepository.sanitizeAvatarUrl(prefillAvatarUrl));
        } else {
            profile.setEmail(trimmedEmail);
        }

        String role = selectedRole.getValue() != null ? selectedRole.getValue() : Constants.ROLE_KHACH_HANG;
        if (Constants.ROLE_THO.equals(role)) {
            profile.setVaiTro(Constants.ROLE_THO);
            profile.setTrangThaiTrucTuyen(true);

            List<String> normalizedSkills = AuthRepository.normalizeSkillsForRole(skills);
            if (normalizedSkills.isEmpty()) {
                updateLiveData(toastMessage, "Thợ sửa chữa phải chọn ít nhất 1 chuyên môn kỹ năng");
                return;
            }
            profile.setKyNang(normalizedSkills);
        } else if (Constants.ROLE_CHU_TRO.equals(role)) {
            profile.setVaiTro(Constants.ROLE_CHU_TRO);
            profile.setTrangThaiTrucTuyen(false);
            if (trimmedPropName.isEmpty()) {
                updateLiveData(propertyNameError, "Vui lòng nhập tên nhà trọ");
                return;
            }
            String safePropName = trimmedPropName.length() > 100
                    ? trimmedPropName.substring(0, 100)
                    : trimmedPropName;
            String effectivePropAddr = trimmedPropAddr.isEmpty() ? sanitizedBaseAddr : trimmedPropAddr;
            String safePropAddr = effectivePropAddr.length() > 300
                    ? effectivePropAddr.substring(0, 300)
                    : effectivePropAddr;
            double propLat = (trimmedPropAddr.isEmpty() || trimmedPropAddr.equals(sanitizedBaseAddr))
                    ? profile.getViDo() : 0.0;
            double propLng = (trimmedPropAddr.isEmpty() || trimmedPropAddr.equals(sanitizedBaseAddr))
                    ? profile.getKinhDo() : 0.0;
            String propHash = (propLat != 0.0 || propLng != 0.0) && profile.getGeohash() != null
                    ? profile.getGeohash() : "";
            NhaTro nhaTro = new NhaTro(safePropName, safePropAddr, propLat, propLng, propHash);
            profile.setDanhSachNhaTro(Collections.singletonList(nhaTro));
        } else {
            profile.setVaiTro(Constants.ROLE_KHACH_HANG);
            profile.setTrangThaiTrucTuyen(false);
        }

        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }

        updateLiveData(isLoading, true);
        AuthRepository.Callback<NguoiDung> completionCallback = new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung createdUser) {
                updateLiveData(isLoading, false);
                updateLiveData(toastMessage, "Đăng ký thành công!");
                updateLiveData(registeredUser, createdUser);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isLoading, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Đăng ký thất bại";
                updateLiveData(toastMessage, msg);
            }
        };

        if (googleMode) {
            authRepository.completeGoogleRegistration(profile, completionCallback);
        } else {
            authRepository.registerUser(trimmedEmail, rawPassword, profile, completionCallback);
        }
    }

    public void clearErrors() {
        updateLiveData(fullNameError, null);
        updateLiveData(phoneError, null);
        updateLiveData(emailError, null);
        updateLiveData(passwordError, null);
        updateLiveData(propertyNameError, null);
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearNavigationEvents() {
        updateLiveData(registeredUser, null);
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
