package com.fixnow.app.ui.viewmodel;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CompleteReviewViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeReviewWarrantyRepository extends ReviewWarrantyRepository {
        int transactionCalls = 0;
        float capturedRating;
        String capturedComment;
        BaoHanhDanhGia resultToReturn;
        Exception errorToReturn;

        FakeReviewWarrantyRepository() {
            super(null);
        }

        @Override
        public void completeJobAndReviewTransaction(Context context,
                                                    YeuCauSuaChua request,
                                                    float rating,
                                                    String reviewComment,
                                                    Callback<BaoHanhDanhGia> callback) {
            transactionCalls++;
            capturedRating = rating;
            capturedComment = reviewComment;
            if (errorToReturn != null) {
                callback.onError(errorToReturn);
            } else {
                callback.onSuccess(resultToReturn);
            }
        }
    }

    @Test
    public void testSubmitReviewRejectsInvalidRequest() {
        FakeReviewWarrantyRepository repo = new FakeReviewWarrantyRepository();
        CompleteReviewViewModel vm = new CompleteReviewViewModel(repo);

        vm.submitReview(null, null, 5.0f, "Tốt");
        assertEquals(0, repo.transactionCalls);
        assertNotNull(vm.getErrorMessage().getValue());

        YeuCauSuaChua missingTech = new YeuCauSuaChua();
        missingTech.setMaYeuCau("req_1");
        vm.submitReview(null, missingTech, 5.0f, "Tốt");
        assertEquals(0, repo.transactionCalls);
        assertNotNull(vm.getErrorMessage().getValue());
    }

    @Test
    public void testSubmitReviewClampsRatingAndEmitsCompletedWarranty() {
        FakeReviewWarrantyRepository repo = new FakeReviewWarrantyRepository();
        BaoHanhDanhGia warranty = new BaoHanhDanhGia();
        warranty.setMaHoSo("BH-req_1");
        repo.resultToReturn = warranty;

        CompleteReviewViewModel vm = new CompleteReviewViewModel(repo);
        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMaYeuCau("req_1");
        req.setMaThoDuocChon("tho_1");

        vm.submitReview(null, req, 0.0f, "  Đúng giờ, sạch sẽ  ");

        assertEquals(1, repo.transactionCalls);
        assertEquals(1.0f, repo.capturedRating, 0.01f);
        assertEquals("Đúng giờ, sạch sẽ", repo.capturedComment);
        assertFalse(Boolean.TRUE.equals(vm.getIsSubmitting().getValue()));
        assertNull(vm.getErrorMessage().getValue());
        assertEquals(warranty, vm.getCompletedWarranty().getValue());
    }

    @Test
    public void testSubmitReviewErrorResetsSubmittingAndSetsErrorMessage() {
        FakeReviewWarrantyRepository repo = new FakeReviewWarrantyRepository();
        repo.errorToReturn = new Exception("Transaction failed");

        CompleteReviewViewModel vm = new CompleteReviewViewModel(repo);
        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMaYeuCau("req_2");
        req.setMaThoDuocChon("tho_2");

        vm.submitReview(null, req, 4.5f, "Ổn");

        assertFalse(Boolean.TRUE.equals(vm.getIsSubmitting().getValue()));
        assertNull(vm.getCompletedWarranty().getValue());
        assertTrue(vm.getErrorMessage().getValue().contains("Transaction failed"));
    }
}
