package com.fixnow.app.ui.technician;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityTechnicianHistoryBinding;
import com.fixnow.app.ui.viewmodel.TechnicianHistoryViewModel;

import java.util.Locale;

public class TechnicianHistoryActivity extends AppCompatActivity {

    private ActivityTechnicianHistoryBinding binding;
    private TechnicianHistoryViewModel viewModel;
    private TechnicianHistoryAdapter adapter;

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
        binding.toolbarTechHistory.setNavigationOnClickListener(v -> finish());

        adapter = new TechnicianHistoryAdapter();
        binding.rvTechHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTechHistory.setAdapter(adapter);

        binding.chipFilterAll.setOnClickListener(v -> viewModel.setFilter(TechnicianHistoryViewModel.FILTER_ALL));
        binding.chipFilterThisMonth.setOnClickListener(v -> viewModel.setFilter(TechnicianHistoryViewModel.FILTER_THIS_MONTH));
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, loading -> {
            boolean busy = Boolean.TRUE.equals(loading);
            binding.progressTechHistory.setVisibility(busy ? View.VISIBLE : View.GONE);
            if (busy) {
                binding.layoutEmptyTechHistory.setVisibility(View.GONE);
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
            if (!Boolean.TRUE.equals(viewModel.getIsLoading().getValue())) {
                binding.layoutEmptyTechHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
            }
            binding.rvTechHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
            adapter.submitList(summary.displayedRecords);
        });

        viewModel.getErrorMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                viewModel.clearErrorMessage();
            }
        });
    }
}
