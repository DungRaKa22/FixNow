package com.fixnow.app.ui.adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;
import com.fixnow.app.databinding.ItemBaoHanhBinding;
import com.fixnow.app.ui.technician.NearbyJobAdapter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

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
            Context context = binding.getRoot().getContext();

            binding.tvWarrantyCode.setText("#" + item.getMaHoSo());
            binding.tvProblemSummary.setText(
                    item.getTomTatSuCo() != null && !item.getTomTatSuCo().trim().isEmpty()
                            ? item.getTomTatSuCo().trim()
                            : "Sửa chữa hoàn tất"
            );
            binding.tvTechName.setText("Thợ: " + (item.getTenTho() != null ? item.getTenTho() : "---"));

            NearbyJobAdapter.bindCategoryBadge(
                    binding.cardCategoryBadge,
                    binding.tvTechSpecialty,
                    binding.ivCategoryIcon,
                    item.getChuyenMon()
            );

            binding.tvRatingStars.setText(String.format(Locale.getDefault(), "%.1f", item.getSoSaoDanhGia()));
            binding.tvFinalCost.setText(RepairRepository.formatVnd(item.getGiaCuoiCung()));

            if (item.getNgayHoanThanh() > 0) {
                binding.tvCompletionDate.setText("Hoàn thành: " + dateFormat.format(new Date(item.getNgayHoanThanh())));
            } else {
                binding.tvCompletionDate.setText("Hoàn thành: ---");
            }

            long now = System.currentTimeMillis();
            long expiry = item.getNgayHetHanBaoHanh();
            boolean isValid = ReviewWarrantyRepository.isWarrantyValid(expiry, now);
            long remainingDays = ReviewWarrantyRepository.calculateRemainingWarrantyDays(expiry, now);
            int remainingPercent = computeRemainingPercent(item, now, isValid);

            int tealAccent = Color.parseColor("#00897B");
            if (isValid) {
                if (remainingDays > 0) {
                    binding.tvWarrantyStatusBadge.setText(context.getString(R.string.warranty_status_active, remainingDays));
                } else {
                    binding.tvWarrantyStatusBadge.setText("Còn hạn < 1 ngày");
                }
                binding.tvWarrantyStatusBadge.setBackgroundResource(R.drawable.bg_pill_success);
                binding.tvWarrantyStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.pill_success_fg));
                binding.cardWarrantyCertificate.setStrokeColor(tealAccent);
                binding.layoutCertificateHeader.setBackgroundColor(Color.parseColor("#E0F2F1"));
                binding.progressWarrantyRemaining.setIndicatorColor(tealAccent);
                binding.tvWarrantyExpiryInfo.setTextColor(Color.parseColor("#00695C"));
                binding.tvWarrantyPercent.setTextColor(tealAccent);
            } else {
                binding.tvWarrantyStatusBadge.setText(R.string.warranty_status_expired);
                binding.tvWarrantyStatusBadge.setBackgroundResource(R.drawable.bg_pill_danger);
                binding.tvWarrantyStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.pill_danger_fg));
                binding.cardWarrantyCertificate.setStrokeColor(ContextCompat.getColor(context, R.color.outline_variant));
                binding.layoutCertificateHeader.setBackgroundColor(ContextCompat.getColor(context, R.color.surface_container_low));
                binding.progressWarrantyRemaining.setIndicatorColor(ContextCompat.getColor(context, R.color.outline));
                binding.tvWarrantyExpiryInfo.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
                binding.tvWarrantyPercent.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            }

            binding.progressWarrantyRemaining.setProgress(remainingPercent);
            binding.tvWarrantyPercent.setText(remainingPercent + "%");

            if (expiry > 0) {
                String expiryStr = dateFormat.format(new Date(expiry));
                if (item.getSoThangBaoHanh() > 0) {
                    binding.tvWarrantyExpiryInfo.setText("Hiệu lực đến " + expiryStr + " • " + item.getSoThangBaoHanh() + " tháng");
                } else {
                    binding.tvWarrantyExpiryInfo.setText("Hiệu lực đến " + expiryStr);
                }
            } else {
                binding.tvWarrantyExpiryInfo.setText("Không áp dụng thời hạn bảo hành");
            }

            List<String> afterPhotos = item.getDanhSachAnhSauSua();
            if (afterPhotos != null && !afterPhotos.isEmpty() && afterPhotos.get(0) != null && !afterPhotos.get(0).trim().isEmpty()) {
                binding.cardAfterRepairPhoto.setVisibility(View.VISIBLE);
                Glide.with(context)
                        .load(afterPhotos.get(0).trim())
                        .centerCrop()
                        .into(binding.ivAfterRepairPhoto);
            } else {
                binding.cardAfterRepairPhoto.setVisibility(View.GONE);
            }

            String terms = item.getDieuKhoanBaoHanh();
            if (terms != null && !terms.trim().isEmpty()) {
                binding.tvTermsPreview.setText(terms.trim());
            } else {
                binding.tvTermsPreview.setText("Bảo hành theo cam kết điện tử FixNow.");
            }
        }

        private int computeRemainingPercent(BaoHanhDanhGia item, long now, boolean isValid) {
            if (!isValid) {
                return 0;
            }
            long expiry = item.getNgayHetHanBaoHanh();
            long start = item.getNgayHoanThanh();
            long totalDurationMillis;
            if (start > 0 && expiry > start) {
                totalDurationMillis = expiry - start;
            } else if (item.getSoThangBaoHanh() > 0) {
                totalDurationMillis = item.getSoThangBaoHanh() * TimeUnit.DAYS.toMillis(30);
            } else {
                return 100;
            }
            if (totalDurationMillis <= 0) {
                return 0;
            }
            long remainingMillis = Math.max(0L, expiry - now);
            int percent = (int) Math.round((remainingMillis * 100.0) / totalDurationMillis);
            return Math.max(1, Math.min(100, percent));
        }
    }
}
