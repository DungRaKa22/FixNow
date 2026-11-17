package com.fixnow.app.ui.adapter;

import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BaoGiaPriceAlertTest {

    @Test
    public void testPriceAlertThreshold() {
        long aiMaxPrice = 300000; // Giá trần AI: 300.000 VNĐ

        // Ngưỡng cảnh báo: > 1.3 * aiMaxPrice = 390.000 VNĐ
        // Thợ 1: Báo giá 220.000 VNĐ (thấp hơn trần) -> Không cảnh báo
        assertFalse(BaoGiaAdapter.isPriceHighAlert(220000, aiMaxPrice));

        // Thợ 2: Báo giá 350.000 VNĐ (cao hơn trần nhưng <= 1.3x) -> Không cảnh báo đỏ
        assertFalse(BaoGiaAdapter.isPriceHighAlert(350000, aiMaxPrice));

        // Thợ 3: Báo giá 390.000 VNĐ (đúng 1.3x) -> Không cảnh báo
        assertFalse(BaoGiaAdapter.isPriceHighAlert(390000, aiMaxPrice));

        // Thợ 4: Báo giá 420.000 VNĐ (> 1.3x, cao hơn 40%) -> CẢNH BÁO ĐỎ
        assertTrue(BaoGiaAdapter.isPriceHighAlert(420000, aiMaxPrice));

        // Nếu aiMaxPrice = 0 (không có AI) -> Không cảnh báo
        assertFalse(BaoGiaAdapter.isPriceHighAlert(500000, 0));
    }

    @Test
    public void testPriceDifferencePercent() {
        long aiMaxPrice = 300000;
        int percent = BaoGiaAdapter.calculateOverPricePercent(420000, aiMaxPrice);
        assertEquals(40, percent); // (420000 - 300000) / 300000 = 40%

        int percentLow = BaoGiaAdapter.calculateOverPricePercent(250000, aiMaxPrice);
        assertEquals(0, percentLow);
    }

    @Test
    public void testApplyAcceptedQuote() {
        YeuCauSuaChua request = new YeuCauSuaChua();
        request.setMaYeuCau("req_001");
        request.setTrangThai(Constants.STATUS_CHO_BAO_GIA);

        BaoGia quote = new BaoGia();
        quote.setMaBaoGia("quote_123");
        quote.setMaTho("tho_888");
        quote.setTenTho("Nguyễn Văn Hùng");
        quote.setSoDienThoaiTho("0908889999");
        quote.setGiaDeXuat(220000);

        BaoGiaAdapter.applyAcceptedQuote(request, quote);

        assertEquals(Constants.STATUS_DA_CHOT, request.getTrangThai());
        assertEquals("quote_123", request.getMaBaoGiaDuocChon());
        assertEquals("tho_888", request.getMaThoDuocChon());
        assertEquals("Nguyễn Văn Hùng", request.getTenThoDuocChon());
        assertEquals("0908889999", request.getSoDienThoaiTho());
        assertEquals(220000, request.getGiaThoaThuan());
        assertEquals(Constants.QUOTE_CHAP_NHAN, quote.getTrangThai());
    }
}
