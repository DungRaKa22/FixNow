package com.fixnow.app.ui.viewmodel;

import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.utils.Constants;

import org.junit.Rule;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ActiveJobProgressViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeRepairRepository extends RepairRepository {
        int markCalls = 0;
        int submitReviewCalls = 0;
        long capturedFinalPrice;
        int capturedMonths;
        String capturedTerms;
        String capturedPhotoUrl;
        Exception markError;
        Exception submitError;

        FakeRepairRepository() {
            super(null);
        }

        @Override
        public void markRepairInProgress(String maYeuCau, Callback<Void> callback) {
            markCalls++;
            if (markError != null) {
                callback.onError(markError);
            } else {
                callback.onSuccess(null);
            }
        }

        @Override
        public void submitRepairForReview(String maYeuCau,
                                          long finalPrice,
                                          int warrantyMonths,
                                          String warrantyTerms,
                                          String photoUrl,
                                          Callback<Void> callback) {
            submitReviewCalls++;
            capturedFinalPrice = finalPrice;
            capturedMonths = warrantyMonths;
            capturedTerms = warrantyTerms;
            capturedPhotoUrl = photoUrl;
            if (submitError != null) {
                callback.onError(submitError);
            } else {
                callback.onSuccess(null);
            }
        }
    }

    private static class TrackingInlineExecutorService extends AbstractExecutorService {
        boolean shutdown = false;

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            return Collections.emptyList();
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }

        @Override
        public void execute(Runnable command) {
            command.run();
        }
    }

    private ActiveJobProgressViewModel createViewModel(
            FakeRepairRepository repo,
            ActiveJobProgressViewModel.ImageFileCompressor compressor,
            ActiveJobProgressViewModel.ImageUploader uploader,
            TrackingInlineExecutorService executor,
            AtomicBoolean hasPhotoFlag
    ) {
        return new ActiveJobProgressViewModel(repo, compressor, uploader, executor) {
            @Override
            protected boolean hasAfterPhoto(@Nullable Uri afterPhotoUri) {
                return hasPhotoFlag.get();
            }
        };
    }

    @Test
    public void testInitJobStatusPreservesProgressedStatusAndStartRepairUpdatesState() {
        FakeRepairRepository repo = new FakeRepairRepository();
        ActiveJobProgressViewModel vm = createViewModel(
                repo,
                (ctx, uri) -> new File("after.jpg"),
                (f, cb) -> {},
                new TrackingInlineExecutorService(),
                new AtomicBoolean(false)
        );

        vm.initJobStatus(Constants.STATUS_DA_CHOT);
        assertEquals(Constants.STATUS_DA_CHOT, vm.getJobStatus().getValue());

        vm.startRepair("req_123");
        assertEquals(1, repo.markCalls);
        assertFalse(Boolean.TRUE.equals(vm.getIsStartingRepair().getValue()));
        assertEquals(Constants.STATUS_DANG_SUA, vm.getJobStatus().getValue());
        assertEquals("Đã cập nhật: Đang tiến hành sửa chữa", vm.getToastMessage().getValue());

        // Rotation call with old intent status must NOT overwrite STATUS_DANG_SUA
        vm.initJobStatus(Constants.STATUS_DA_CHOT);
        assertEquals(Constants.STATUS_DANG_SUA, vm.getJobStatus().getValue());

        // Start repair failure keeps loading false and emits error toast
        repo.markError = new Exception("Lỗi mạng");
        vm.startRepair("req_123");
        assertFalse(Boolean.TRUE.equals(vm.getIsStartingRepair().getValue()));
        assertTrue(vm.getToastMessage().getValue().contains("Lỗi cập nhật"));
    }

    @Test
    public void testCompleteRepairValidationAndNoPhotoSubmission() {
        FakeRepairRepository repo = new FakeRepairRepository();
        ActiveJobProgressViewModel vm = createViewModel(
                repo,
                (ctx, uri) -> new File("after.jpg"),
                (f, cb) -> {},
                new TrackingInlineExecutorService(),
                new AtomicBoolean(false)
        );

        vm.completeRepair(null, "req_1", "", 3, "BH 3T", null);
        assertNotNull(vm.getFinalPriceError().getValue());
        assertEquals(0, repo.submitReviewCalls);

        vm.completeRepair(null, "req_1", "abc", 3, "BH 3T", null);
        assertNotNull(vm.getFinalPriceError().getValue());
        assertEquals(0, repo.submitReviewCalls);

        vm.completeRepair(null, "req_1", "0", 3, "BH 3T", null);
        assertNotNull(vm.getFinalPriceError().getValue());
        assertEquals(0, repo.submitReviewCalls);

        vm.completeRepair(null, "req_1", "350.000", 6, "  Thay linh kiện chính hãng  ", null);
        assertNull(vm.getFinalPriceError().getValue());
        assertFalse(Boolean.TRUE.equals(vm.getIsCompleting().getValue()));
        assertTrue(Boolean.TRUE.equals(vm.getCompletionSuccess().getValue()));
        assertEquals(Constants.STATUS_CHO_NGHIEM_THU, vm.getJobStatus().getValue());
        assertEquals(350_000L, repo.capturedFinalPrice);
        assertEquals(6, repo.capturedMonths);
        assertEquals("Thay linh kiện chính hãng", repo.capturedTerms);
        assertEquals("", repo.capturedPhotoUrl);
    }

    @Test
    public void testCompleteRepairWithPhotoUploadSuccessFailureAndOnClearedShutdown() {
        FakeRepairRepository repo = new FakeRepairRepository();
        TrackingInlineExecutorService executor = new TrackingInlineExecutorService();
        AtomicBoolean hasPhoto = new AtomicBoolean(true);

        ActiveJobProgressViewModel vm = createViewModel(
                repo,
                (ctx, uri) -> new File("after.jpg"),
                (file, cb) -> cb.onSuccess("https://cdn.fixnow.vn/after.jpg", "pub_after"),
                executor,
                hasPhoto
        );

        vm.completeRepair(null, "req_2", "500,000", 12, "Bảo hành 1 năm", null);
        assertTrue(Boolean.TRUE.equals(vm.getCompletionSuccess().getValue()));
        assertEquals("https://cdn.fixnow.vn/after.jpg", repo.capturedPhotoUrl);

        // Upload failure / compressor failure still completes submission with empty photoUrl
        FakeRepairRepository fallbackRepo = new FakeRepairRepository();
        ActiveJobProgressViewModel fallbackVm = createViewModel(
                fallbackRepo,
                (ctx, uri) -> { throw new IOException("No disk"); },
                (file, cb) -> cb.onError("Upload failed"),
                new TrackingInlineExecutorService(),
                hasPhoto
        );
        fallbackVm.completeRepair(null, "req_3", "200000", 3, "", null);
        assertTrue(Boolean.TRUE.equals(fallbackVm.getCompletionSuccess().getValue()));
        assertEquals("", fallbackRepo.capturedPhotoUrl);

        // Firestore failure resets isCompleting and emits error toast
        FakeRepairRepository errRepo = new FakeRepairRepository();
        errRepo.submitError = new Exception("Firestore denied");
        ActiveJobProgressViewModel errVm = createViewModel(
                errRepo,
                (ctx, uri) -> new File("after.jpg"),
                (file, cb) -> cb.onError("Upload error"),
                new TrackingInlineExecutorService(),
                hasPhoto
        );
        errVm.completeRepair(null, "req_4", "200000", 3, "", null);
        assertFalse(Boolean.TRUE.equals(errVm.getIsCompleting().getValue()));
        assertNull(errVm.getCompletionSuccess().getValue());
        assertTrue(errVm.getToastMessage().getValue().contains("Gửi nghiệm thu thất bại"));

        vm.onCleared();
        assertTrue(executor.isShutdown());
    }
}
