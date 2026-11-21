package com.fixnow.app.ui.viewmodel;

import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.remote.ai.AiDiagnosticService;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.repository.AuthRepository;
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

public class CreateRequestViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String uid = "user_100";
        NguoiDung profile;
        int profileCalls = 0;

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
            if (profile != null) {
                callback.onSuccess(profile);
            } else {
                callback.onError(new Exception("No profile"));
            }
        }
    }

    private static class FakeRepairRepository extends RepairRepository {
        int createCalls = 0;
        YeuCauSuaChua capturedRequest;
        String requestIdToReturn = "req_new_1";
        Exception errorToReturn;

        FakeRepairRepository() {
            super(null);
        }

        @Override
        public void createRepairRequest(YeuCauSuaChua request, Callback<String> callback) {
            createCalls++;
            capturedRequest = request;
            if (errorToReturn != null) {
                callback.onError(errorToReturn);
            } else {
                callback.onSuccess(requestIdToReturn);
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

    private CreateRequestViewModel createViewModel(
            FakeAuthRepository authRepo,
            FakeRepairRepository repairRepo,
            AiDiagnosticService aiService,
            CreateRequestViewModel.ImageEncoder encoder,
            CreateRequestViewModel.ImageFileCompressor compressor,
            CreateRequestViewModel.ImageUploader uploader,
            TrackingInlineExecutorService executor,
            AtomicBoolean hasImageFlag
    ) {
        return new CreateRequestViewModel(
                authRepo,
                repairRepo,
                aiService,
                encoder,
                compressor,
                uploader,
                executor
        ) {
            @Override
            protected boolean hasSelectedImage(@Nullable Uri imageUri) {
                return hasImageFlag.get();
            }
        };
    }

    @Test
    public void testPreloadUserProfileGuardsDuplicates() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        NguoiDung user = new NguoiDung();
        user.setUid("user_100");
        user.setHoTen("Trần Thị B");
        user.setSoDienThoai("0912345678");
        authRepo.profile = user;

        CreateRequestViewModel vm = createViewModel(
                authRepo,
                new FakeRepairRepository(),
                (b64, d, cb) -> {},
                (ctx, uri) -> "b64",
                (ctx, uri) -> new File("tmp.jpg"),
                (file, cb) -> {},
                new TrackingInlineExecutorService(),
                new AtomicBoolean(false)
        );

        vm.preloadUserProfile();
        assertEquals(1, authRepo.profileCalls);
        assertEquals(user, vm.getUserProfile().getValue());

        // Rotation / duplicate call skipped
        vm.preloadUserProfile();
        assertEquals(1, authRepo.profileCalls);
    }

    @Test
    public void testProcessSelectedImageAndAiDiagnosisSuccessAndFailure() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        AtomicBoolean hasImage = new AtomicBoolean(true);

        KetQuaChanDoanAi expectedAi = new KetQuaChanDoanAi();
        expectedAi.setCategoryCode(Constants.CAT_DIEN);
        expectedAi.setDetectedIssue("Chập aptomat");
        expectedAi.setEstimatedMinPrice(150_000L);
        expectedAi.setEstimatedMaxPrice(300_000L);

        AtomicBoolean shouldAiFail = new AtomicBoolean(false);
        AiDiagnosticService fakeAi = (base64Image, description, callback) -> {
            assertEquals("encoded_base64_img", base64Image);
            if (shouldAiFail.get()) {
                callback.onError(new Exception("API key thiếu"));
            } else {
                callback.onSuccess(expectedAi);
            }
        };

        CreateRequestViewModel vm = createViewModel(
                authRepo,
                repairRepo,
                fakeAi,
                (ctx, uri) -> "encoded_base64_img",
                (ctx, uri) -> new File("tmp.jpg"),
                (file, cb) -> {},
                new TrackingInlineExecutorService(),
                hasImage
        );

        vm.processSelectedImage(null, null);
        assertEquals("encoded_base64_img", vm.getBase64Image().getValue());

        // Empty input without image or description triggers validation toast
        hasImage.set(false);
        CreateRequestViewModel emptyVm = createViewModel(
                authRepo, repairRepo, fakeAi,
                (ctx, uri) -> "x", (ctx, uri) -> new File("t.jpg"), (f, c) -> {},
                new TrackingInlineExecutorService(), hasImage
        );
        emptyVm.diagnoseIssue(null, null, "   ");
        assertFalse(Boolean.TRUE.equals(emptyVm.getIsAiScanning().getValue()));
        assertNotNull(emptyVm.getToastMessage().getValue());

        // Successful AI diagnosis
        vm.diagnoseIssue(null, null, "Bị chập điện");
        assertFalse(Boolean.TRUE.equals(vm.getIsAiScanning().getValue()));
        assertEquals(expectedAi, vm.getAiResult().getValue());

        // AI error still resets scanning state and emits toast
        shouldAiFail.set(true);
        vm.diagnoseIssue(null, null, "Bị chập điện");
        assertFalse(Boolean.TRUE.equals(vm.getIsAiScanning().getValue()));
        assertTrue(vm.getToastMessage().getValue().contains("API key thiếu"));
    }

    @Test
    public void testSubmitValidationAndImageUploadFallbackStillSubmitsRequest() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        NguoiDung user = new NguoiDung();
        user.setUid("user_100");
        user.setHoTen("Lê Văn C");
        user.setSoDienThoai("0909000111");
        authRepo.profile = user;

        FakeRepairRepository repairRepo = new FakeRepairRepository();
        AtomicBoolean hasImage = new AtomicBoolean(true);

        CreateRequestViewModel vm = createViewModel(
                authRepo,
                repairRepo,
                (b64, d, cb) -> {},
                (ctx, uri) -> "b64",
                (ctx, uri) -> new File("after.jpg"),
                (file, cb) -> cb.onError("Upload timeout"),
                new TrackingInlineExecutorService(),
                hasImage
        );

        // Validation: empty description
        vm.submitRequest(null, null, "", "123 Cầu Giấy", 21.03, 105.79, Constants.CAT_NUOC);
        assertNotNull(vm.getDescriptionError().getValue());
        assertEquals(0, repairRepo.createCalls);

        // Validation: empty address
        vm.submitRequest(null, null, "Hỏng vòi nước", "", 21.03, 105.79, Constants.CAT_NUOC);
        assertNull(vm.getDescriptionError().getValue());
        assertNotNull(vm.getAddressError().getValue());
        assertEquals(0, repairRepo.createCalls);

        // Image upload fails -> toast notice, fallback submits request without image URL
        vm.submitRequest(null, null, "Hỏng vòi nước", "123 Cầu Giấy", 21.03, 105.79, Constants.CAT_NUOC);
        assertFalse(Boolean.TRUE.equals(vm.getIsSubmitting().getValue()));
        assertEquals(1, repairRepo.createCalls);
        assertEquals("req_new_1", vm.getCreatedRequestId().getValue());
        assertEquals(Constants.CAT_NUOC, repairRepo.capturedRequest.getChuyenMon());
        assertEquals("Lê Văn C", repairRepo.capturedRequest.getTenKhachHang());
        assertTrue(repairRepo.capturedRequest.getDanhSachAnh().isEmpty());
    }

    @Test
    public void testSubmitWithSuccessfulUploadAndCompressorFailureAndOnClearedShutdown() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        TrackingInlineExecutorService executor = new TrackingInlineExecutorService();
        AtomicBoolean hasImage = new AtomicBoolean(true);

        CreateRequestViewModel vm = createViewModel(
                authRepo,
                repairRepo,
                (b64, d, cb) -> {},
                (ctx, uri) -> "b64",
                (ctx, uri) -> new File("upload.jpg"),
                (file, cb) -> cb.onSuccess("https://cdn.fixnow.vn/img.jpg", "pub_1"),
                executor,
                hasImage
        );

        vm.submitRequest(null, null, "Sửa ổ cắm", "45 Xuân Thủy", 21.036, 105.79, Constants.CAT_DIEN);
        assertEquals("req_new_1", vm.getCreatedRequestId().getValue());
        assertEquals(Collections.singletonList("https://cdn.fixnow.vn/img.jpg"),
                repairRepo.capturedRequest.getDanhSachAnh());

        // Compressor throwing IOException should not crash or leave isSubmitting=true
        FakeRepairRepository failRepo = new FakeRepairRepository();
        failRepo.errorToReturn = new Exception("Firestore offline");
        TrackingInlineExecutorService failExecutor = new TrackingInlineExecutorService();
        CreateRequestViewModel failVm = createViewModel(
                authRepo,
                failRepo,
                (b64, d, cb) -> {},
                (ctx, uri) -> { throw new IOException("Read error"); },
                (ctx, uri) -> { throw new IOException("Disk full"); },
                (file, cb) -> {},
                failExecutor,
                hasImage
        );
        failVm.submitRequest(null, null, "Lỗi", "Địa chỉ", 21.0, 105.7, null);
        assertFalse(Boolean.TRUE.equals(failVm.getIsSubmitting().getValue()));
        assertNull(failVm.getCreatedRequestId().getValue());
        assertEquals("Firestore offline", failVm.getToastMessage().getValue());

        // onCleared shuts down ExecutorService
        vm.onCleared();
        assertTrue(executor.isShutdown());
    }
}
