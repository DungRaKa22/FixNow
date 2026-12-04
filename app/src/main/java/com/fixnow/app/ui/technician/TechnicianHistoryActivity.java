package com.fixnow.app.ui.technician;

import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityTechnicianHistoryBinding;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.TechnicianHistoryViewModel;
import com.fixnow.app.utils.UiMotionHelper;

import java.util.Locale;

public class TechnicianHistoryActivity extends AppCompatActivity {

    private ActivityTechnicianHistoryBinding binding;
    private TechnicianHistoryViewModel viewModel;
    private TechnicianHistoryAdapter adapter;
    private ObjectAnimator shimmerAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTechnicianHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(TechnicianHistoryViewModel.class);

        setupViews();
        observeViewModel();
        if (savedInstanceState == null) {
            viewModel.loadHistory();
        }
    }

    private void setupViews() {
        binding.toolbarTechHistory.setNavigationOnClickListener(v -> {
            finish();
            UiMotionHelper.applyBackTransition(this);
        });

        adapter = new TechnicianHistoryAdapter();
        binding.rvTechHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTechHistory.setAdapter(adapter);

        binding.chipFilterAll.setOnClickListener(v -> viewModel.setFilter(TechnicianHistoryViewModel.FILTER_ALL));
        binding.chipFilterThisMonth.setOnClickListener(v -> viewModel.setFilter(TechnicianHistoryViewModel.FILTER_THIS_MONTH));
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, loading -> {
            boolean busy = Boolean.TRUE.equals(loading);
            binding.progressTechHistory.setVisibility(View.GONE);
            if (busy) {
                startHistoryShimmer();
                binding.layoutEmptyTechHistory.setVisibility(View.GONE);
                binding.rvTechHistory.setVisibility(View.GONE);
            } else {
                stopHistoryShimmer();
                TechnicianHistoryViewModel.EarningsSummary currentSummary = viewModel.getSummary().getValue();
                if (currentSummary != null) {
                    boolean empty = currentSummary.displayedRecords.isEmpty();
                    binding.layoutEmptyTechHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
                    binding.rvTechHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
                }
            }
        });

        viewModel.getSummary().observe(this, summary -> {
            if (summary == null) {
                return;
            }
            String activeFilter = viewModel.getSelectedFilter().getValue();
            boolean isMonthly = TechnicianHistoryViewModel.FILTER_THIS_MONTH.equals(activeFilter);

            if (isMonthly) {
                binding.tvRevenueLabel.setText(R.string.tech_history_monthly_revenue);
                binding.tvRevenuePrimary.setText(RepairRepository.formatVnd(summary.monthlyRevenue));
                binding.tvRevenueSecondary.setText("Tổng tích lũy: " + RepairRepository.formatVnd(summary.totalRevenue));
                binding.tvCompletedCount.setText(summary.monthlyCompletedJobs + " đơn");
            } else {
                binding.tvRevenueLabel.setText(R.string.tech_history_total_revenue);
                binding.tvRevenuePrimary.setText(RepairRepository.formatVnd(summary.totalRevenue));
                binding.tvRevenueSecondary.setText("Tháng này: " + RepairRepository.formatVnd(summary.monthlyRevenue));
                binding.tvCompletedCount.setText(summary.totalCompletedJobs + " đơn");
            }

            binding.tvAvgRating.setText(String.format(Locale.getDefault(), "%.1f", summary.averageRating));

            boolean empty = summary.displayedRecords.isEmpty();
            boolean busy = Boolean.TRUE.equals(viewModel.getIsLoading().getValue());
            if (!busy) {
                binding.layoutEmptyTechHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.rvTechHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
            }
            adapter.submitList(summary.displayedRecords);
        });

        viewModel.getErrorMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                FixNowToast.showError(this, msg);
                viewModel.clearErrorMessage();
            }
        });
    }

    private void startHistoryShimmer() {
        View shimmerRoot = binding.layoutShimmerTechHistory.getRoot();
        shimmerRoot.setVisibility(View.VISIBLE);
        if (shimmerAnimator == null) {
            shimmerAnimator = UiMotionHelper.startShimmerPulse(shimmerRoot);
        }
    }

    private void stopHistoryShimmer() {
        View shimmerRoot = binding.layoutShimmerTechHistory.getRoot();
        UiMotionHelper.stopShimmerPulse(shimmerAnimator, shimmerRoot);
        shimmerAnimator = null;
        shimmerRoot.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (binding != null) {
            stopHistoryShimmer();
        }
        super.onDestroy();
    }
}
