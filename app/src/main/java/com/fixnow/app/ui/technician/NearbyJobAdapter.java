package com.fixnow.app.ui.technician;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ItemNearbyJobBinding;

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
        }

        public void bind(YeuCauSuaChua job) {
            binding.tvCategoryBadge.setText(job.getChuyenMon() != null ? job.getChuyenMon() : "GIA_DUNG");
            binding.tvJobDescription.setText(job.getMoTaSuCo() != null ? job.getMoTaSuCo() : "Sự cố cần kiểm tra");

            double distanceKm = 1.0;
            if (job.getViDo() != 0 && job.getKinhDo() != 0 && techLat != 0 && techLng != 0) {
                double meters = GeoFireUtils.getDistanceBetween(
                        new GeoLocation(techLat, techLng),
                        new GeoLocation(job.getViDo(), job.getKinhDo())
                );
                distanceKm = Math.round(meters / 100.0) / 10.0;
            }
            binding.tvDistance.setText(distanceKm + " km");

            if (job.getChanDoanAi() != null) {
                String priceStr = "AI tham chiếu: " +
                        RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMinPrice()) + " – " +
                        RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMaxPrice());
                binding.tvPriceEstimate.setText(priceStr);
            } else {
                binding.tvPriceEstimate.setText("AI tham chiếu: 150.000 ₫ – 300.000 ₫");
            }

            final double finalDistance = distanceKm;
            binding.btnQuoteNow.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onJobClick(job, finalDistance);
                }
            });
            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onJobClick(job, finalDistance);
                }
            });
        }
    }
}
