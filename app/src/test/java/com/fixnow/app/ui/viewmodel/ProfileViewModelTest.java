package com.fixnow.app.ui.viewmodel;

import androidx.annotation.Nullable;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.utils.Constants;

import org.junit.Rule;
import org.junit.Test;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ProfileViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String currentUid = "uid_1";
        NguoiDung profileResult;
        Exception profileError;
        int updateCalls = 0;
        String lastRole;
        String lastName;
        String lastPhone;
        String lastBio;
        String lastAvatar;
        List<String> lastSkills;
        List<NhaTro> lastProperties;
        String lastBaseAddress;
        Double lastBaseLat;
        Double lastBaseLng;
        String lastBaseGeohash;
        Exception updateError;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public String getCurrentUserId() {
            return currentUid;
        }

        @Override
        public void getCurrentUserProfile(Callback<NguoiDung> callback) {
            if (profileError != null) {
                callback.onError(profileError);
            } else {
                callback.onSuccess(profileResult);
            }
        }

        @Override
        public void updateUserProfile(String uid,
                                      String role,
                                      String hoTen,
                                      String soDienThoai,
                                      String gioiThieu,
                                      @Nullable String anhDaiDien,
                                      @Nullable List<String> kyNang,
                                      @Nullable List<NhaTro> danhSachNhaTro,
                                      Callback<Void> callback) {
            updateCalls++;
            lastRole = role;
            lastName = hoTen;
            lastPhone = soDienThoai;
            lastBio = gioiThieu;
            lastAvatar = anhDaiDien;
            lastSkills = kyNang;
            lastProperties = danhSachNhaTro;
            if (updateError != null) {
                callback.onError(updateError);
            } else {
                callback.onSuccess(null);
            }
        }

        @Override
        public void updateUserProfile(String uid,
                                      String role,
                                      String hoTen,
                                      String soDienThoai,
                                      String gioiThieu,
                                      @Nullable String anhDaiDien,
                                      @Nullable List<String> kyNang,
                                      @Nullable List<NhaTro> danhSachNhaTro,
                                      @Nullable String diaChiGoc,
                                      @Nullable Double viDo,
                                      @Nullable Double kinhDo,
                                      @Nullable String geohash,
                                      Callback<Void> callback) {
            lastBaseAddress = diaChiGoc;
            lastBaseLat = viDo;
            lastBaseLng = kinhDo;
            lastBaseGeohash = geohash;
            updateUserProfile(uid, role, hoTen, soDienThoai, gioiThieu, anhDaiDien, kyNang, danhSachNhaTro, callback);
        }
    }

    @Test
    public void loadProfile_populatesAvatarPropertiesAndSkills() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung landlord = new NguoiDung();
        landlord.setUid("u_landlord");
        landlord.setVaiTro(Constants.ROLE_CHU_TRO);
        landlord.setHoTen("Trần Chủ Trọ");
        landlord.setAnhDaiDien("https://res.cloudinary.com/demo/u.jpg");
        landlord.setDanhSachNhaTro(Collections.singletonList(new NhaTro("Trọ 1", "ĐC 1", 0.0, 0.0, "")));
        repo.profileResult = landlord;

        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);
        vm.loadProfile();

        assertEquals(landlord, vm.getUserProfile().getValue());
        assertEquals("https://res.cloudinary.com/demo/u.jpg", vm.getAvatarUrl().getValue());
        assertEquals(1, vm.getLandlordProperties().getValue().size());
    }

    @Test
    public void deleteProperty_whenOnlyOneLeft_emitsGuardMessageAndKeepsProperty() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung landlord = new NguoiDung();
        landlord.setUid("u_landlord");
        landlord.setVaiTro(Constants.ROLE_CHU_TRO);
        landlord.setDanhSachNhaTro(Collections.singletonList(new NhaTro("Trọ Duy Nhất", "ĐC", 0.0, 0.0, "")));
        repo.profileResult = landlord;

        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);
        vm.loadProfile();
        vm.deleteProperty(0);

        assertEquals(1, vm.getLandlordProperties().getValue().size());
        assertEquals("Chủ trọ cần giữ ít nhất 1 cơ sở nhà trọ", vm.getToastMessage().getValue());
    }

    @Test
    public void saveProfile_technicianWithNoSkills_blocksSaveAndShowsMessage() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung tech = new NguoiDung();
        tech.setUid("u_tech");
        tech.setVaiTro(Constants.ROLE_THO);
        tech.setKyNang(Collections.singletonList(Constants.CAT_DIEN));
        repo.profileResult = tech;

        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);
        vm.loadProfile();
        vm.setSelectedSkills(Collections.emptyList());
        vm.saveProfile("Nguyễn Thợ", "0909998888", "Kinh nghiệm 5 năm");

        assertEquals(0, repo.updateCalls);
        assertEquals("Thợ sửa chữa cần chọn ít nhất 1 chuyên môn", vm.getToastMessage().getValue());
    }

    @Test
    public void saveProfile_blankNameOrPhone_setsFieldErrorsAndSkipsRepo() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung customer = new NguoiDung();
        customer.setUid("u_cust");
        customer.setVaiTro(Constants.ROLE_KHACH_HANG);
        repo.profileResult = customer;

        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);
        vm.loadProfile();

        vm.saveProfile("   ", "0901234567", "");
        assertNotNull(vm.getNameError().getValue());
        assertNull(vm.getPhoneError().getValue());
        assertEquals(0, repo.updateCalls);

        vm.saveProfile("Khách Hàng", "   ", "");
        assertNull(vm.getNameError().getValue());
        assertNotNull(vm.getPhoneError().getValue());
        assertEquals(0, repo.updateCalls);
    }

    @Test
    public void uploadAvatar_compressesAndUploadsAndUpdatesAvatarUrl() {
        FakeAuthRepository repo = new FakeAuthRepository();
        ProfileViewModel vm = new ProfileViewModel(
                repo,
                (ctx, uri) -> new File("avatar.jpg"),
                (file, cb) -> cb.onSuccess("https://res.cloudinary.com/xquu0iex/avatar_new.jpg", "pub_1"),
                Runnable::run
        );

        vm.uploadAvatar(null, null, true);

        assertFalse(Boolean.TRUE.equals(vm.getIsUploadingAvatar().getValue()));
        assertEquals("https://res.cloudinary.com/xquu0iex/avatar_new.jpg", vm.getAvatarUrl().getValue());
    }

    @Test
    public void saveProfile_validLandlordEdit_callsUpdateUserProfileAndEmitsSaveSuccess() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung landlord = new NguoiDung();
        landlord.setUid("u_landlord");
        landlord.setVaiTro(Constants.ROLE_CHU_TRO);
        landlord.setDanhSachNhaTro(Arrays.asList(
                new NhaTro("Trọ A", "ĐC A", 0.0, 0.0, ""),
                new NhaTro("Trọ B", "ĐC B", 0.0, 0.0, "")
        ));
        repo.profileResult = landlord;

        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);
        vm.loadProfile();
        vm.editProperty(0, new NhaTro("Trọ A Nâng Cấp", "Ngõ 10", 0.0, 0.0, ""));
        vm.deleteProperty(1);
        vm.saveProfile("  Trần Chủ Trọ  ", " 0911222333 ", "  Chủ dãy trọ uy tín  ");

        assertEquals(1, repo.updateCalls);
        assertEquals(Constants.ROLE_CHU_TRO, repo.lastRole);
        assertEquals("Trần Chủ Trọ", repo.lastName);
        assertEquals("0911222333", repo.lastPhone);
        assertEquals("Chủ dãy trọ uy tín", repo.lastBio);
        assertEquals(1, repo.lastProperties.size());
        assertEquals("Trọ A Nâng Cấp", repo.lastProperties.get(0).getTenNhaTro());
        assertTrue(Boolean.TRUE.equals(vm.getSaveSuccess().getValue()));
    }

    @Test
    public void saveProfile_beforeProfileLoaded_blocksSaveAndDoesNotOverwriteAvatarOrRole() {
        FakeAuthRepository repo = new FakeAuthRepository();
        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);

        vm.saveProfile("Nguyễn Văn A", "0901234567", "Bio");

        assertEquals(0, repo.updateCalls);
        assertEquals("Đang tải hồ sơ, vui lòng thử lại", vm.getToastMessage().getValue());
    }

    @Test
    public void saveProfile_withBaseAddress_persistsAddressAndCoordinates() {
        FakeAuthRepository repo = new FakeAuthRepository();
        NguoiDung customer = new NguoiDung();
        customer.setUid("u_cust");
        customer.setVaiTro(Constants.ROLE_KHACH_HANG);
        repo.profileResult = customer;

        ProfileViewModel vm = new ProfileViewModel(repo, (ctx, uri) -> null, (f, cb) -> {}, Runnable::run);
        vm.loadProfile();
        vm.saveProfile("Nguyễn A", "0901234567", "Bio", "144 Xuân Thủy", 21.0368, 105.7825, "w7er");

        assertEquals(1, repo.updateCalls);
        assertEquals("144 Xuân Thủy", repo.lastBaseAddress);
        assertEquals(21.0368, repo.lastBaseLat, 0.0001);
        assertEquals(105.7825, repo.lastBaseLng, 0.0001);
        assertEquals("w7er", repo.lastBaseGeohash);
        assertEquals("144 Xuân Thủy", customer.getDiaChiGoc());
        assertTrue(Boolean.TRUE.equals(vm.getSaveSuccess().getValue()));
    }
}
