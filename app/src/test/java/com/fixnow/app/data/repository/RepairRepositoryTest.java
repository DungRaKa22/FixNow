package com.fixnow.app.data.repository;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.ListenerRegistration;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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

    @Test
    public void testMarkRepairInProgressRejectsNullAndEmptyRequestId() {
        RepairRepository repo = new RepairRepository(null);

        AtomicReference<Exception> nullError = new AtomicReference<>();
        AtomicBoolean nullSuccess = new AtomicBoolean(false);
        repo.markRepairInProgress(null, new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                nullSuccess.set(true);
            }

            @Override
            public void onError(Exception exception) {
                nullError.set(exception);
            }
        });
        assertFalse(nullSuccess.get());
        assertTrue(nullError.get() instanceof IllegalArgumentException);

        AtomicReference<Exception> emptyError = new AtomicReference<>();
        AtomicBoolean emptySuccess = new AtomicBoolean(false);
        repo.markRepairInProgress("   ", new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                emptySuccess.set(true);
            }

            @Override
            public void onError(Exception exception) {
                emptyError.set(exception);
            }
        });
        assertFalse(emptySuccess.get());
        assertTrue(emptyError.get() instanceof IllegalArgumentException);

        // Null callback must not throw
        repo.markRepairInProgress("", null);
    }

    @Test
    public void testSubmitRepairForReviewRejectsInvalidRequestIdAndFinalPrice() {
        RepairRepository repo = new RepairRepository(null);

        AtomicReference<Exception> nullIdError = new AtomicReference<>();
        AtomicBoolean nullIdSuccess = new AtomicBoolean(false);
        repo.submitRepairForReview(null, 200000L, 3, "Bảo hành 3 tháng", "", new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                nullIdSuccess.set(true);
            }

            @Override
            public void onError(Exception exception) {
                nullIdError.set(exception);
            }
        });
        assertFalse(nullIdSuccess.get());
        assertTrue(nullIdError.get() instanceof IllegalArgumentException);

        AtomicReference<Exception> emptyIdError = new AtomicReference<>();
        repo.submitRepairForReview("  ", 200000L, 3, "Bảo hành 3 tháng", "", new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(Exception exception) {
                emptyIdError.set(exception);
            }
        });
        assertTrue(emptyIdError.get() instanceof IllegalArgumentException);

        AtomicReference<Exception> zeroPriceError = new AtomicReference<>();
        repo.submitRepairForReview("req_001", 0L, 3, "Bảo hành 3 tháng", "", new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(Exception exception) {
                zeroPriceError.set(exception);
            }
        });
        assertTrue(zeroPriceError.get() instanceof IllegalArgumentException);

        AtomicReference<Exception> negativePriceError = new AtomicReference<>();
        repo.submitRepairForReview("req_001", -150000L, 3, "Bảo hành 3 tháng", "", new RepairRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(Exception exception) {
                negativePriceError.set(exception);
            }
        });
        assertTrue(negativePriceError.get() instanceof IllegalArgumentException);

        // Null callback must not throw
        repo.submitRepairForReview("req_001", 0L, 3, "", null, null);
    }

    @Test
    public void testListenToCustomerActiveRequestGuardsInvalidArgs() {
        RepairRepository repo = new RepairRepository(null);
        RepairRepository.RequestListener noopListener = new RepairRepository.RequestListener() {
            @Override
            public void onUpdate(YeuCauSuaChua request) {
            }

            @Override
            public void onError(Exception error) {
            }
        };

        assertNull(repo.listenToCustomerActiveRequest(null, noopListener));
        assertNull(repo.listenToCustomerActiveRequest("   ", noopListener));
        assertNull(repo.listenToCustomerActiveRequest("cust_123", null));
    }

    @Test
    public void testGeoTechnicianActiveJobListenerGuardsInvalidArgs() {
        GeoTechnicianRepository repo = new GeoTechnicianRepository(null);
        GeoTechnicianRepository.ActiveJobListener noopListener = new GeoTechnicianRepository.ActiveJobListener() {
            @Override
            public void onUpdate(YeuCauSuaChua job) {
            }

            @Override
            public void onError(Exception error) {
            }
        };

        assertNull(repo.listenToTechnicianActiveJob(null, noopListener));
        assertNull(repo.listenToTechnicianActiveJob("   ", noopListener));
        assertNull(repo.listenToTechnicianActiveJob("tech_123", null));
    }

    @Test
    public void testReviewWarrantyRepositoryProtectedConstructorWorksOnJvm() {
        ReviewWarrantyRepository fakeRepo = new ReviewWarrantyRepository(null) {
        };
        assertNotNull(fakeRepo);
    }
}
