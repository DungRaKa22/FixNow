package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.utils.FixBotFeedbackHelper;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class JobDetailQuoteViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String uid = "tech_88";
        int profileCalls = 0;
        NguoiDung profileToReturn;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public String getCurrentUserId() {
            return uid;
        }

        @Override
        public void getCurrentUserProfile(Callback<NguoiDung> callback) {
            profileCalls++;
            if (profileToReturn != null) {
                callback.onSuccess(profileToReturn);
            } else {
                callback.onError(new Exception("Not found"));
            }
        }
    }

    private static class FakeGeoTechnicianRepository extends GeoTechnicianRepository {
        int submitCalls = 0;
        BaoGia capturedQuotation;
        String quoteIdToReturn = "quote_777";
        Exception errorToReturn;

        FakeGeoTechnicianRepository() {
            super(null);
        }

        @Override
        public void submitQuotation(BaoGia quotation, Callback<String> callback) {
            submitCalls++;
            capturedQuotation = quotation;
            if (errorToReturn != null) {
                callback.onError(errorToReturn);
            } else {
                callback.onSuccess(quoteIdToReturn);
            }
        }
    }

    @Test
    public void testEvaluatePriceInputHandlesFormattingAndFixBotThresholds() {
        JobDetailQuoteViewModel vm = new JobDetailQuoteViewModel(
                new FakeAuthRepository(),
                new FakeGeoTechnicianRepository()
        );

        vm.evaluatePriceInput("", 180_000L, 300_000L);
        assertEquals(FixBotFeedbackHelper.QuoteAdviceLevel.EMPTY, vm.getPriceFeedback().getValue().level);

        vm.evaluatePriceInput("240.000", 180_000L, 300_000L);
        assertEquals(FixBotFeedbackHelper.QuoteAdviceLevel.IN_AI_RANGE, vm.getPriceFeedback().getValue().level);

        vm.evaluatePriceInput("350,000", 180_000L, 300_000L);
        assertEquals(FixBotFeedbackHelper.QuoteAdviceLevel.SLIGHTLY_HIGH, vm.getPriceFeedback().getValue().level);

        vm.evaluatePriceInput("450000", 180_000L, 300_000L);
        assertEquals(FixBotFeedbackHelper.QuoteAdviceLevel.OVER_PRICE_ALERT, vm.getPriceFeedback().getValue().level);

        vm.evaluatePriceInput("250000", 0L, 0L);
        assertEquals(FixBotFeedbackHelper.QuoteAdviceLevel.NO_AI_REF, vm.getPriceFeedback().getValue().level);

        vm.evaluatePriceInput("abc", 180_000L, 300_000L);
        assertEquals(FixBotFeedbackHelper.QuoteAdviceLevel.EMPTY, vm.getPriceFeedback().getValue().level);
    }

    @Test
    public void testSubmitQuotationValidationAndSuccessWithTechProfile() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_88");
        tech.setHoTen("Trần Văn Hùng");
        tech.setSoDienThoai("0909111222");
        tech.setDiemDanhGia(4.9);
        tech.setSoDonHoanThanh(24);
        authRepo.profileToReturn = tech;

        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();
        JobDetailQuoteViewModel vm = new JobDetailQuoteViewModel(authRepo, geoRepo);
        vm.loadTechnicianProfile();
        vm.loadTechnicianProfile(); // duplicate call ignored
        assertEquals(1, authRepo.profileCalls);

        YeuCauSuaChua job = new YeuCauSuaChua();
        job.setMaYeuCau("req_44");

        // Empty price -> error
        vm.submitQuotation(job, 1.5, "", "Công thợ", "20");
        assertNotNull(vm.getQuotedPriceError().getValue());
        assertEquals(0, geoRepo.submitCalls);

        // Non-positive price -> error
        vm.submitQuotation(job, 1.5, "0", "Công thợ", "20");
        assertNotNull(vm.getQuotedPriceError().getValue());
        assertEquals(0, geoRepo.submitCalls);

        // Valid formatted price + non-numeric ETA falls back to 15 minutes
        vm.submitQuotation(job, 1.5, "250.000", "Công 150k + linh kiện 100k", "abc");
        assertEquals(1, geoRepo.submitCalls);
        assertNull(vm.getQuotedPriceError().getValue());
        assertFalse(Boolean.TRUE.equals(vm.getIsSubmitting().getValue()));
        assertEquals("quote_777", vm.getSubmitSuccessQuoteId().getValue());
        assertEquals(250_000L, geoRepo.capturedQuotation.getGiaDeXuat());
        assertEquals(15, geoRepo.capturedQuotation.getThoiGianDuKienPhut());
        assertEquals("tech_88", geoRepo.capturedQuotation.getMaTho());
        assertEquals("Trần Văn Hùng", geoRepo.capturedQuotation.getTenTho());
        assertEquals(4.9, geoRepo.capturedQuotation.getDiemDanhGiaTho(), 0.01);
        assertEquals(24, geoRepo.capturedQuotation.getSoDonThoHoanThanh());
    }

    @Test
    public void testSubmitQuotationErrorResetsLoadingAndEmitsToast() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();
        geoRepo.errorToReturn = new Exception("Mất kết nối");

        JobDetailQuoteViewModel vm = new JobDetailQuoteViewModel(authRepo, geoRepo);
        YeuCauSuaChua job = new YeuCauSuaChua();
        job.setMaYeuCau("req_55");

        vm.submitQuotation(job, 2.0, "300000", "Trọn gói", "25");

        assertFalse(Boolean.TRUE.equals(vm.getIsSubmitting().getValue()));
        assertNull(vm.getSubmitSuccessQuoteId().getValue());
        assertEquals("Mất kết nối", vm.getToastMessage().getValue());
        assertEquals("tech_88", geoRepo.capturedQuotation.getMaTho());
        assertEquals(25, geoRepo.capturedQuotation.getThoiGianDuKienPhut());
    }
}
