package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;

import org.junit.Rule;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RegisterRoleViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        int registerCalls = 0;
        String lastEmail;
        String lastPassword;
        NguoiDung lastProfile;
        NguoiDung registerResult;
        Exception registerError;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public void registerUser(String email, String password, NguoiDung profile, Callback<NguoiDung> callback) {
            registerCalls++;
            lastEmail = email;
            lastPassword = password;
            lastProfile = profile;
            if (registerError != null) {
                callback.onError(registerError);
            } else {
                callback.onSuccess(registerResult != null ? registerResult : profile);
            }
        }
    }

    @Test
    public void testInitialStateAndSelectRoleUpdatesMascotSpeech() {
        FakeAuthRepository repo = new FakeAuthRepository();
        RegisterRoleViewModel vm = new RegisterRoleViewModel(repo);

        assertEquals(Constants.ROLE_KHACH_HANG, vm.getSelectedRole().getValue());
        assertEquals(
                FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_KHACH_HANG),
                vm.getMascotSpeech().getValue()
        );

        vm.selectRole(Constants.ROLE_THO);
        assertEquals(Constants.ROLE_THO, vm.getSelectedRole().getValue());
        assertEquals(
                FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_THO),
                vm.getMascotSpeech().getValue()
        );

        vm.selectRole(Constants.ROLE_CHU_TRO);
        assertEquals(Constants.ROLE_CHU_TRO, vm.getSelectedRole().getValue());
        assertEquals(
                FixBotFeedbackHelper.getRoleWelcomeSpeech(Constants.ROLE_CHU_TRO),
                vm.getMascotSpeech().getValue()
        );

        vm.selectRole(null);
        assertEquals(Constants.ROLE_KHACH_HANG, vm.getSelectedRole().getValue());
    }

    @Test
    public void testRegisterValidationForCommonAndRoleSpecificFields() {
        FakeAuthRepository repo = new FakeAuthRepository();
        RegisterRoleViewModel vm = new RegisterRoleViewModel(repo);

        vm.register("", "0901234567", "a@b.com", "123456", null, "", "");
        assertNotNull(vm.getFullNameError().getValue());
        assertEquals(0, repo.registerCalls);

        vm.register("Nguyễn Văn A", "", "a@b.com", "123456", null, "", "");
        assertNull(vm.getFullNameError().getValue());
        assertNotNull(vm.getPhoneError().getValue());
        assertEquals(0, repo.registerCalls);

        vm.register("Nguyễn Văn A", "0901234567", "bad", "123456", null, "", "");
        assertNotNull(vm.getEmailError().getValue());
        assertEquals(0, repo.registerCalls);

        vm.register("Nguyễn Văn A", "0901234567", "a@b.com", "123", null, "", "");
        assertNotNull(vm.getPasswordError().getValue());
        assertEquals(0, repo.registerCalls);

        // Technician without skills -> toast error
        vm.selectRole(Constants.ROLE_THO);
        vm.register("Thợ Hùng", "0901234567", "tho@b.com", "123456", Collections.emptyList(), "", "");
        assertNotNull(vm.getToastMessage().getValue());
        assertEquals(0, repo.registerCalls);

        // Landlord without property name -> propertyNameError
        vm.selectRole(Constants.ROLE_CHU_TRO);
        vm.register("Chủ Trọ Lan", "0901234567", "chutro@b.com", "123456", null, "   ", "123 Xuân Thủy");
        assertNotNull(vm.getPropertyNameError().getValue());
        assertEquals(0, repo.registerCalls);

        // Switching away from landlord clears propertyNameError
        vm.selectRole(Constants.ROLE_KHACH_HANG);
        assertNull(vm.getPropertyNameError().getValue());
    }

    @Test
    public void testRegisterTechnicianAndLandlordBuildCorrectProfiles() {
        FakeAuthRepository repo = new FakeAuthRepository();
        RegisterRoleViewModel vm = new RegisterRoleViewModel(repo);

        vm.selectRole(Constants.ROLE_THO);
        vm.register(
                "  Thợ Minh  ",
                " 0987654321 ",
                " minh@fixnow.vn ",
                "pass123",
                Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC),
                "",
                ""
        );

        assertEquals(1, repo.registerCalls);
        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertNotNull(vm.getRegisteredUser().getValue());
        assertEquals(Constants.ROLE_THO, repo.lastProfile.getVaiTro());
        assertTrue(repo.lastProfile.isTrangThaiTrucTuyen());
        assertEquals(2, repo.lastProfile.getKyNang().size());
        assertEquals("Đăng ký thành công!", vm.getToastMessage().getValue());

        FakeAuthRepository landlordRepo = new FakeAuthRepository();
        RegisterRoleViewModel landlordVm = new RegisterRoleViewModel(landlordRepo);
        landlordVm.selectRole(Constants.ROLE_CHU_TRO);
        landlordVm.register(
                "Chủ Trọ An",
                "0911223344",
                "an@fixnow.vn",
                "pass123",
                null,
                "Nhà trọ Hạnh Phúc",
                "123 Cầu Giấy"
        );
        assertEquals(1, landlordRepo.registerCalls);
        assertEquals(Constants.ROLE_CHU_TRO, landlordRepo.lastProfile.getVaiTro());
        assertEquals(1, landlordRepo.lastProfile.getDanhSachNhaTro().size());
        assertEquals("Nhà trọ Hạnh Phúc", landlordRepo.lastProfile.getDanhSachNhaTro().get(0).getTenNhaTro());
        assertEquals("123 Cầu Giấy", landlordRepo.lastProfile.getDanhSachNhaTro().get(0).getDiaChi());
    }

    @Test
    public void testRegisterFailureResetsLoadingAndEmitsToast() {
        FakeAuthRepository repo = new FakeAuthRepository();
        repo.registerError = new Exception("Email đã được sử dụng");
        RegisterRoleViewModel vm = new RegisterRoleViewModel(repo);

        vm.register("Khách Hàng", "0901234567", "kh@fixnow.vn", "pass123", null, "", "");

        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertNull(vm.getRegisteredUser().getValue());
        assertEquals("Email đã được sử dụng", vm.getToastMessage().getValue());
    }
}
