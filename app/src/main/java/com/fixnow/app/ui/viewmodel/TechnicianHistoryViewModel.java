package com.fixnow.app.ui.viewmodel;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * ViewModel tải lịch sử đơn đã hoàn thành và tính toán thống kê thu nhập cho Thợ.
 */
public class TechnicianHistoryViewModel extends ViewModel {

    public static final String FILTER_ALL = "ALL";
    public static final String FILTER_THIS_MONTH = "THIS_MONTH";

    public interface Clock {
        long nowMillis();
    }

    public static final class EarningsSummary {
        public final long totalRevenue;
        public final long monthlyRevenue;
        public final int totalCompletedJobs;
        public final int monthlyCompletedJobs;
        public final double averageRating;
        public final List<BaoHanhDanhGia> displayedRecords;

        public EarningsSummary(long totalRevenue,
                               long monthlyRevenue,
                               int totalCompletedJobs,
                               int monthlyCompletedJobs,
                               double averageRating,
                               List<BaoHanhDanhGia> displayedRecords) {
            this.totalRevenue = totalRevenue;
            this.monthlyRevenue = monthlyRevenue;
            this.totalCompletedJobs = totalCompletedJobs;
            this.monthlyCompletedJobs = monthlyCompletedJobs;
            this.averageRating = averageRating;
            this.displayedRecords = displayedRecords != null
                    ? Collections.unmodifiableList(new ArrayList<>(displayedRecords))
                    : Collections.emptyList();
        }
    }

    private final AuthRepository authRepository;
    private final ReviewWarrantyRepository reviewWarrantyRepository;
    private final Clock clock;

    private List<BaoHanhDanhGia> cachedRecords = Collections.emptyList();

    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> selectedFilter = new MutableLiveData<>(FILTER_ALL);
    private final MutableLiveData<EarningsSummary> summary = new MutableLiveData<>(
            new EarningsSummary(0L, 0L, 0, 0, 0.0, Collections.emptyList())
    );
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public TechnicianHistoryViewModel() {
        this(AuthRepository.getInstance(), ReviewWarrantyRepository.getInstance(), System::currentTimeMillis);
    }

    public TechnicianHistoryViewModel(@NonNull AuthRepository authRepository,
                                      @NonNull ReviewWarrantyRepository reviewWarrantyRepository,
                                      @NonNull Clock clock) {
        this.authRepository = authRepository;
        this.reviewWarrantyRepository = reviewWarrantyRepository;
        this.clock = clock;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<String> getSelectedFilter() {
        return selectedFilter;
    }

    public LiveData<EarningsSummary> getSummary() {
        return summary;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public void loadHistory() {
        String techId = authRepository.getCurrentUserId();
        if (techId == null || techId.trim().isEmpty()) {
            cachedRecords = Collections.emptyList();
            updateLiveData(isLoading, false);
            updateLiveData(summary, computeSummary(cachedRecords, getActiveFilter(), clock.nowMillis()));
            updateLiveData(errorMessage, "Vui lòng đăng nhập bằng tài khoản thợ để xem lịch sử thu nhập");
            return;
        }
        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }
        updateLiveData(isLoading, true);
        reviewWarrantyRepository.fetchTechnicianCompletedJobs(techId, new ReviewWarrantyRepository.Callback<List<BaoHanhDanhGia>>() {
            @Override
            public void onSuccess(List<BaoHanhDanhGia> result) {
                updateLiveData(isLoading, false);
                cachedRecords = result != null ? new ArrayList<>(result) : Collections.emptyList();
                updateLiveData(summary, computeSummary(cachedRecords, getActiveFilter(), clock.nowMillis()));
            }

            @Override
            public void onError(Exception exception) {
                updateLiveData(isLoading, false);
                String msg = (exception != null && exception.getMessage() != null && !exception.getMessage().trim().isEmpty())
                        ? exception.getMessage()
                        : "Không thể tải lịch sử đơn hàng";
                updateLiveData(errorMessage, msg);
            }
        });
    }

    public void setFilter(@Nullable String filter) {
        String normalized = FILTER_THIS_MONTH.equals(filter) ? FILTER_THIS_MONTH : FILTER_ALL;
        updateLiveData(selectedFilter, normalized);
        updateLiveData(summary, computeSummary(cachedRecords, normalized, clock.nowMillis()));
    }

    public void clearErrorMessage() {
        updateLiveData(errorMessage, null);
    }

    private String getActiveFilter() {
        String current = selectedFilter.getValue();
        return FILTER_THIS_MONTH.equals(current) ? FILTER_THIS_MONTH : FILTER_ALL;
    }

    public static EarningsSummary computeSummary(@Nullable List<BaoHanhDanhGia> allRecords,
                                                 @Nullable String filter,
                                                 long nowMillis) {
        if (allRecords == null || allRecords.isEmpty()) {
            return new EarningsSummary(0L, 0L, 0, 0, 0.0, Collections.emptyList());
        }

        Calendar nowCal = Calendar.getInstance();
        nowCal.setTimeInMillis(nowMillis);
        int currentYear = nowCal.get(Calendar.YEAR);
        int currentMonth = nowCal.get(Calendar.MONTH);

        Calendar itemCal = Calendar.getInstance();
        long totalRevenue = 0L;
        long monthlyRevenue = 0L;
        int totalJobs = 0;
        int monthlyJobs = 0;
        double ratingSum = 0.0;
        int ratingCount = 0;
        List<BaoHanhDanhGia> monthlyRecords = new ArrayList<>();
        List<BaoHanhDanhGia> validAllRecords = new ArrayList<>();

        for (BaoHanhDanhGia item : allRecords) {
            if (item == null) {
                continue;
            }
            validAllRecords.add(item);
            long cost = Math.max(0L, item.getGiaCuoiCung());
            totalRevenue += cost;
            totalJobs++;
            if (item.getSoSaoDanhGia() > 0f) {
                ratingSum += item.getSoSaoDanhGia();
                ratingCount++;
            }

            if (item.getNgayHoanThanh() > 0L) {
                itemCal.setTimeInMillis(item.getNgayHoanThanh());
                if (itemCal.get(Calendar.YEAR) == currentYear
                        && itemCal.get(Calendar.MONTH) == currentMonth) {
                    monthlyRevenue += cost;
                    monthlyJobs++;
                    monthlyRecords.add(item);
                }
            }
        }

        double avgRating = ratingCount > 0
                ? Math.round((ratingSum / ratingCount) * 10.0) / 10.0
                : 0.0;

        List<BaoHanhDanhGia> displayed = FILTER_THIS_MONTH.equals(filter)
                ? monthlyRecords
                : validAllRecords;

        return new EarningsSummary(totalRevenue, monthlyRevenue, totalJobs, monthlyJobs, avgRating, displayed);
    }

    private static <T> void updateLiveData(MutableLiveData<T> liveData, T value) {
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            liveData.setValue(value);
        } else {
            liveData.postValue(value);
        }
    }
}
