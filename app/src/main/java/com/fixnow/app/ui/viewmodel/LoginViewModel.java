package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
    private final MutableLiveData<AuthRepository.PendingGoogleUser> googleOnboardingEvent = new MutableLiveData<>();
    private final MutableLiveData<String> emailError = new MutableLiveData<>();
    private final MutableLiveData<String> passwordError = new MutableLiveData<>();
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isResettingPassword = new MutableLiveData<>(false);
    private final MutableLiveData<String> resetEmailError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> resetEmailSent = new MutableLiveData<>(false);
    private boolean isExchangingGoogleAuth = false;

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

    public LiveData<AuthRepository.PendingGoogleUser> getGoogleOnboardingEvent() {
        return googleOnboardingEvent;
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

    public LiveData<Boolean> getIsResettingPassword() {
        return isResettingPassword;
    }

    public LiveData<String> getResetEmailError() {
        return resetEmailError;
    }

    public LiveData<Boolean> getResetEmailSent() {
        return resetEmailSent;
    }

    public boolean isUserLoggedIn() {
        return authRepository.isUserLoggedIn();
    }

    public void checkExistingSession() {
        if (Boolean.TRUE.equals(isLoading.getValue())
                || loginSuccessUser.getValue() != null
                || googleOnboardingEvent.getValue() != null) {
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
                updateLiveData(isLoading, false);
                AuthRepository.PendingGoogleUser pending = authRepository.getPendingGoogleUser();
                if (pending != null && AuthRepository.isValidEmail(pending.getEmail())) {
                    updateLiveData(googleOnboardingEvent, pending);
                }
            }
        });
    }

    public void setExternalAuthLoading(boolean loading) {
        if (loading) {
            clearErrors();
        }
        updateLiveData(isLoading, loading);
    }

    public void onGoogleSignInCancelled() {
        isExchangingGoogleAuth = false;
        updateLiveData(isLoading, false);
    }

    public void onGoogleSignInFailed(@Nullable String errorMessage) {
        isExchangingGoogleAuth = false;
        updateLiveData(isLoading, false);
        String msg = (errorMessage != null && !errorMessage.trim().isEmpty())
                ? errorMessage.trim()
                : "Đăng nhập Google thất bại";
        updateLiveData(toastMessage, msg);
    }

    public void loginWithGoogleIdToken(String idToken) {
        String trimmedToken = idToken != null ? idToken.trim() : "";
        clearErrors();
        if (trimmedToken.isEmpty()) {
            isExchangingGoogleAuth = false;
            updateLiveData(isLoading, false);
            updateLiveData(toastMessage, "Không nhận được mã xác thực Google hợp lệ");
            return;
        }
        if (isExchangingGoogleAuth) {
            return;
        }
        isExchangingGoogleAuth = true;
        updateLiveData(isLoading, true);
        authRepository.signInWithGoogleIdToken(trimmedToken, new AuthRepository.Callback<AuthRepository.GoogleAuthOutcome>() {
            @Override
            public void onSuccess(AuthRepository.GoogleAuthOutcome outcome) {
                handleGoogleAuthOutcome(outcome);
            }

            @Override
            public void onError(Exception exception) {
                handleGoogleAuthError(exception);
            }
        });
    }

    public void onGoogleProviderSignInCompleted() {
        clearErrors();
        if (isExchangingGoogleAuth) {
            return;
        }
        isExchangingGoogleAuth = true;
        updateLiveData(isLoading, true);
        authRepository.resolveAuthenticatedGoogleUser(new AuthRepository.Callback<AuthRepository.GoogleAuthOutcome>() {
            @Override
            public void onSuccess(AuthRepository.GoogleAuthOutcome outcome) {
                handleGoogleAuthOutcome(outcome);
            }

            @Override
            public void onError(Exception exception) {
                handleGoogleAuthError(exception);
            }
        });
    }

    private void handleGoogleAuthOutcome(@Nullable AuthRepository.GoogleAuthOutcome outcome) {
        isExchangingGoogleAuth = false;
        updateLiveData(isLoading, false);
        if (outcome == null) {
            updateLiveData(toastMessage, "Đăng nhập Google thất bại");
            return;
        }
        if (outcome.isExistingUser() && outcome.getExistingUser() != null) {
            updateLiveData(toastMessage, "Đăng nhập thành công!");
            updateLiveData(loginSuccessUser, outcome.getExistingUser());
        } else if (outcome.getPendingGoogleUser() != null) {
            updateLiveData(googleOnboardingEvent, outcome.getPendingGoogleUser());
        } else {
            updateLiveData(toastMessage, "Không thể đọc thông tin tài khoản Google");
        }
    }

    private void handleGoogleAuthError(@Nullable Exception exception) {
        isExchangingGoogleAuth = false;
        updateLiveData(isLoading, false);
        String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                ? exception.getMessage()
                : "Đăng nhập Google thất bại";
        updateLiveData(toastMessage, msg);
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

    public void sendPasswordReset(String rawEmail) {
        String trimmedEmail = rawEmail != null ? rawEmail.trim() : "";
        updateLiveData(resetEmailError, null);
        updateLiveData(resetEmailSent, false);

        if (!AuthRepository.isValidEmail(trimmedEmail)) {
            updateLiveData(resetEmailError, "Vui lòng nhập email hợp lệ");
            return;
        }

        if (Boolean.TRUE.equals(isResettingPassword.getValue())) {
            return;
        }

        updateLiveData(isResettingPassword, true);
        authRepository.sendPasswordResetEmail(trimmedEmail, new AuthRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateLiveData(isResettingPassword, false);
                updateLiveData(resetEmailSent, true);
                updateLiveData(toastMessage, "Đã gửi email đặt lại mật khẩu. Vui lòng kiểm tra hộp thư!");
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isResettingPassword, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không thể gửi email đặt lại mật khẩu";
                updateLiveData(toastMessage, msg);
            }
        });
    }

    public void clearResetState() {
        updateLiveData(resetEmailError, null);
        updateLiveData(resetEmailSent, false);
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
        updateLiveData(googleOnboardingEvent, null);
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
