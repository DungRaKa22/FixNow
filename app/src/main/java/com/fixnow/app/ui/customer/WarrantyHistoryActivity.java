package com.fixnow.app.ui.customer;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.databinding.ActivityWarrantyHistoryBinding;
import com.fixnow.app.ui.adapter.WarrantyHistoryAdapter;
import com.fixnow.app.ui.viewmodel.WarrantyHistoryViewModel;

import java.util.Collections;
import java.util.List;

public class WarrantyHistoryActivity extends AppCompatActivity {

    private ActivityWarrantyHistoryBinding binding;
    private WarrantyHistoryViewModel viewModel;
    private WarrantyHistoryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWarrantyHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(WarrantyHistoryViewModel.class);

        initViews();
        observeViewModel();
        viewModel.loadWarrantyHistory(this);
    }

    private void initViews() {
        binding.toolbarWarranty.setNavigationOnClickListener(v -> finish());

        adapter = new WarrantyHistoryAdapter();
        binding.rvWarrantyHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvWarrantyHistory.setAdapter(adapter);
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, loading -> {
            boolean isLoading = Boolean.TRUE.equals(loading);
            binding.progressWarranty.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            if (isLoading) {
                binding.layoutEmptyWarranties.setVisibility(View.GONE);
            } else {
                List<BaoHanhDanhGia> current = viewModel.getWarranties().getValue();
                if (current != null && current.isEmpty()) {
                    binding.layoutEmptyWarranties.setVisibility(View.VISIBLE);
                    binding.rvWarrantyHistory.setVisibility(View.GONE);
                }
            }
        });

        viewModel.getWarranties().observe(this, result -> {
            if (result == null) {
                return;
            }
            if (result.isEmpty()) {
                if (!Boolean.TRUE.equals(viewModel.getIsLoading().getValue())) {
                    binding.layoutEmptyWarranties.setVisibility(View.VISIBLE);
                }
                binding.rvWarrantyHistory.setVisibility(View.GONE);
                adapter.submitList(Collections.emptyList());
            } else {
                binding.layoutEmptyWarranties.setVisibility(View.GONE);
                binding.rvWarrantyHistory.setVisibility(View.VISIBLE);
                adapter.submitList(result);
            }
        });

        viewModel.getOfflineNotice().observe(this, notice -> {
            if (notice != null && !notice.isEmpty()) {
                Toast.makeText(WarrantyHistoryActivity.this, notice, Toast.LENGTH_SHORT).show();
                viewModel.clearOfflineNotice();
            }
        });
    }
}
