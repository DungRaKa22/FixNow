package com.fixnow.app.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.data.repository.ReviewWarrantyRepository;
import com.fixnow.app.databinding.ItemBaoHanhBinding;
import com.fixnow.app.ui.technician.NearbyJobAdapter;
import com.fixnow.app.utils.UiMotionHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class WarrantyHistoryAdapter extends RecyclerView.Adapter<WarrantyHistoryAdapter.WarrantyViewHolder> {

    public interface OnWarrantyActionListener {
        void onCallTechnician(BaoHanhDanhGia item);
        void onRequestWarrantyAgain(BaoHanhDanhGia item, boolean isWarrantyValid);
    }

    private final List<BaoHanhDanhGia> items = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", new Locale("vi", "VN"));
    @Nullable
    private final OnWarrantyActionListener actionListener;

    public WarrantyHistoryAdapter() {
        this(null);
    }

    public WarrantyHistoryAdapter(@Nullable OnWarrantyActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public static String buildWarrantyReRequestDescription(@Nullable BaoHanhDanhGia item, boolean isWarrantyValid) {
        String code = (item != null && item.getMaHoSo() != null && !item.getMaHoSo().trim().isEmpty())
                ? "#" + item.getMaHoSo().trim()
                : "";
        String tech = (item != null && item.getTenTho() != null && !item.getTenTho().trim().isEmpty())
                ? item.getTenTho().trim()
                : "";
        String summary = (item != null && item.getTomTatSuCo() != null && !item.getTomTatSuCo().trim().isEmpty())
                ? item.getTomTatSuCo().trim()
                : "Sự cố cần kiểm tra lại";

        StringBuilder sb = new StringBuilder();
        if (isWarrantyValid) {
            sb.append("[Yêu cầu bảo hành");
            if (!code.isEmpty()) {
                sb.append(" ").append(code);
            }
            if (!tech.isEmpty()) {
                sb.append(" - Thợ: ").append(tech);
            }
            sb.append("] Sự cố tái diễn: ").append(summary);
        } else {
            sb.append("[Đặt sửa lại");
            if (!code.isEmpty()) {
                sb.append(" từ ").append(code);
            }
            sb.append("] ").append(summary);
        }
        return sb.toString();
    }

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
            UiMotionHelper.attachPressScale(binding.btnCallWarrantyTech);
            UiMotionHelper.attachPressScale(binding.btnRequestWarranty);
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

            int tealAccent = ContextCompat.getColor(context, R.color.tertiary_container);
            int successBg = ContextCompat.getColor(context, R.color.pill_success_bg);
            int successFg = ContextCompat.getColor(context, R.color.pill_success_fg);

            if (isValid) {
                if (remainingDays > 0) {
                    binding.tvWarrantyStatusBadge.setText(context.getString(R.string.warranty_status_active, remainingDays));
                } else {
                    binding.tvWarrantyStatusBadge.setText("Còn hạn < 1 ngày");
                }
                binding.tvWarrantyStatusBadge.setBackgroundResource(R.drawable.bg_pill_success);
                binding.tvWarrantyStatusBadge.setTextColor(successFg);
                binding.cardWarrantyCertificate.setStrokeColor(tealAccent);
                binding.layoutCertificateHeader.setBackgroundColor(successBg);
                binding.progressWarrantyRemaining.setIndicatorColor(tealAccent);
                binding.tvWarrantyExpiryInfo.setTextColor(successFg);
                binding.tvWarrantyPercent.setTextColor(successFg);
                binding.tvWarrantyCode.setTextColor(ContextCompat.getColor(context, R.color.tertiary));
            } else {
                binding.tvWarrantyStatusBadge.setText(R.string.warranty_status_expired);
                binding.tvWarrantyStatusBadge.setBackgroundResource(R.drawable.bg_pill_danger);
                binding.tvWarrantyStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.pill_danger_fg));
                binding.cardWarrantyCertificate.setStrokeColor(ContextCompat.getColor(context, R.color.outline_variant));
                binding.layoutCertificateHeader.setBackgroundColor(ContextCompat.getColor(context, R.color.surface_container_low));
                binding.progressWarrantyRemaining.setIndicatorColor(ContextCompat.getColor(context, R.color.outline));
                binding.tvWarrantyExpiryInfo.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
                binding.tvWarrantyPercent.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
                binding.tvWarrantyCode.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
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

            String techPhone = item.getSoDienThoaiTho() != null ? item.getSoDienThoaiTho().trim() : "";
            if (!techPhone.isEmpty()) {
                binding.btnCallWarrantyTech.setVisibility(View.VISIBLE);
                binding.btnCallWarrantyTech.setOnClickListener(v -> {
                    if (actionListener != null) {
                        actionListener.onCallTechnician(item);
                    }
                });
            } else {
                binding.btnCallWarrantyTech.setVisibility(View.GONE);
                binding.btnCallWarrantyTech.setOnClickListener(null);
            }

            if (isValid) {
                binding.btnRequestWarranty.setText(R.string.cta_re_warranty);
                binding.btnRequestWarranty.setBackgroundTintList(ColorStateList.valueOf(tealAccent));
                binding.btnRequestWarranty.setTextColor(ContextCompat.getColor(context, R.color.on_tertiary_container));
            } else {
                binding.btnRequestWarranty.setText(R.string.cta_rebook_repair);
                binding.btnRequestWarranty.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(context, R.color.surface_container_high))
                );
                binding.btnRequestWarranty.setTextColor(ContextCompat.getColor(context, R.color.primary));
            }
            binding.btnRequestWarranty.setOnClickListener(v -> {
                if (actionListener != null) {
                    actionListener.onRequestWarrantyAgain(item, isValid);
                }
            });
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
