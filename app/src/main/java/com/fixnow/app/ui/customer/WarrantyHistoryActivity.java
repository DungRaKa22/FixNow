package com.fixnow.app.ui.customer;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;
import com.fixnow.app.databinding.ActivityWarrantyHistoryBinding;
import com.fixnow.app.ui.adapter.WarrantyHistoryAdapter;

import java.util.List;

public class WarrantyHistoryActivity extends AppCompatActivity {

    private ActivityWarrantyHistoryBinding binding;
    private WarrantyHistoryAdapter adapter;
    private ReviewWarrantyRepository warrantyRepo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWarrantyHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        warrantyRepo = ReviewWarrantyRepository.getInstance();

        initViews();
        loadWarrantyHistory();
    }

    private void initViews() {
        binding.toolbarWarranty.setNavigationOnClickListener(v -> finish());

        adapter = new WarrantyHistoryAdapter();
        binding.rvWarrantyHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvWarrantyHistory.setAdapter(adapter);
    }

    private void loadWarrantyHistory() {
        String uid = AuthRepository.getInstance().getCurrentUserId();
        if (uid == null) {
            binding.progressWarranty.setVisibility(View.GONE);
            binding.layoutEmptyWarranties.setVisibility(View.VISIBLE);
            binding.rvWarrantyHistory.setVisibility(View.GONE);
            return;
        }

        binding.progressWarranty.setVisibility(View.VISIBLE);

        // Đồng bộ bảo hành từ Firestore (hoặc tự động fallback sang Room DB khi offline)
        warrantyRepo.syncWarrantyRecords(this, uid, new ReviewWarrantyRepository.Callback<List<BaoHanhDanhGia>>() {
            @Override
            public void onSuccess(List<BaoHanhDanhGia> result) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressWarranty.setVisibility(View.GONE);
                if (result == null || result.isEmpty()) {
                    binding.layoutEmptyWarranties.setVisibility(View.VISIBLE);
                    binding.rvWarrantyHistory.setVisibility(View.GONE);
                } else {
                    binding.layoutEmptyWarranties.setVisibility(View.GONE);
                    binding.rvWarrantyHistory.setVisibility(View.VISIBLE);
                    adapter.submitList(result);
                }
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressWarranty.setVisibility(View.GONE);
                if (adapter.getItemCount() == 0) {
                    binding.layoutEmptyWarranties.setVisibility(View.VISIBLE);
                    binding.rvWarrantyHistory.setVisibility(View.GONE);
                }
                Toast.makeText(WarrantyHistoryActivity.this, "Đang hiển thị bản lưu ngoại tuyến", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
