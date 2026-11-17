package com.fixnow.app.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ItemBaoGiaBinding;
import com.fixnow.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

public class BaoGiaAdapter extends RecyclerView.Adapter<BaoGiaAdapter.BaoGiaViewHolder> {

    public interface OnAcceptQuoteClickListener {
        void onAccept(BaoGia quote);
    }

    private final List<BaoGia> quoteList = new ArrayList<>();
    private long aiMaxPrice;
    private final OnAcceptQuoteClickListener listener;

    public BaoGiaAdapter(long aiMaxPrice, OnAcceptQuoteClickListener listener) {
        this.aiMaxPrice = aiMaxPrice;
        this.listener = listener;
    }

    public void updateQuotes(List<BaoGia> quotes, long aiMaxPrice) {
        this.quoteList.clear();
        if (quotes != null) {
            this.quoteList.addAll(quotes);
        }
        this.aiMaxPrice = aiMaxPrice;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BaoGiaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBaoGiaBinding binding = ItemBaoGiaBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new BaoGiaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull BaoGiaViewHolder holder, int position) {
        BaoGia quote = quoteList.get(position);
        holder.bind(quote);
    }

    @Override
    public int getItemCount() {
        return quoteList.size();
    }

    // Kiểm tra báo giá có vượt quá ngưỡng 1.3 lần trần AI (Review Focus #4)
    public static boolean isPriceHighAlert(long quotePrice, long aiMaxPrice) {
        if (aiMaxPrice <= 0) return false;
        return quotePrice > (long) (aiMaxPrice * 1.3);
    }

    // Tính phần trăm vượt giá tham chiếu
    public static int calculateOverPricePercent(long quotePrice, long aiMaxPrice) {
        if (aiMaxPrice <= 0 || quotePrice <= aiMaxPrice) return 0;
        return (int) Math.round(((double) (quotePrice - aiMaxPrice) / aiMaxPrice) * 100);
    }

    // Đóng gói logic chuyển đổi trạng thái khi chốt thợ
    public static void applyAcceptedQuote(YeuCauSuaChua request, BaoGia quote) {
        if (request == null || quote == null) return;
        request.setTrangThai(Constants.STATUS_DA_CHOT);
        request.setMaBaoGiaDuocChon(quote.getMaBaoGia());
        request.setMaThoDuocChon(quote.getMaTho());
        request.setTenThoDuocChon(quote.getTenTho());
        request.setSoDienThoaiTho(quote.getSoDienThoaiTho());
        request.setGiaThoaThuan(quote.getGiaDeXuat());
        quote.setTrangThai(Constants.QUOTE_CHAP_NHAN);
    }

    class BaoGiaViewHolder extends RecyclerView.ViewHolder {
        private final ItemBaoGiaBinding binding;

        public BaoGiaViewHolder(ItemBaoGiaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(BaoGia quote) {
            binding.tvTechName.setText(quote.getTenTho() != null ? quote.getTenTho() : "Thợ Sửa Chữa");
            binding.tvTechRating.setText((quote.getDiemDanhGiaTho() > 0 ? quote.getDiemDanhGiaTho() : 5.0) + " ★");
            binding.tvTechJobs.setText("• " + quote.getSoDonThoHoanThanh() + " đơn");

            String distEta = "Cách " + quote.getKhoangCachKm() + " km • " +
                    (quote.getThoiGianDuKienPhut() > 0 ? quote.getThoiGianDuKienPhut() : 15) + " phút tới";
            binding.tvDistanceEta.setText(distEta);

            binding.tvProposedPrice.setText(RepairRepository.formatVnd(quote.getGiaDeXuat()));

            if (quote.getChiTietChiPhi() != null && !quote.getChiTietChiPhi().isEmpty()) {
                binding.tvCostBreakdown.setText(quote.getChiTietChiPhi());
                binding.tvCostBreakdown.setVisibility(View.VISIBLE);
            } else {
                binding.tvCostBreakdown.setVisibility(View.GONE);
            }

            // Kiểm tra và hiển thị cảnh báo giá cao
            if (isPriceHighAlert(quote.getGiaDeXuat(), aiMaxPrice)) {
                int overPercent = calculateOverPricePercent(quote.getGiaDeXuat(), aiMaxPrice);
                binding.tvPriceAlertMessage.setText("Cao hơn " + overPercent + "% giá tham chiếu AI");
                binding.layoutPriceAlert.setVisibility(View.VISIBLE);
            } else {
                binding.layoutPriceAlert.setVisibility(View.GONE);
            }

            binding.btnAcceptQuote.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAccept(quote);
                }
            });
        }
    }
}
