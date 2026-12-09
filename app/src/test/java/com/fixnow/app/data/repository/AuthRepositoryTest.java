package com.fixnow.app.data.repository;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.ui.customer.CustomerMainActivity;
import com.fixnow.app.ui.technician.TechnicianMainActivity;
import com.fixnow.app.utils.Constants;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AuthRepositoryTest {

    @Test
    public void testRoleRoutingDestination() {
        // Kiểm tra phân luồng màn hình chính theo vai trò người dùng
        assertEquals(CustomerMainActivity.class, AuthRepository.resolveDestinationClass(Constants.ROLE_KHACH_HANG));
        assertEquals(CustomerMainActivity.class, AuthRepository.resolveDestinationClass(Constants.ROLE_CHU_TRO));
        assertEquals(TechnicianMainActivity.class, AuthRepository.resolveDestinationClass(Constants.ROLE_THO));
        assertEquals(CustomerMainActivity.class, AuthRepository.resolveDestinationClass(null));
    }

    @Test
    public void testLandlordRoutesToCustomerHome() {
        assertEquals(CustomerMainActivity.class, AuthRepository.resolveDestinationClass(Constants.ROLE_CHU_TRO));

        List<NhaTro> merged = AuthRepository.mergeLandlordProperty(
                Collections.emptyList(),
                new NhaTro("Nhà trọ Sinh Viên", "Ngõ 68 Cầu Giấy", 0.0, 0.0, "")
        );
        assertNotNull(merged);
        assertEquals(1, merged.size());
        assertEquals("Nhà trọ Sinh Viên", merged.get(0).getTenNhaTro());
        assertEquals(0.0, merged.get(0).getViDo(), 0.0001);
    }

    @Test
    public void testEmailPasswordValidation() {
        assertFalse(AuthRepository.isValidEmail(null));
        assertFalse(AuthRepository.isValidEmail(""));
        assertFalse(AuthRepository.isValidEmail("invalid-email"));
        assertTrue(AuthRepository.isValidEmail("user@example.com"));

        assertFalse(AuthRepository.isValidPassword(null));
        assertFalse(AuthRepository.isValidPassword("12345")); // Dưới 6 ký tự
        assertTrue(AuthRepository.isValidPassword("123456"));  // Đúng 6 ký tự
        assertTrue(AuthRepository.isValidPassword("StrongPass@123"));
    }

    @Test
    public void testTechnicianSkillValidation() {
        NguoiDung tho = new NguoiDung();
        tho.setVaiTro(Constants.ROLE_THO);

        // Thợ chưa chọn kỹ năng -> Không hợp lệ
        assertFalse(AuthRepository.isValidProfileForRegistration(tho));

        // Thợ đã chọn kỹ năng Điện -> Hợp lệ
        tho.setKyNang(Collections.singletonList(Constants.CAT_DIEN));
        assertTrue(AuthRepository.isValidProfileForRegistration(tho));
    }

    @Test
    public void testLandlordValidation() {
        NguoiDung chuTro = new NguoiDung();
        chuTro.setVaiTro(Constants.ROLE_CHU_TRO);

        // Chủ trọ chưa có nhà trọ -> Không hợp lệ
        assertFalse(AuthRepository.isValidProfileForRegistration(chuTro));

        // Chủ trọ đã có thông tin nhà trọ -> Hợp lệ
        chuTro.setDanhSachNhaTro(Collections.singletonList(
                new NhaTro("Nhà trọ A", "123 Đường B", 10.7, 106.6, "w4rqp")
        ));
        assertTrue(AuthRepository.isValidProfileForRegistration(chuTro));
    }

    @Test
    public void testCustomerValidation() {
        NguoiDung khach = new NguoiDung();
        khach.setVaiTro(Constants.ROLE_KHACH_HANG);

        // Khách hàng không yêu cầu kỹ năng hay nhà trọ bắt buộc -> Hợp lệ
        assertTrue(AuthRepository.isValidProfileForRegistration(khach));
    }

    @Test
    public void testReplaceAndRemoveLandlordPropertyGuardsLastItem() {
        List<NhaTro> list = Arrays.asList(
                new NhaTro("Trọ A", "Địa chỉ A", 21.0, 105.8, "w7er"),
                new NhaTro("Trọ B", "Địa chỉ B", 21.1, 105.9, "w7es")
        );

        List<NhaTro> replaced = AuthRepository.replaceLandlordProperty(
                list, 1, new NhaTro("  Trọ B Mới  ", "  Ngõ 99  ", 0.0, 0.0, "")
        );
        assertEquals(2, replaced.size());
        assertEquals("Trọ B Mới", replaced.get(1).getTenNhaTro());
        assertEquals("Ngõ 99", replaced.get(1).getDiaChi());

        List<NhaTro> afterRemoveOne = AuthRepository.removeLandlordProperty(replaced, 0);
        assertNotNull(afterRemoveOne);
        assertEquals(1, afterRemoveOne.size());
        assertEquals("Trọ B Mới", afterRemoveOne.get(0).getTenNhaTro());

        // Không được phép xóa cơ sở cuối cùng (firestore.rules yêu cầu size >= 1)
        assertNull(AuthRepository.removeLandlordProperty(afterRemoveOne, 0));
    }

    @Test
    public void testNormalizeSkillsForRoleDeduplicatesAndFiltersInvalid() {
        List<String> normalized = AuthRepository.normalizeSkillsForRole(
                Arrays.asList(Constants.CAT_DIEN, "UNKNOWN", Constants.CAT_NUOC, Constants.CAT_DIEN, null, "")
        );
        assertEquals(Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC), normalized);
    }

    @Test
    public void testBuildProfileUpdateMapEnforcesRoleAndImmutableFieldBoundaries() {
        Map<String, Object> customerMap = AuthRepository.buildProfileUpdateMap(
                Constants.ROLE_KHACH_HANG, "Nguyễn A", "0901234567", "Giới thiệu",
                "https://res.cloudinary.com/demo/avatar.jpg",
                Collections.singletonList(Constants.CAT_DIEN),
                Collections.singletonList(new NhaTro("Trọ X", "ĐC", 0.0, 0.0, ""))
        );
        assertEquals("Nguyễn A", customerMap.get("hoTen"));
        assertEquals("0901234567", customerMap.get("soDienThoai"));
        assertEquals("Giới thiệu", customerMap.get("gioiThieu"));
        assertEquals("https://res.cloudinary.com/demo/avatar.jpg", customerMap.get("anhDaiDien"));
        assertFalse(customerMap.containsKey("kyNang"));
        assertFalse(customerMap.containsKey("danhSachNhaTro"));
        assertFalse(customerMap.containsKey("uid"));
        assertFalse(customerMap.containsKey("email"));
        assertFalse(customerMap.containsKey("vaiTro"));
        assertFalse(customerMap.containsKey("diemDanhGia"));
        assertFalse(customerMap.containsKey("soDonHoanThanh"));
        assertFalse(customerMap.containsKey("ngayTao"));

        Map<String, Object> techMap = AuthRepository.buildProfileUpdateMap(
                Constants.ROLE_THO, "Thợ B", "0909998888", "", "",
                Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC), null
        );
        assertTrue(techMap.containsKey("kyNang"));
        assertFalse(techMap.containsKey("danhSachNhaTro"));

        Map<String, Object> landlordMap = AuthRepository.buildProfileUpdateMap(
                Constants.ROLE_CHU_TRO, "Chủ C", "0912345678", "", "",
                null, Collections.singletonList(new NhaTro("Trọ C", "ĐC C", 0.0, 0.0, ""))
        );
        assertTrue(landlordMap.containsKey("danhSachNhaTro"));
        assertFalse(landlordMap.containsKey("kyNang"));
    }

    @Test
    public void testSanitizeAvatarUrlAndDisplayNameAndPhoneBounds() {
        assertEquals("", AuthRepository.sanitizeAvatarUrl(null));
        assertEquals("", AuthRepository.sanitizeAvatarUrl("   "));
        assertEquals("", AuthRepository.sanitizeAvatarUrl("content://media/external/images/1"));
        assertEquals("", AuthRepository.sanitizeAvatarUrl("file:///sdcard/avatar.png"));
        assertEquals("https://lh3.googleusercontent.com/a/avatar",
                AuthRepository.sanitizeAvatarUrl("  https://lh3.googleusercontent.com/a/avatar  "));
        assertEquals("http://example.com/pic.jpg",
                AuthRepository.sanitizeAvatarUrl("http://example.com/pic.jpg"));

        StringBuilder tooLongUrl = new StringBuilder("https://example.com/");
        while (tooLongUrl.length() <= 1001) {
            tooLongUrl.append('a');
        }
        assertEquals("", AuthRepository.sanitizeAvatarUrl(tooLongUrl.toString()));

        assertEquals("", AuthRepository.sanitizeDisplayName(null));
        assertEquals("", AuthRepository.sanitizeDisplayName("   "));
        assertEquals("Trần Minh", AuthRepository.sanitizeDisplayName("  Trần Minh  "));
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 135; i++) {
            longName.append('N');
        }
        String sanitizedLongName = AuthRepository.sanitizeDisplayName(longName.toString());
        assertEquals(100, sanitizedLongName.length());

        assertFalse(AuthRepository.isValidPhone(null));
        assertFalse(AuthRepository.isValidPhone("   "));
        assertTrue(AuthRepository.isValidPhone("0909123456"));
        assertTrue(AuthRepository.isValidPhone("  +84 909 123 456  "));
        assertFalse(AuthRepository.isValidPhone("012345678901234567891")); // 21 chars
    }

    @Test
    public void testGoogleAuthOutcomeFactories() {
        NguoiDung user = new NguoiDung();
        user.setUid("u_existing");
        AuthRepository.GoogleAuthOutcome existingOutcome = AuthRepository.GoogleAuthOutcome.existing(user);
        assertTrue(existingOutcome.isExistingUser());
        assertEquals(user, existingOutcome.getExistingUser());
        assertNull(existingOutcome.getPendingGoogleUser());

        AuthRepository.PendingGoogleUser pending = new AuthRepository.PendingGoogleUser(
                "u_new", "new@gmail.com", "  Minh Google  ", "content://bad/avatar"
        );
        assertEquals("u_new", pending.getUid());
        assertEquals("new@gmail.com", pending.getEmail());
        assertEquals("Minh Google", pending.getDisplayName());
        assertEquals("", pending.getPhotoUrl());

        AuthRepository.GoogleAuthOutcome onboardingOutcome = AuthRepository.GoogleAuthOutcome.needsOnboarding(pending);
        assertFalse(onboardingOutcome.isExistingUser());
        assertNull(onboardingOutcome.getExistingUser());
        assertEquals(pending, onboardingOutcome.getPendingGoogleUser());
    }

    @Test
    public void testCompleteGoogleRegistrationRejectsUnauthenticatedAndInvalidFields() {
        // 1. Chưa đăng nhập (currentUser == null) -> từ chối ngay
        AuthRepository unauthRepo = new AuthRepository(null, null);
        NguoiDung validProfile = new NguoiDung();
        validProfile.setHoTen("Nguyễn B");
        validProfile.setSoDienThoai("0901112222");
        validProfile.setVaiTro(Constants.ROLE_KHACH_HANG);

        final Exception[] unauthErr = new Exception[1];
        unauthRepo.completeGoogleRegistration(validProfile, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung result) {
            }

            @Override
            public void onError(Exception exception) {
                unauthErr[0] = exception;
            }
        });
        assertNotNull(unauthErr[0]);

        // 2. Có phiên Google hợp lệ nhưng thiếu SĐT hoặc SĐT > 20 ký tự -> từ chối
        final NguoiDung[] persisted = new NguoiDung[1];
        AuthRepository stubRepo = new AuthRepository(null, null) {
            @Override
            public PendingGoogleUser getPendingGoogleUser() {
                return new PendingGoogleUser(
                        "google_uid_1",
                        "google.user@gmail.com",
                        "Google Display Name",
                        "https://lh3.googleusercontent.com/a/photo123"
                );
            }

            @Override
            protected void persistNewUserProfile(String uid, NguoiDung profile, Callback<NguoiDung> callback) {
                persisted[0] = profile;
                callback.onSuccess(profile);
            }
        };

        NguoiDung missingPhone = new NguoiDung();
        missingPhone.setHoTen("Nguyễn B");
        missingPhone.setSoDienThoai("   ");
        missingPhone.setVaiTro(Constants.ROLE_KHACH_HANG);

        final Exception[] phoneErr = new Exception[1];
        stubRepo.completeGoogleRegistration(missingPhone, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung result) {
            }

            @Override
            public void onError(Exception exception) {
                phoneErr[0] = exception;
            }
        });
        assertNotNull(phoneErr[0]);
        assertNull(persisted[0]);

        // 3. KHACH_HANG với tên > 100 ký tự, avatar lỗi và cố tình bật trangThaiTrucTuyen=true
        // -> tự cắt tên về 100, rơi về photoUrl Google hợp lệ, ép trangThaiTrucTuyen=false
        StringBuilder overlongName = new StringBuilder();
        for (int i = 0; i < 120; i++) {
            overlongName.append('K');
        }
        NguoiDung customer = new NguoiDung();
        customer.setHoTen(overlongName.toString());
        customer.setSoDienThoai(" 0988777666 ");
        customer.setAnhDaiDien("content://invalid");
        customer.setVaiTro(Constants.ROLE_KHACH_HANG);
        customer.setTrangThaiTrucTuyen(true);

        stubRepo.completeGoogleRegistration(customer, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung result) {
            }

            @Override
            public void onError(Exception exception) {
            }
        });

        assertNotNull(persisted[0]);
        assertEquals("google_uid_1", persisted[0].getUid());
        assertEquals("google.user@gmail.com", persisted[0].getEmail());
        assertEquals(100, persisted[0].getHoTen().length());
        assertEquals("0988777666", persisted[0].getSoDienThoai());
        assertEquals("https://lh3.googleusercontent.com/a/photo123", persisted[0].getAnhDaiDien());
        assertFalse(persisted[0].isTrangThaiTrucTuyen());
        assertEquals(0.0, persisted[0].getDiemDanhGia(), 0.0001);
        assertEquals(0, persisted[0].getSoDonHoanThanh());
        assertTrue(persisted[0].getNgayTao() > 0);
    }

    @Test
    public void testBaseAddressSanitizationAndUpdateMapsForAllThreeRoles() {
        assertEquals("", AuthRepository.sanitizeBaseAddress(null));
        assertEquals("", AuthRepository.sanitizeBaseAddress("   "));
        assertEquals("144 Xuân Thủy, Cầu Giấy", AuthRepository.sanitizeBaseAddress("  144 Xuân Thủy, Cầu Giấy  "));

        StringBuilder overlong = new StringBuilder();
        for (int i = 0; i < 340; i++) {
            overlong.append('A');
        }
        assertEquals(300, AuthRepository.sanitizeBaseAddress(overlong.toString()).length());

        Map<String, Object> baseMap = AuthRepository.buildBaseAddressUpdateMap(
                "  144 Xuân Thủy  ", 21.0368, 105.7825, ""
        );
        assertEquals("144 Xuân Thủy", baseMap.get("diaChiGoc"));
        assertEquals(21.0368, (Double) baseMap.get("viDo"), 0.0001);
        assertEquals(105.7825, (Double) baseMap.get("kinhDo"), 0.0001);
        assertFalse(((String) baseMap.get("geohash")).isEmpty());

        for (String role : Arrays.asList(Constants.ROLE_KHACH_HANG, Constants.ROLE_CHU_TRO, Constants.ROLE_THO)) {
            Map<String, Object> profileMap = AuthRepository.buildProfileUpdateMap(
                    role,
                    "Nguyễn Văn A",
                    "0901234567",
                    "",
                    "",
                    Constants.ROLE_THO.equals(role) ? Collections.singletonList(Constants.CAT_DIEN) : null,
                    Constants.ROLE_CHU_TRO.equals(role)
                            ? Collections.singletonList(new NhaTro("Trọ A", "ĐC A", 0.0, 0.0, ""))
                            : null,
                    "Số 1 Đại Cồ Việt",
                    21.007,
                    105.843,
                    ""
            );
            assertEquals("Số 1 Đại Cồ Việt", profileMap.get("diaChiGoc"));
            assertEquals(21.007, (Double) profileMap.get("viDo"), 0.0001);
            assertEquals(105.843, (Double) profileMap.get("kinhDo"), 0.0001);
            assertFalse(((String) profileMap.get("geohash")).isEmpty());
        }

        NguoiDung user = new NguoiDung();
        assertFalse(user.hasValidBaseCoordinates());
        user.setViDo(21.036);
        user.setKinhDo(105.782);
        assertTrue(user.hasValidBaseCoordinates());
    }
}
