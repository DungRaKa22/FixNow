package com.fixnow.app.ui.technician;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ItemTechnicianHistoryBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TechnicianHistoryAdapter extends RecyclerView.Adapter<TechnicianHistoryAdapter.HistoryViewHolder> {

    private final List<BaoHanhDanhGia> items = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", new Locale("vi", "VN"));

    public void submitList(List<BaoHanhDanhGia> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTechnicianHistoryBinding binding = ItemTechnicianHistoryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new HistoryViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class HistoryViewHolder extends RecyclerView.ViewHolder {
        private final ItemTechnicianHistoryBinding binding;

        HistoryViewHolder(ItemTechnicianHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(BaoHanhDanhGia item) {
            NearbyJobAdapter.bindCategoryBadge(
                    binding.cardCategoryBadge,
                    binding.tvCategoryName,
                    binding.ivCategoryIcon,
                    item.getChuyenMon()
            );

            binding.tvHistoryCode.setText("#" + (item.getMaHoSo() != null ? item.getMaHoSo() : "---"));
            binding.tvHistoryEarned.setText("+" + RepairRepository.formatVnd(item.getGiaCuoiCung()));
            binding.tvHistorySummary.setText(
                    item.getTomTatSuCo() != null && !item.getTomTatSuCo().trim().isEmpty()
                            ? item.getTomTatSuCo().trim()
                            : "Sửa chữa hoàn tất"
            );

            if (item.getNgayHoanThanh() > 0) {
                binding.tvHistoryDate.setText("Hoàn thành: " + dateFormat.format(new Date(item.getNgayHoanThanh())));
            } else {
                binding.tvHistoryDate.setText("Hoàn thành: ---");
            }

            if (item.getSoThangBaoHanh() > 0) {
                binding.tvHistoryWarrantyBadge.setVisibility(View.VISIBLE);
                binding.tvHistoryWarrantyBadge.setText("BH " + item.getSoThangBaoHanh() + " tháng");
            } else {
                binding.tvHistoryWarrantyBadge.setVisibility(View.GONE);
            }

            binding.tvHistoryRating.setText(String.format(Locale.getDefault(), "%.1f", item.getSoSaoDanhGia()));

            String review = item.getNhanXet() != null ? item.getNhanXet().trim() : "";
            if (!review.isEmpty()) {
                binding.tvCustomerReview.setVisibility(View.VISIBLE);
                binding.tvCustomerReview.setText("“" + review + "”");
            } else {
                binding.tvCustomerReview.setVisibility(View.GONE);
            }
        }
    }
}
