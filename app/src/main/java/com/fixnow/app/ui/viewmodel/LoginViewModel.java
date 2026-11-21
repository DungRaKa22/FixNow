package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;

/**
 * ViewModel điều phối trạng thái đăng nhập và kiểm tra phiên cho {@code LoginActivity}.
 */
public class LoginViewModel extends ViewModel {

    private final AuthRepository authRepository;

    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<NguoiDung> loginSuccessUser = new MutableLiveData<>();
    private final MutableLiveData<String> emailError = new MutableLiveData<>();
    private final MutableLiveData<String> passwordError = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();

    public LoginViewModel() {
        this(AuthRepository.getInstance());
    }

    public LoginViewModel(@NonNull AuthRepository authRepository) {
        this.authRepository = authRepository;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<NguoiDung> getLoginSuccessUser() {
        return loginSuccessUser;
    }

    public LiveData<String> getEmailError() {
        return emailError;
    }

    public LiveData<String> getPasswordError() {
        return passwordError;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public boolean isUserLoggedIn() {
        return authRepository.isUserLoggedIn();
    }

    public void checkExistingSession() {
        if (Boolean.TRUE.equals(isLoading.getValue()) || loginSuccessUser.getValue() != null) {
            return;
        }
        updateLiveData(isLoading, true);
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                updateLiveData(isLoading, false);
                if (user != null) {
                    updateLiveData(loginSuccessUser, user);
                }
            }

            @Override
            public void onError(Exception exception) {
                // Phiên cũ bị lỗi hoặc không có hồ sơ, giữ nguyên màn hình đăng nhập
                updateLiveData(isLoading, false);
            }
        });
    }

    public void login(String email, String password) {
        String trimmedEmail = email != null ? email.trim() : "";
        String rawPassword = password != null ? password : "";

        clearErrors();

        if (!AuthRepository.isValidEmail(trimmedEmail)) {
            updateLiveData(emailError, "Vui lòng nhập email hợp lệ");
            return;
        }

        if (!AuthRepository.isValidPassword(rawPassword)) {
            updateLiveData(passwordError, "Mật khẩu phải từ 6 ký tự trở lên");
            return;
        }

        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }

        updateLiveData(isLoading, true);
        authRepository.loginWithEmail(trimmedEmail, rawPassword, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                updateLiveData(isLoading, false);
                updateLiveData(toastMessage, "Đăng nhập thành công!");
                updateLiveData(loginSuccessUser, user);
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isLoading, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Đăng nhập thất bại";
                updateLiveData(toastMessage, msg);
            }
        });
    }

    public void clearErrors() {
        updateLiveData(emailError, null);
        updateLiveData(passwordError, null);
    }

    public void clearToastMessage() {
        updateLiveData(toastMessage, null);
    }

    public void clearNavigationEvents() {
        updateLiveData(loginSuccessUser, null);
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
