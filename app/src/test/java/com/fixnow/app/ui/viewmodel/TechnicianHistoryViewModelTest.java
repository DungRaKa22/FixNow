package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;
import com.fixnow.app.utils.Constants;

import org.junit.Rule;
import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TechnicianHistoryViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String currentUid = "tech_uid_1";

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public String getCurrentUserId() {
            return currentUid;
        }
    }

    private static class FakeReviewWarrantyRepository extends ReviewWarrantyRepository {
        int fetchCalls = 0;
        String lastTechId;
        List<BaoHanhDanhGia> recordsResult = Collections.emptyList();
        Exception fetchError;

        FakeReviewWarrantyRepository() {
            super(null);
        }

        @Override
        public void fetchTechnicianCompletedJobs(String techId, Callback<List<BaoHanhDanhGia>> callback) {
            fetchCalls++;
            lastTechId = techId;
            if (fetchError != null) {
                callback.onError(fetchError);
            } else {
                callback.onSuccess(recordsResult);
            }
        }
    }

    private static long makeDateMillis(int year, int monthZeroBased, int day) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, monthZeroBased);
        cal.set(Calendar.DAY_OF_MONTH, day);
        cal.set(Calendar.HOUR_OF_DAY, 10);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private static BaoHanhDanhGia makeRecord(String id, long cost, float rating, long completedAt) {
        return new BaoHanhDanhGia(
                id, "REQ-" + id, "cust_1", "tech_uid_1", "Thợ Hùng",
                Constants.CAT_DIEN, "Sửa aptomat", cost,
                Collections.emptyList(), 3, "Bảo hành 3 tháng",
                completedAt + 1000L, rating, "Nhanh gọn", completedAt
        );
    }

    @Test
    public void computeSummary_emptyList_returnsZerosAndNoNaN() {
        long now = makeDateMillis(2026, Calendar.NOVEMBER, 22);
        TechnicianHistoryViewModel.EarningsSummary summary =
                TechnicianHistoryViewModel.computeSummary(Collections.emptyList(), TechnicianHistoryViewModel.FILTER_ALL, now);

        assertEquals(0L, summary.totalRevenue);
        assertEquals(0L, summary.monthlyRevenue);
        assertEquals(0, summary.totalCompletedJobs);
        assertEquals(0, summary.monthlyCompletedJobs);
        assertEquals(0.0, summary.averageRating, 0.001);
        assertFalse(Double.isNaN(summary.averageRating));
        assertTrue(summary.displayedRecords.isEmpty());
    }

    @Test
    public void computeSummary_allAndThisMonthFilters_excludesPreviousYearSameMonth() {
        long now = makeDateMillis(2026, Calendar.NOVEMBER, 22);
        BaoHanhDanhGia nov2026 = makeRecord("BH-1", 300000L, 5.0f, makeDateMillis(2026, Calendar.NOVEMBER, 10));
        BaoHanhDanhGia oct2026 = makeRecord("BH-2", 200000L, 4.0f, makeDateMillis(2026, Calendar.OCTOBER, 15));
        BaoHanhDanhGia nov2025 = makeRecord("BH-3", 400000L, 4.5f, makeDateMillis(2025, Calendar.NOVEMBER, 12));
        List<BaoHanhDanhGia> records = Arrays.asList(nov2026, oct2026, nov2025);

        TechnicianHistoryViewModel.EarningsSummary allSummary =
                TechnicianHistoryViewModel.computeSummary(records, TechnicianHistoryViewModel.FILTER_ALL, now);
        assertEquals(900000L, allSummary.totalRevenue);
        assertEquals(300000L, allSummary.monthlyRevenue);
        assertEquals(3, allSummary.totalCompletedJobs);
        assertEquals(1, allSummary.monthlyCompletedJobs);
        assertEquals(4.5, allSummary.averageRating, 0.01);
        assertEquals(3, allSummary.displayedRecords.size());

        TechnicianHistoryViewModel.EarningsSummary monthSummary =
                TechnicianHistoryViewModel.computeSummary(records, TechnicianHistoryViewModel.FILTER_THIS_MONTH, now);
        assertEquals(1, monthSummary.displayedRecords.size());
        assertEquals("BH-1", monthSummary.displayedRecords.get(0).getMaHoSo());
    }

    @Test
    public void loadHistory_andSwitchFilter_recomputesSummaryWithoutExtraRepoCall() {
        FakeAuthRepository auth = new FakeAuthRepository();
        FakeReviewWarrantyRepository repo = new FakeReviewWarrantyRepository();
        long now = makeDateMillis(2026, Calendar.NOVEMBER, 22);
        repo.recordsResult = Arrays.asList(
                makeRecord("BH-1", 250000L, 5.0f, makeDateMillis(2026, Calendar.NOVEMBER, 18)),
                makeRecord("BH-2", 150000L, 4.0f, makeDateMillis(2026, Calendar.SEPTEMBER, 5))
        );

        TechnicianHistoryViewModel vm = new TechnicianHistoryViewModel(auth, repo, () -> now);
        vm.loadHistory();

        assertEquals(1, repo.fetchCalls);
        assertEquals("tech_uid_1", repo.lastTechId);
        assertEquals(2, vm.getSummary().getValue().displayedRecords.size());

        vm.setFilter(TechnicianHistoryViewModel.FILTER_THIS_MONTH);
        assertEquals(1, repo.fetchCalls);
        assertEquals(1, vm.getSummary().getValue().displayedRecords.size());
        assertEquals(250000L, vm.getSummary().getValue().monthlyRevenue);
    }

    @Test
    public void loadHistory_whenNotSignedInOrError_emitsErrorMessageAndEmptySummary() {
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.currentUid = null;
        FakeReviewWarrantyRepository repo = new FakeReviewWarrantyRepository();

        TechnicianHistoryViewModel vmSignedOut = new TechnicianHistoryViewModel(auth, repo, System::currentTimeMillis);
        vmSignedOut.loadHistory();
        assertEquals(0, repo.fetchCalls);
        assertNotNull(vmSignedOut.getErrorMessage().getValue());
        assertTrue(vmSignedOut.getSummary().getValue().displayedRecords.isEmpty());

        auth.currentUid = "tech_uid_1";
        repo.fetchError = new Exception("Mất kết nối mạng");
        TechnicianHistoryViewModel vmError = new TechnicianHistoryViewModel(auth, repo, System::currentTimeMillis);
        vmError.loadHistory();
        assertEquals("Mất kết nối mạng", vmError.getErrorMessage().getValue());
        assertFalse(Boolean.TRUE.equals(vmError.getIsLoading().getValue()));
        vmError.clearErrorMessage();
        assertNull(vmError.getErrorMessage().getValue());
    }
}
