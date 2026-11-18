package com.fixnow.app.data.repository;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.ui.customer.CustomerMainActivity;
import com.fixnow.app.ui.technician.TechnicianMainActivity;
import com.fixnow.app.utils.Constants;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
}
