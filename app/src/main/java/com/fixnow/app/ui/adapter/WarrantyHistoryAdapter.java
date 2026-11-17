package com.fixnow.app.ui.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;
import com.fixnow.app.databinding.ItemBaoHanhBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WarrantyHistoryAdapter extends RecyclerView.Adapter<WarrantyHistoryAdapter.WarrantyViewHolder> {

    private final List<BaoHanhDanhGia> items = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", new Locale("vi", "VN"));

    public void submitList(List<BaoHanhDanhGia> list) {
        this.items.clear();
        if (list != null) {
            this.items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public WarrantyViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBaoHanhBinding binding = ItemBaoHanhBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new WarrantyViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull WarrantyViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class WarrantyViewHolder extends RecyclerView.ViewHolder {
        private final ItemBaoHanhBinding binding;

        public WarrantyViewHolder(ItemBaoHanhBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(BaoHanhDanhGia item) {
            binding.tvWarrantyCode.setText("#" + item.getMaHoSo());
            binding.tvProblemSummary.setText(item.getTomTatSuCo() != null ? item.getTomTatSuCo() : "Sửa chữa hoàn tất");
            binding.tvTechName.setText("Thợ: " + (item.getTenTho() != null ? item.getTenTho() : "---"));
            binding.tvTechSpecialty.setText(item.getChuyenMon() != null ? item.getChuyenMon() : "Sửa chữa");
            binding.tvRatingStars.setText(item.getSoSaoDanhGia() + " ★");
            binding.tvFinalCost.setText(RepairRepository.formatVnd(item.getGiaCuoiCung()));

            if (item.getNgayHoanThanh() > 0) {
                binding.tvCompletionDate.setText("Hoàn thành: " + dateFormat.format(new Date(item.getNgayHoanThanh())));
            } else {
                binding.tvCompletionDate.setText("Hoàn thành: ---");
            }

            // Tính số ngày còn lại của bảo hành
            long now = System.currentTimeMillis();
            long remainingDays = ReviewWarrantyRepository.calculateRemainingWarrantyDays(item.getNgayHetHanBaoHanh(), now);

            if (remainingDays > 0) {
                binding.tvWarrantyStatusBadge.setText("Còn hạn " + remainingDays + " ngày");
                binding.tvWarrantyStatusBadge.setBackgroundColor(Color.parseColor("#E8F5E9"));
                binding.tvWarrantyStatusBadge.setTextColor(Color.parseColor("#2E7D32"));
            } else {
                binding.tvWarrantyStatusBadge.setText("Đã hết hạn");
                binding.tvWarrantyStatusBadge.setBackgroundColor(Color.parseColor("#EEEEEE"));
                binding.tvWarrantyStatusBadge.setTextColor(Color.parseColor("#757575"));
            }

            String terms = item.getDieuKhoanBaoHanh();
            if (terms != null && !terms.isEmpty()) {
                binding.tvTermsPreview.setText(terms);
            } else {
                binding.tvTermsPreview.setText("Bảo hành theo cam kết điện tử FixNow.");
            }
        }
    }
}
