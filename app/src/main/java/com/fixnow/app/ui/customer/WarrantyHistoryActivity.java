package com.fixnow.app.ui.customer;

import android.animation.ObjectAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.databinding.ActivityWarrantyHistoryBinding;
import com.fixnow.app.ui.adapter.WarrantyHistoryAdapter;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.WarrantyHistoryViewModel;
import com.fixnow.app.utils.UiMotionHelper;

import java.util.Collections;
import java.util.List;

public class WarrantyHistoryActivity extends AppCompatActivity {

    private ActivityWarrantyHistoryBinding binding;
    private WarrantyHistoryViewModel viewModel;
    private WarrantyHistoryAdapter adapter;
    private ObjectAnimator shimmerAnimator;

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

    @Override
    protected void onStop() {
        super.onStop();
        stopShimmerLoading();
    }

    private void initViews() {
        binding.toolbarWarranty.setNavigationOnClickListener(v -> {
            finish();
            UiMotionHelper.applyBackTransition(this);
        });

        adapter = new WarrantyHistoryAdapter(new WarrantyHistoryAdapter.OnWarrantyActionListener() {
            @Override
            public void onCallTechnician(BaoHanhDanhGia item) {
                dialTechnician(item != null ? item.getSoDienThoaiTho() : null);
            }

            @Override
            public void onRequestWarrantyAgain(BaoHanhDanhGia item, boolean isWarrantyValid) {
                if (item == null) {
                    return;
                }
                Intent intent = new Intent(WarrantyHistoryActivity.this, CreateRequestActivity.class);
                if (item.getChuyenMon() != null && !item.getChuyenMon().trim().isEmpty()) {
                    intent.putExtra(CreateRequestActivity.EXTRA_CATEGORY, item.getChuyenMon().trim());
                }
                intent.putExtra(
                        CreateRequestActivity.EXTRA_PREFILL_DESCRIPTION,
                        WarrantyHistoryAdapter.buildWarrantyReRequestDescription(item, isWarrantyValid)
                );
                startActivity(intent);
                UiMotionHelper.applyForwardTransition(WarrantyHistoryActivity.this);
            }
        });
        binding.rvWarrantyHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvWarrantyHistory.setAdapter(adapter);
    }

    private void dialTechnician(String rawPhone) {
        String phone = rawPhone != null ? rawPhone.trim() : "";
        if (phone.isEmpty()) {
            FixNowToast.showWarning(this, R.string.warranty_no_tech_phone);
            return;
        }
        try {
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone));
            startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            FixNowToast.showError(this, getString(R.string.warranty_dialer_unsupported, phone));
        }
    }

    private void startShimmerLoading() {
        View shimmerRoot = binding.layoutShimmerWarranty.getRoot();
        shimmerRoot.setVisibility(View.VISIBLE);
        UiMotionHelper.stopShimmerPulse(shimmerAnimator, shimmerRoot);
        shimmerAnimator = UiMotionHelper.startShimmerPulse(shimmerRoot);
    }

    private void stopShimmerLoading() {
        if (binding != null) {
            View shimmerRoot = binding.layoutShimmerWarranty.getRoot();
            UiMotionHelper.stopShimmerPulse(shimmerAnimator, shimmerRoot);
            shimmerRoot.setVisibility(View.GONE);
        }
        shimmerAnimator = null;
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, loading -> {
            boolean isLoading = Boolean.TRUE.equals(loading);
            binding.progressWarranty.setVisibility(View.GONE);
            if (isLoading) {
                binding.layoutEmptyWarranties.setVisibility(View.GONE);
                binding.rvWarrantyHistory.setVisibility(View.GONE);
                startShimmerLoading();
            } else {
                stopShimmerLoading();
                List<BaoHanhDanhGia> current = viewModel.getWarranties().getValue();
                if (current != null && current.isEmpty()) {
                    binding.layoutEmptyWarranties.setVisibility(View.VISIBLE);
                    binding.rvWarrantyHistory.setVisibility(View.GONE);
                } else if (current != null) {
                    binding.layoutEmptyWarranties.setVisibility(View.GONE);
                    binding.rvWarrantyHistory.setVisibility(View.VISIBLE);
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
                FixNowToast.showInfo(WarrantyHistoryActivity.this, notice);
                viewModel.clearOfflineNotice();
            }
        });
    }
}
