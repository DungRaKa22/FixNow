package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.utils.Constants;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LoginViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        boolean loggedIn = false;
        int getCurrentUserProfileCalls = 0;
        int loginWithEmailCalls = 0;
        String lastEmail;
        String lastPassword;
        NguoiDung profileResult;
        Exception profileError;
        NguoiDung loginResult;
        Exception loginError;
        boolean deferCallbacks = false;
        Callback<NguoiDung> pendingLoginCallback;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public boolean isUserLoggedIn() {
            return loggedIn;
        }

        @Override
        public void getCurrentUserProfile(Callback<NguoiDung> callback) {
            getCurrentUserProfileCalls++;
            if (profileError != null) {
                callback.onError(profileError);
            } else {
                callback.onSuccess(profileResult);
            }
        }

        @Override
        public void loginWithEmail(String email, String password, Callback<NguoiDung> callback) {
            loginWithEmailCalls++;
            lastEmail = email;
            lastPassword = password;
            if (deferCallbacks) {
                pendingLoginCallback = callback;
                return;
            }
            if (loginError != null) {
                callback.onError(loginError);
            } else {
                callback.onSuccess(loginResult);
            }
        }
    }

    @Test
    public void testIsUserLoggedInDelegatesToAuthRepository() {
        FakeAuthRepository repo = new FakeAuthRepository();
        repo.loggedIn = false;
        LoginViewModel vm = new LoginViewModel(repo);
        assertFalse(vm.isUserLoggedIn());

        repo.loggedIn = true;
        assertTrue(vm.isUserLoggedIn());
    }

    @Test
    public void testCheckExistingSessionSuccessAndErrorWithoutToast() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung user = new NguoiDung();
        user.setUid("u1");
        user.setVaiTro(Constants.ROLE_KHACH_HANG);
        repo.profileResult = user;

        LoginViewModel vm = new LoginViewModel(repo);
        vm.checkExistingSession();

        assertEquals(1, repo.getCurrentUserProfileCalls);
        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertEquals(user, vm.getLoginSuccessUser().getValue());
        assertNull(vm.getToastMessage().getValue());

        // Duplicate call after loginSuccessUser is already populated should not re-fetch
        vm.checkExistingSession();
        assertEquals(1, repo.getCurrentUserProfileCalls);

        // Session error clears loading silently without showing error toast
        FakeAuthRepository failingRepo = new FakeAuthRepository();
        failingRepo.profileError = new IllegalStateException("Session expired");
        LoginViewModel vmFail = new LoginViewModel(failingRepo);
        vmFail.checkExistingSession();

        assertFalse(Boolean.TRUE.equals(vmFail.getIsLoading().getValue()));
        assertNull(vmFail.getLoginSuccessUser().getValue());
        assertNull(vmFail.getToastMessage().getValue());
    }

    @Test
    public void testLoginValidationRejectsInvalidEmailAndShortPassword() {
        FakeAuthRepository repo = new FakeAuthRepository();
        LoginViewModel vm = new LoginViewModel(repo);

        vm.login("invalid-email", "123456");
        assertNotNull(vm.getEmailError().getValue());
        assertNull(vm.getPasswordError().getValue());
        assertEquals(0, repo.loginWithEmailCalls);

        vm.login("  user@fixnow.vn  ", "123");
        assertNull(vm.getEmailError().getValue());
        assertNotNull(vm.getPasswordError().getValue());
        assertEquals(0, repo.loginWithEmailCalls);

        vm.clearErrors();
        assertNull(vm.getEmailError().getValue());
        assertNull(vm.getPasswordError().getValue());
    }

    @Test
    public void testLoginSuccessTrimsEmailAndEmitsUserAndToast() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_1");
        tech.setVaiTro(Constants.ROLE_THO);
        repo.loginResult = tech;
        repo.deferCallbacks = true;

        LoginViewModel vm = new LoginViewModel(repo);
        vm.login("  tho@fixnow.vn ", "secret123");

        assertTrue(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertEquals("tho@fixnow.vn", repo.lastEmail);
        assertEquals("secret123", repo.lastPassword);

        // Duplicate click while loading is ignored
        vm.login("tho@fixnow.vn", "secret123");
        assertEquals(1, repo.loginWithEmailCalls);

        repo.pendingLoginCallback.onSuccess(tech);
        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertEquals(tech, vm.getLoginSuccessUser().getValue());
        assertEquals("Đăng nhập thành công!", vm.getToastMessage().getValue());
    }

    @Test
    public void testLoginErrorResetsLoadingAndEmitsMessage() {
        FakeAuthRepository repo = new FakeAuthRepository();
        repo.loginError = new Exception("Sai mật khẩu");

        LoginViewModel vm = new LoginViewModel(repo);
        vm.login("user@fixnow.vn", "wrongpass");

        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertNull(vm.getLoginSuccessUser().getValue());
        assertEquals("Sai mật khẩu", vm.getToastMessage().getValue());
    }
}
