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
}
