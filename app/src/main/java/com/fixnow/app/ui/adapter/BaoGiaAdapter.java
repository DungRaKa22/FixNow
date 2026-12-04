package com.fixnow.app.ui.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ItemBaoGiaBinding;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.UiMotionHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BaoGiaAdapter extends RecyclerView.Adapter<BaoGiaAdapter.BaoGiaViewHolder> {

    public interface OnAcceptQuoteClickListener {
        void onAccept(BaoGia quote);
    }

    private final List<BaoGia> quoteList = new ArrayList<>();
    private long aiMaxPrice;
    private int bestQuoteIndex = -1;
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
        recomputeBestQuoteIndex();
        notifyDataSetChanged();
    }

    public void updateAiMaxPrice(long aiMaxPrice) {
        if (this.aiMaxPrice == aiMaxPrice) {
            return;
        }
        this.aiMaxPrice = aiMaxPrice;
        recomputeBestQuoteIndex();
        notifyDataSetChanged();
    }

    private void recomputeBestQuoteIndex() {
        if (quoteList.isEmpty()) {
            bestQuoteIndex = -1;
            return;
        }
        if (aiMaxPrice > 0) {
            for (int i = 0; i < quoteList.size(); i++) {
                BaoGia q = quoteList.get(i);
                if (q != null && q.getGiaDeXuat() > 0 && q.getGiaDeXuat() <= aiMaxPrice) {
                    bestQuoteIndex = i;
                    return;
                }
            }
            BaoGia first = quoteList.get(0);
            bestQuoteIndex = (first != null && !isPriceHighAlert(first.getGiaDeXuat(), aiMaxPrice)) ? 0 : -1;
        } else {
            bestQuoteIndex = 0;
        }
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
        holder.bind(quote, position == bestQuoteIndex);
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
            UiMotionHelper.attachPressScale(binding.btnAcceptQuote);
        }

        public void bind(BaoGia quote, boolean isBestRecommendation) {
            Context context = binding.getRoot().getContext();

            String techName = quote.getTenTho() != null && !quote.getTenTho().trim().isEmpty()
                    ? quote.getTenTho().trim()
                    : "Thợ Sửa Chữa";
            binding.tvTechName.setText(techName);
            binding.tvTechInitial.setText(techName.substring(0, 1).toUpperCase(Locale.getDefault()));

            double rating = quote.getDiemDanhGiaTho() > 0 ? quote.getDiemDanhGiaTho() : 5.0;
            binding.tvTechRating.setText(String.format(Locale.getDefault(), "%.1f", rating));
            binding.tvTechJobs.setText("• " + quote.getSoDonThoHoanThanh() + " đơn");

            String distEta = String.format(
                    Locale.getDefault(),
                    "Cách %.1f km • %d phút tới",
                    quote.getKhoangCachKm(),
                    quote.getThoiGianDuKienPhut() > 0 ? quote.getThoiGianDuKienPhut() : 15
            );
            binding.tvDistanceEta.setText(distEta);

            binding.tvProposedPrice.setText(RepairRepository.formatVnd(quote.getGiaDeXuat()));

            if (quote.getChiTietChiPhi() != null && !quote.getChiTietChiPhi().trim().isEmpty()) {
                binding.tvCostBreakdown.setText(quote.getChiTietChiPhi().trim());
                binding.tvCostBreakdown.setVisibility(View.VISIBLE);
            } else {
                binding.tvCostBreakdown.setVisibility(View.GONE);
            }

            binding.layoutBestBadge.setVisibility(isBestRecommendation ? View.VISIBLE : View.GONE);

            boolean isWithinAiRange = aiMaxPrice > 0 && quote.getGiaDeXuat() > 0 && quote.getGiaDeXuat() <= aiMaxPrice;
            binding.layoutAiStandardBadge.setVisibility(isWithinAiRange ? View.VISIBLE : View.GONE);

            boolean highAlert = isPriceHighAlert(quote.getGiaDeXuat(), aiMaxPrice);
            if (highAlert) {
                int overPercent = calculateOverPricePercent(quote.getGiaDeXuat(), aiMaxPrice);
                binding.tvPriceAlertMessage.setText(context.getString(R.string.badge_price_over_alert, overPercent));
                binding.layoutPriceAlert.setVisibility(View.VISIBLE);
            } else {
                binding.layoutPriceAlert.setVisibility(View.GONE);
            }

            float density = context.getResources().getDisplayMetrics().density;
            if (isBestRecommendation) {
                binding.cardBaoGia.setStrokeColor(ContextCompat.getColor(context, R.color.primary));
                binding.cardBaoGia.setStrokeWidth(Math.round(2 * density));
            } else if (highAlert) {
                binding.cardBaoGia.setStrokeColor(ContextCompat.getColor(context, R.color.error));
                binding.cardBaoGia.setStrokeWidth(Math.round(1.5f * density));
            } else {
                binding.cardBaoGia.setStrokeColor(ContextCompat.getColor(context, R.color.outline_variant));
                binding.cardBaoGia.setStrokeWidth(Math.round(1 * density));
            }

            binding.btnAcceptQuote.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAccept(quote);
                }
            });
        }
    }
}
