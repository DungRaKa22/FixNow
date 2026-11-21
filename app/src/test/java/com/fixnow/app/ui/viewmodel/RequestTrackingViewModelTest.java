package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.ListenerRegistration;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RequestTrackingViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeRepairRepository extends RepairRepository {
        RequestListener requestListener;
        QuotationsListener quotationsListener;
        final List<AtomicBoolean> requestRemovedFlags = new ArrayList<>();
        final List<AtomicBoolean> quotesRemovedFlags = new ArrayList<>();
        Exception acceptError;
        Exception cancelError;

        FakeRepairRepository() {
            super(null);
        }

        @Override
        public ListenerRegistration listenToRequest(String maYeuCau, RequestListener listener) {
            requestListener = listener;
            AtomicBoolean removed = new AtomicBoolean(false);
            requestRemovedFlags.add(removed);
            return () -> removed.set(true);
        }

        @Override
        public ListenerRegistration listenToQuotations(String maYeuCau, QuotationsListener listener) {
            quotationsListener = listener;
            AtomicBoolean removed = new AtomicBoolean(false);
            quotesRemovedFlags.add(removed);
            return () -> removed.set(true);
        }

        @Override
        public void acceptQuotation(String maYeuCau, BaoGia quote, Callback<Void> callback) {
            if (acceptError != null) {
                callback.onError(acceptError);
            } else {
                callback.onSuccess(null);
            }
        }

        @Override
        public void cancelRequest(String maYeuCau, Callback<Void> callback) {
            if (cancelError != null) {
                callback.onError(cancelError);
            } else {
                callback.onSuccess(null);
            }
        }
    }

    @Test
    public void testStartListeningUpdatesLiveDataAndStopAndOnClearedRemoveBothListeners() {
        FakeRepairRepository repo = new FakeRepairRepository();
        RequestTrackingViewModel vm = new RequestTrackingViewModel(repo);

        vm.startListening("req_001");

        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMaYeuCau("req_001");
        req.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        repo.requestListener.onUpdate(req);
        assertEquals("req_001", vm.getRequest().getValue().getMaYeuCau());

        BaoGia quote = new BaoGia();
        quote.setMaBaoGia("q_1");
        quote.setGiaDeXuat(200_000L);
        repo.quotationsListener.onUpdate(Collections.singletonList(quote));
        assertEquals(1, vm.getQuotations().getValue().size());

        // stopListening removes both listeners
        vm.stopListening();
        assertTrue(repo.requestRemovedFlags.get(0).get());
        assertTrue(repo.quotesRemovedFlags.get(0).get());

        // Re-listening attaches new pair and onCleared removes both
        vm.startListening("req_001");
        vm.onCleared();
        assertTrue(repo.requestRemovedFlags.get(1).get());
        assertTrue(repo.quotesRemovedFlags.get(1).get());
    }

    @Test
    public void testAcceptQuotationSuccessAndError() {
        FakeRepairRepository repo = new FakeRepairRepository();
        RequestTrackingViewModel vm = new RequestTrackingViewModel(repo);

        BaoGia quote = new BaoGia();
        quote.setMaBaoGia("q_1");
        quote.setMaTho("tho_1");
        quote.setGiaDeXuat(220_000L);

        vm.acceptQuotation("req_001", quote);
        assertFalse(Boolean.TRUE.equals(vm.getIsProcessing().getValue()));
        assertTrue(Boolean.TRUE.equals(vm.getAcceptSuccess().getValue()));
        assertEquals("Đã chốt thợ thành công!", vm.getToastMessage().getValue());

        repo.acceptError = new IllegalStateException("Yêu cầu không còn ở trạng thái chờ báo giá");
        RequestTrackingViewModel errVm = new RequestTrackingViewModel(repo);
        errVm.acceptQuotation("req_001", quote);
        assertFalse(Boolean.TRUE.equals(errVm.getIsProcessing().getValue()));
        assertNull(errVm.getAcceptSuccess().getValue());
        assertTrue(errVm.getToastMessage().getValue().contains("Không thể chốt thợ"));
    }

    @Test
    public void testCancelRequestSuccessAndError() {
        FakeRepairRepository repo = new FakeRepairRepository();
        RequestTrackingViewModel vm = new RequestTrackingViewModel(repo);

        vm.cancelRequest("req_001");
        assertFalse(Boolean.TRUE.equals(vm.getIsProcessing().getValue()));
        assertTrue(Boolean.TRUE.equals(vm.getCancelSuccess().getValue()));
        assertEquals("Đã hủy yêu cầu sửa chữa", vm.getToastMessage().getValue());

        repo.cancelError = new Exception("Mất mạng");
        RequestTrackingViewModel errVm = new RequestTrackingViewModel(repo);
        errVm.cancelRequest("req_001");
        assertFalse(Boolean.TRUE.equals(errVm.getIsProcessing().getValue()));
        assertNull(errVm.getCancelSuccess().getValue());
        assertTrue(errVm.getToastMessage().getValue().contains("Không thể hủy"));
    }
}
