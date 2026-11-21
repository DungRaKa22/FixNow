package com.fixnow.app.ui.viewmodel;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;

import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WarrantyHistoryViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String uid = "cust_10";

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public String getCurrentUserId() {
            return uid;
        }
    }

    private static class FakeReviewWarrantyRepository extends ReviewWarrantyRepository {
        int syncCalls = 0;
        String lastCustomerId;
        List<BaoHanhDanhGia> recordsToReturn = Collections.emptyList();
        Exception errorToReturn;

        FakeReviewWarrantyRepository() {
            super(null);
        }

        @Override
        public void syncWarrantyRecords(Context context, String customerId, Callback<List<BaoHanhDanhGia>> callback) {
            syncCalls++;
            lastCustomerId = customerId;
            if (errorToReturn != null) {
                callback.onError(errorToReturn);
            } else {
                callback.onSuccess(recordsToReturn);
            }
        }
    }

    @Test
    public void testLoadWarrantyHistoryWithNullUidShowsEmptyAndSkipsSync() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        authRepo.uid = null;
        FakeReviewWarrantyRepository warrantyRepo = new FakeReviewWarrantyRepository();

        WarrantyHistoryViewModel vm = new WarrantyHistoryViewModel(authRepo, warrantyRepo);
        vm.loadWarrantyHistory(null);

        assertEquals(0, warrantyRepo.syncCalls);
        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertNotNull(vm.getWarranties().getValue());
        assertTrue(vm.getWarranties().getValue().isEmpty());
    }

    @Test
    public void testLoadWarrantyHistorySuccessAndRotationDuplicateGuard() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeReviewWarrantyRepository warrantyRepo = new FakeReviewWarrantyRepository();

        BaoHanhDanhGia item = new BaoHanhDanhGia();
        item.setMaHoSo("BH-1");
        item.setMaKhachHang("cust_10");
        warrantyRepo.recordsToReturn = Collections.singletonList(item);

        WarrantyHistoryViewModel vm = new WarrantyHistoryViewModel(authRepo, warrantyRepo);
        vm.loadWarrantyHistory(null);

        assertEquals(1, warrantyRepo.syncCalls);
        assertEquals("cust_10", warrantyRepo.lastCustomerId);
        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertEquals(1, vm.getWarranties().getValue().size());
        assertEquals("BH-1", vm.getWarranties().getValue().get(0).getMaHoSo());
        assertNull(vm.getOfflineNotice().getValue());

        // Duplicate call on rotation must not trigger redundant sync
        vm.loadWarrantyHistory(null);
        assertEquals(1, warrantyRepo.syncCalls);
    }

    @Test
    public void testLoadWarrantyHistoryErrorEmitsOfflineNotice() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeReviewWarrantyRepository warrantyRepo = new FakeReviewWarrantyRepository();
        warrantyRepo.errorToReturn = new Exception("Offline");

        WarrantyHistoryViewModel vm = new WarrantyHistoryViewModel(authRepo, warrantyRepo);
        vm.loadWarrantyHistory(null);

        assertFalse(Boolean.TRUE.equals(vm.getIsLoading().getValue()));
        assertEquals("Đang hiển thị bản lưu ngoại tuyến", vm.getOfflineNotice().getValue());
        assertNotNull(vm.getWarranties().getValue());
        assertTrue(vm.getWarranties().getValue().isEmpty());
    }
}
