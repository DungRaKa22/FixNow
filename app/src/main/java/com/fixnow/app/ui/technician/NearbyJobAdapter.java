package com.fixnow.app.ui.technician;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.R;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ItemNearbyJobBinding;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class NearbyJobAdapter extends RecyclerView.Adapter<NearbyJobAdapter.JobViewHolder> {

    public interface OnJobClickListener {
        void onJobClick(YeuCauSuaChua job, double distanceKm);
    }

    private final List<YeuCauSuaChua> jobList = new ArrayList<>();
    private double techLat;
    private double techLng;
    private final OnJobClickListener listener;

    public NearbyJobAdapter(double techLat, double techLng, OnJobClickListener listener) {
        this.techLat = techLat;
        this.techLng = techLng;
        this.listener = listener;
    }

    public void updateJobs(List<YeuCauSuaChua> jobs, double techLat, double techLng) {
        this.jobList.clear();
        if (jobs != null) {
            this.jobList.addAll(jobs);
        }
        this.techLat = techLat;
        this.techLng = techLng;
        notifyDataSetChanged();
    }

    /**
     * Gắn màu pastel, icon vector và tên danh mục tiếng Việt đồng bộ theo mã chuyên môn.
     */
    public static void bindCategoryBadge(@Nullable MaterialCardView cardBadge,
                                         @NonNull TextView tvBadge,
                                         @Nullable ImageView ivIcon,
                                         @Nullable String categoryCode) {
        Context context = tvBadge.getContext();
        int labelRes = R.string.skill_gia_dung;
        int bgColorRes = R.color.cat_gia_dung_bg;
        int fgColorRes = R.color.cat_gia_dung_fg;
        int iconRes = R.drawable.ic_cat_gia_dung;
        String customLabel = null;

        if (Constants.CAT_DIEN.equals(categoryCode)) {
            labelRes = R.string.skill_dien;
            bgColorRes = R.color.cat_dien_bg;
            fgColorRes = R.color.cat_dien_fg;
            iconRes = R.drawable.ic_cat_dien;
        } else if (Constants.CAT_NUOC.equals(categoryCode)) {
            labelRes = R.string.skill_nuoc;
            bgColorRes = R.color.cat_nuoc_bg;
            fgColorRes = R.color.cat_nuoc_fg;
            iconRes = R.drawable.ic_cat_nuoc;
        } else if (Constants.CAT_DIEU_HOA.equals(categoryCode)) {
            labelRes = R.string.skill_dieu_hoa;
            bgColorRes = R.color.cat_dieu_hoa_bg;
            fgColorRes = R.color.cat_dieu_hoa_fg;
            iconRes = R.drawable.ic_cat_dieu_hoa;
        } else if (Constants.CAT_MAY_TINH.equals(categoryCode)) {
            labelRes = R.string.skill_may_tinh;
            bgColorRes = R.color.cat_may_tinh_bg;
            fgColorRes = R.color.cat_may_tinh_fg;
            iconRes = R.drawable.ic_cat_may_tinh;
        } else if (categoryCode != null && !categoryCode.trim().isEmpty()
                && !Constants.CAT_GIA_DUNG.equals(categoryCode)) {
            customLabel = categoryCode.trim();
        }

        int bgColor = ContextCompat.getColor(context, bgColorRes);
        int fgColor = ContextCompat.getColor(context, fgColorRes);

        if (cardBadge != null) {
            cardBadge.setCardBackgroundColor(bgColor);
        } else {
            tvBadge.setBackgroundColor(bgColor);
        }
        tvBadge.setText(customLabel != null ? customLabel : context.getString(labelRes));
        tvBadge.setTextColor(fgColor);

        if (ivIcon != null) {
            ivIcon.setImageResource(iconRes);
            ImageViewCompat.setImageTintList(ivIcon, ColorStateList.valueOf(fgColor));
        }
    }

    @NonNull
    @Override
    public JobViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemNearbyJobBinding binding = ItemNearbyJobBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new JobViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull JobViewHolder holder, int position) {
        YeuCauSuaChua job = jobList.get(position);
        holder.bind(job);
    }

    @Override
    public int getItemCount() {
        return jobList.size();
    }

    class JobViewHolder extends RecyclerView.ViewHolder {
        private final ItemNearbyJobBinding binding;

        public JobViewHolder(ItemNearbyJobBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            UiMotionHelper.attachPressScale(binding.btnQuoteNow);
        }

        public void bind(YeuCauSuaChua job) {
            bindCategoryBadge(
                    binding.cardCategoryBadge,
                    binding.tvCategoryBadge,
                    binding.ivCategoryIcon,
                    job.getChuyenMon()
            );

            binding.tvJobDescription.setText(
                    job.getMoTaSuCo() != null && !job.getMoTaSuCo().trim().isEmpty()
                            ? job.getMoTaSuCo().trim()
                            : "Sự cố cần kiểm tra"
            );

            String address = job.getDiaChiText();
            if (address != null && !address.trim().isEmpty()) {
                binding.tvJobAddress.setVisibility(View.VISIBLE);
                binding.tvJobAddress.setText(address.trim());
            } else {
                binding.tvJobAddress.setVisibility(View.GONE);
            }

            double distanceKm = 1.0;
            if (job.getViDo() != 0 && job.getKinhDo() != 0 && techLat != 0 && techLng != 0) {
                double meters = GeoFireUtils.getDistanceBetween(
                        new GeoLocation(techLat, techLng),
                        new GeoLocation(job.getViDo(), job.getKinhDo())
                );
                distanceKm = Math.round(meters / 100.0) / 10.0;
            }
            binding.tvDistance.setText(distanceKm + " km");

            if (job.getChanDoanAi() != null && job.getChanDoanAi().getEstimatedMaxPrice() > 0) {
                String priceStr = "AI tham chiếu: " +
                        RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMinPrice()) + " – " +
                        RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMaxPrice());
                binding.tvPriceEstimate.setText(priceStr);
                binding.tvPriceEstimate.setTextColor(
                        ContextCompat.getColor(binding.getRoot().getContext(), R.color.pill_success_fg)
                );
            } else {
                binding.tvPriceEstimate.setText("Chưa có khung giá AI");
                binding.tvPriceEstimate.setTextColor(
                        ContextCompat.getColor(binding.getRoot().getContext(), R.color.text_secondary)
                );
            }

            final double finalDistance = distanceKm;
            View.OnClickListener clickListener = v -> {
                if (listener != null) {
                    listener.onJobClick(job, finalDistance);
                }
            };
            binding.btnQuoteNow.setOnClickListener(clickListener);
            binding.getRoot().setOnClickListener(clickListener);
        }
    }
}
