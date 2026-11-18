package com.fixnow.app.data.repository;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.ListenerRegistration;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RepairRepositoryTest {

    @Test
    public void testComputeGeoHash() {
        // Tọa độ Cầu Giấy, Hà Nội: 21.036237, 105.790583
        String hash = RepairRepository.computeGeoHash(21.036237, 105.790583);
        assertNotNull(hash);
        assertTrue("GeoHash phải có độ dài tiêu chuẩn", hash.length() >= 5);
        assertEquals(GeoFireUtils.getGeoHashForLocation(new GeoLocation(21.036237, 105.790583)), hash);
    }

    @Test
    public void testFormatPriceVnd() {
        assertEquals("180.000 ₫", RepairRepository.formatVnd(180000));
        assertEquals("1.250.000 ₫", RepairRepository.formatVnd(1250000));
        assertEquals("0 ₫", RepairRepository.formatVnd(0));
    }

    @Test
    public void testPrepareRequestForSubmission() {
        YeuCauSuaChua request = new YeuCauSuaChua();
        request.setMoTaSuCo("Vỡ ống nước lavabo");
        request.setViDo(21.036237);
        request.setKinhDo(105.790583);

        KetQuaChanDoanAi ai = new KetQuaChanDoanAi();
        ai.setCategoryCode(Constants.CAT_NUOC);
        request.setChanDoanAi(ai);

        RepairRepository.prepareRequestForSubmission(request, "user_123", "Nguyễn Văn A", "0901234567");

        assertEquals(Constants.STATUS_CHO_BAO_GIA, request.getTrangThai());
        assertEquals(Constants.CAT_NUOC, request.getChuyenMon());
        assertEquals("user_123", request.getMaKhachHang());
        assertEquals("Nguyễn Văn A", request.getTenKhachHang());
        assertEquals("0901234567", request.getSoDienThoaiKhach());
        assertNotNull(request.getGeohash());
        assertTrue(request.getNgayTao() > 0);
    }

    @Test
    public void testListenerRemovedOnStop() {
        // Review Focus #3: Quản lý vòng đời ListenerRegistration để tránh leak Firestore read quota
        AtomicBoolean removed = new AtomicBoolean(false);
        ListenerRegistration mockRegistration = () -> removed.set(true);

        RepairRepository.safeRemoveListener(mockRegistration);
        assertTrue("safeRemoveListener phải gọi remove() trên ListenerRegistration", removed.get());

        // Gọi safeRemoveListener với null không ném ngoại lệ
        RepairRepository.safeRemoveListener(null);
    }

    @Test
    public void testCanAcceptQuotationStatusCheck() {
        assertTrue(RepairRepository.canAcceptQuotation(Constants.STATUS_CHO_BAO_GIA));
        assertFalse(RepairRepository.canAcceptQuotation(Constants.STATUS_DA_CHOT));
        assertFalse(RepairRepository.canAcceptQuotation(Constants.STATUS_DANG_SUA));
        assertFalse(RepairRepository.canAcceptQuotation(Constants.STATUS_DA_HUY));
        assertFalse(RepairRepository.canAcceptQuotation(null));
    }
}
