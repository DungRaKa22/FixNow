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
        int completeGoogleCalls = 0;
        int signOutCalls = 0;
        String lastEmail;
        String lastPassword;
        NguoiDung lastProfile;
        NguoiDung registerResult;
        Exception registerError;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public void signOut() {
            signOutCalls++;
        }

        @Override
        public void completeGoogleRegistration(NguoiDung profile, Callback<NguoiDung> callback) {
            completeGoogleCalls++;
            lastProfile = profile;
            if (registerError != null) {
                callback.onError(registerError);
            } else {
                callback.onSuccess(registerResult != null ? registerResult : profile);
            }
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

    @Test
    public void googleOnboardingMode_skipsEmailPasswordAndEnforcesThreeRoleRules() {
        String avatarUrl = "https://lh3.googleusercontent.com/a/avatar";

        // 1. KHACH_HANG: trangThaiTrucTuyen == false, giữ avatar Google, không cần email/mật khẩu
        FakeAuthRepository customerRepo = new FakeAuthRepository();
        RegisterRoleViewModel customerVm = new RegisterRoleViewModel(customerRepo);
        customerVm.enableGoogleOnboardingMode("  Trần Minh  ", avatarUrl);
        assertTrue(Boolean.TRUE.equals(customerVm.getIsGoogleOnboardingMode().getValue()));
        assertEquals(avatarUrl, customerVm.getPrefillAvatarUrl());

        // Phone > 20 ký tự bị từ chối với thông báo rõ ràng
        customerVm.register("Trần Minh", "012345678901234567891", "", "", null, "", "");
        assertEquals("Vui lòng nhập số điện thoại hợp lệ (tối đa 20 ký tự)", customerVm.getPhoneError().getValue());
        assertEquals(0, customerRepo.completeGoogleCalls);

        customerVm.register("Trần Minh", "0909111222", "", "", null, "", "");
        assertEquals(1, customerRepo.completeGoogleCalls);
        assertEquals(0, customerRepo.registerCalls);
        assertNull(customerVm.getEmailError().getValue());
        assertNull(customerVm.getPasswordError().getValue());
        assertEquals(Constants.ROLE_KHACH_HANG, customerRepo.lastProfile.getVaiTro());
        assertFalse(customerRepo.lastProfile.isTrangThaiTrucTuyen());
        assertEquals(avatarUrl, customerRepo.lastProfile.getAnhDaiDien());

        // 2. CHU_TRO: trangThaiTrucTuyen == false, danhSachNhaTro >= 1
        FakeAuthRepository landlordRepo = new FakeAuthRepository();
        RegisterRoleViewModel landlordVm = new RegisterRoleViewModel(landlordRepo);
        landlordVm.enableGoogleOnboardingMode("Chủ Trọ Google", avatarUrl);
        landlordVm.selectRole(Constants.ROLE_CHU_TRO);
        landlordVm.register("Chủ Trọ Google", "0909222333", "", "", null, "Trọ Hoa Hồng", "88 Cầu Giấy");
        assertEquals(1, landlordRepo.completeGoogleCalls);
        assertEquals(Constants.ROLE_CHU_TRO, landlordRepo.lastProfile.getVaiTro());
        assertFalse(landlordRepo.lastProfile.isTrangThaiTrucTuyen());
        assertEquals(1, landlordRepo.lastProfile.getDanhSachNhaTro().size());
        assertEquals(avatarUrl, landlordRepo.lastProfile.getAnhDaiDien());

        // 3. THO: trangThaiTrucTuyen == true, chuẩn hóa kyNang
        FakeAuthRepository techRepo = new FakeAuthRepository();
        RegisterRoleViewModel techVm = new RegisterRoleViewModel(techRepo);
        techVm.enableGoogleOnboardingMode("Thợ Google", "content://invalid/local/uri");
        techVm.selectRole(Constants.ROLE_THO);
        techVm.register(
                "Thợ Google",
                "0909333444",
                "",
                "",
                Arrays.asList(Constants.CAT_DIEN, "INVALID_SKILL", Constants.CAT_DIEN),
                "",
                ""
        );
        assertEquals(1, techRepo.completeGoogleCalls);
        assertEquals(Constants.ROLE_THO, techRepo.lastProfile.getVaiTro());
        assertTrue(techRepo.lastProfile.isTrangThaiTrucTuyen());
        assertEquals(Collections.singletonList(Constants.CAT_DIEN), techRepo.lastProfile.getKyNang());
        assertEquals("", techRepo.lastProfile.getAnhDaiDien());
    }

    @Test
    public void cancelGoogleOnboarding_callsRepositorySignOut() {
        // Review Focus #5
        FakeAuthRepository repo = new FakeAuthRepository();
        RegisterRoleViewModel vm = new RegisterRoleViewModel(repo);
        vm.enableGoogleOnboardingMode("Minh", "https://lh3.googleusercontent.com/a/1");
        vm.cancelGoogleOnboarding();
        assertEquals(1, repo.signOutCalls);
    }

    @Test
    public void registerWithBaseAddress_populatesCoordinatesForAllThreeRolesAndLandlordFallback() {
        FakeAuthRepository customerRepo = new FakeAuthRepository();
        RegisterRoleViewModel customerVm = new RegisterRoleViewModel(customerRepo);
        customerVm.register(
                "Khách Hàng Base", "0901111222", "k@fixnow.vn", "123456",
                null, "", "",
                "144 Xuân Thủy, Cầu Giấy", 21.0368, 105.7825, "w7erx"
        );
        assertEquals(1, customerRepo.registerCalls);
        assertEquals("144 Xuân Thủy, Cầu Giấy", customerRepo.lastProfile.getDiaChiGoc());
        assertEquals(21.0368, customerRepo.lastProfile.getViDo(), 0.0001);
        assertEquals(105.7825, customerRepo.lastProfile.getKinhDo(), 0.0001);
        assertEquals("w7erx", customerRepo.lastProfile.getGeohash());

        FakeAuthRepository landlordRepo = new FakeAuthRepository();
        RegisterRoleViewModel landlordVm = new RegisterRoleViewModel(landlordRepo);
        landlordVm.selectRole(Constants.ROLE_CHU_TRO);
        landlordVm.register(
                "Chủ Trọ Base", "0902222333", "c@fixnow.vn", "123456",
                null, "Trọ Thành Công", "",
                "88 Thành Công, Ba Đình", 21.022, 105.816, "w7erm"
        );
        assertEquals(1, landlordRepo.registerCalls);
        assertEquals("88 Thành Công, Ba Đình", landlordRepo.lastProfile.getDiaChiGoc());
        assertEquals("88 Thành Công, Ba Đình", landlordRepo.lastProfile.getDanhSachNhaTro().get(0).getDiaChi());
        assertEquals(21.022, landlordRepo.lastProfile.getDanhSachNhaTro().get(0).getViDo(), 0.0001);

        FakeAuthRepository techRepo = new FakeAuthRepository();
        RegisterRoleViewModel techVm = new RegisterRoleViewModel(techRepo);
        techVm.selectRole(Constants.ROLE_THO);
        techVm.register(
                "Thợ Base", "0903333444", "t@fixnow.vn", "123456",
                Collections.singletonList(Constants.CAT_DIEN), "", "",
                "10 Trần Thái Tông", 21.031, 105.789, "w7ers"
        );
        assertEquals(1, techRepo.registerCalls);
        assertEquals("10 Trần Thái Tông", techRepo.lastProfile.getDiaChiGoc());
        assertEquals(21.031, techRepo.lastProfile.getViDo(), 0.0001);
    }
}
