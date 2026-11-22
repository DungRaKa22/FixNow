package com.fixnow.app.data.repository;

import com.fixnow.app.data.local.FixNowDatabase;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.ui.adapter.WarrantyHistoryAdapter;
import com.fixnow.app.utils.Constants;

import org.junit.Test;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ReviewWarrantyTransactionTest {

    @Test
    public void testComputeNewAverageRating() {
        // Trường hợp thợ mới chưa có đơn nào
        double r1 = ReviewWarrantyRepository.computeNewAverageRating(0.0, 0, 5.0);
        assertEquals(5.0, r1, 0.01);

        // Trường hợp thợ đã có 1 đơn 5 sao, đơn tiếp theo được 4 sao -> (5 + 4) / 2 = 4.5
        double r2 = ReviewWarrantyRepository.computeNewAverageRating(5.0, 1, 4.0);
        assertEquals(4.5, r2, 0.01);

        // Trường hợp thợ có 9 đơn trung bình 4.8 sao, đơn thứ 10 được 5 sao -> (4.8 * 9 + 5.0) / 10 = (43.2 + 5.0) / 10 = 4.82 -> làm tròn 4.8
        double r3 = ReviewWarrantyRepository.computeNewAverageRating(4.8, 9, 5.0);
        assertEquals(4.8, r3, 0.05);

        // Trường hợp điểm đánh giá mới nằm ngoài khoảng [1.0, 5.0] thì được clamp an toàn
        double rClamped = ReviewWarrantyRepository.computeNewAverageRating(4.0, 1, 6.0);
        assertEquals(4.5, rClamped, 0.01);
    }

    @Test
    public void testCalculateWarrantyExpiryAndRemainingDays() {
        long now = 1700000000000L; // Mock timestamp
        int months = 6;

        long expiry = ReviewWarrantyRepository.calculateWarrantyExpiry(now, months);
        assertTrue(expiry > now);

        // Kiểm tra số ngày còn lại khi chưa hết hạn (sau 30 ngày)
        long currentMockTime = now + TimeUnit.DAYS.toMillis(30);
        long remainingDays = ReviewWarrantyRepository.calculateRemainingWarrantyDays(expiry, currentMockTime);
        assertTrue("Số ngày còn lại phải lớn hơn 0", remainingDays > 0);
        assertTrue("Phiếu bảo hành phải còn hiệu lực", ReviewWarrantyRepository.isWarrantyValid(expiry, currentMockTime));

        // Kiểm tra khi đã quá hạn bảo hành
        long expiredMockTime = expiry + TimeUnit.DAYS.toMillis(5);
        long remainingExpired = ReviewWarrantyRepository.calculateRemainingWarrantyDays(expiry, expiredMockTime);
        assertEquals(0, remainingExpired);
        assertFalse("Phiếu bảo hành đã hết hạn", ReviewWarrantyRepository.isWarrantyValid(expiry, expiredMockTime));
    }

    @Test
    public void testBuildBaoHanhEntity() {
        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMaYeuCau("REQ-12345");
        req.setMaKhachHang("USER-KHACH");
        req.setTenKhachHang("Trần Thị Mai");
        req.setMaThoDuocChon("USER-THO");
        req.setTenThoDuocChon("Nguyễn Văn Hùng");
        req.setSoDienThoaiTho("0908889999");
        req.setGiaCuoiCung(250000);
        req.setSoThangBaoHanh(3);
        req.setDieuKhoanBaoHanh("Bảo hành linh kiện 90 ngày kể từ ngày sửa");
        req.setDanhSachAnhSauSua(Collections.singletonList("https://res.cloudinary.com/demo/image/after.jpg"));

        long now = System.currentTimeMillis();
        BaoHanhDanhGia entity = ReviewWarrantyRepository.buildBaoHanhEntity(
                req, 5.0f, "Thợ sửa rất tận tình, quạt chạy êm ru!", now
        );

        assertNotNull(entity);
        assertEquals("REQ-12345", entity.getMaYeuCau());
        assertEquals("USER-KHACH", entity.getMaKhachHang());
        assertEquals("USER-THO", entity.getMaTho());
        assertEquals("Nguyễn Văn Hùng", entity.getTenTho());
        assertEquals("0908889999", entity.getSoDienThoaiTho());
        assertEquals(250000, entity.getGiaCuoiCung());
        assertEquals(3, entity.getSoThangBaoHanh());
        assertEquals(5.0f, entity.getSoSaoDanhGia(), 0.01f);
        assertEquals("Thợ sửa rất tận tình, quạt chạy êm ru!", entity.getNhanXet());
        assertTrue(entity.getNgayHetHanBaoHanh() > now);

        req.setSoDienThoaiTho(null);
        BaoHanhDanhGia entityNullPhone = ReviewWarrantyRepository.buildBaoHanhEntity(req, 5.0f, "", now);
        assertEquals("", entityNullPhone.getSoDienThoaiTho());
    }

    @Test
    public void testBuildWarrantyReRequestDescription_activeExpiredAndNullFields() {
        BaoHanhDanhGia item = new BaoHanhDanhGia();
        item.setMaHoSo("BH-REQ-1");
        item.setTenTho("Nguyễn Văn Hùng");
        item.setTomTatSuCo("Chập aptomat phòng khách");

        String activeDesc = WarrantyHistoryAdapter.buildWarrantyReRequestDescription(item, true);
        assertTrue(activeDesc.contains("#BH-REQ-1"));
        assertTrue(activeDesc.contains("Nguyễn Văn Hùng"));
        assertTrue(activeDesc.contains("Chập aptomat phòng khách"));
        assertTrue(activeDesc.startsWith("[Yêu cầu bảo hành"));

        String expiredDesc = WarrantyHistoryAdapter.buildWarrantyReRequestDescription(item, false);
        assertTrue(expiredDesc.contains("#BH-REQ-1"));
        assertTrue(expiredDesc.contains("Chập aptomat phòng khách"));
        assertTrue(expiredDesc.startsWith("[Đặt sửa lại"));

        BaoHanhDanhGia emptyItem = new BaoHanhDanhGia();
        emptyItem.setMaHoSo("");
        String safeDesc = WarrantyHistoryAdapter.buildWarrantyReRequestDescription(emptyItem, true);
        assertNotNull(safeDesc);
        assertFalse(safeDesc.contains("null"));
    }

    @Test
    public void testFixNowDatabaseMigration1To2Exists() {
        assertNotNull(FixNowDatabase.MIGRATION_1_2);
        assertEquals(1, FixNowDatabase.MIGRATION_1_2.startVersion);
        assertEquals(2, FixNowDatabase.MIGRATION_1_2.endVersion);
    }
}
