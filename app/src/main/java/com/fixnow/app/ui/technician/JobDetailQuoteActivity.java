package com.fixnow.app.ui.technician;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityJobDetailQuoteBinding;
import com.fixnow.app.utils.FixBotFeedbackHelper;

public class JobDetailQuoteActivity extends AppCompatActivity {

    private ActivityJobDetailQuoteBinding binding;
    private GeoTechnicianRepository geoRepo;
    private AuthRepository authRepo;

    private YeuCauSuaChua job;
    private double distanceKm = 1.0;
    private NguoiDung currentTech;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityJobDetailQuoteBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        geoRepo = GeoTechnicianRepository.getInstance();
        authRepo = AuthRepository.getInstance();

        job = (YeuCauSuaChua) getIntent().getSerializableExtra("job");
        distanceKm = getIntent().getDoubleExtra("distanceKm", 1.0);

        if (job == null) {
            Toast.makeText(this, "Không tìm thấy dữ liệu yêu cầu", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        populateJobDetails();
        loadTechnicianProfile();
        setupListeners();
        updatePriceAdvisor("");
    }

    private void populateJobDetails() {
        NearbyJobAdapter.bindCategoryBadge(
                binding.cardCategoryBadge,
                binding.tvJobCategory,
                binding.ivCategoryIcon,
                job.getChuyenMon()
        );
        binding.tvJobDistance.setText("Cách " + distanceKm + " km");
        binding.tvJobAddress.setText(job.getDiaChiText() != null ? job.getDiaChiText() : "Địa chỉ liên hệ");
        binding.tvJobDesc.setText(job.getMoTaSuCo() != null ? job.getMoTaSuCo() : "");

        if (job.getDanhSachAnh() != null && !job.getDanhSachAnh().isEmpty()) {
            binding.cardJobPhoto.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(job.getDanhSachAnh().get(0))
                    .centerCrop()
                    .into(binding.ivJobDetailImage);
        } else {
            binding.cardJobPhoto.setVisibility(View.GONE);
        }

        if (job.getChanDoanAi() != null && job.getChanDoanAi().getEstimatedMaxPrice() > 0) {
            String priceRef = RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMinPrice()) + " – " +
                    RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMaxPrice());
            binding.tvAiPriceRef.setText(priceRef);
            String detected = job.getChanDoanAi().getDetectedIssue();
            if (detected != null && !detected.trim().isEmpty()) {
                binding.tvAiDetectedIssue.setText(detected.trim());
                binding.tvAiDetectedIssue.setVisibility(View.VISIBLE);
            } else {
                binding.tvAiDetectedIssue.setVisibility(View.GONE);
            }
            binding.cardAiRef.setVisibility(View.VISIBLE);
        } else {
            binding.cardAiRef.setVisibility(View.GONE);
        }
    }

    private void loadTechnicianProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (isFinishing() || isDestroyed()) return;
                currentTech = user;
            }

            @Override
            public void onError(Exception exception) {
            }
        });
    }

    private void setupListeners() {
        binding.toolbarJobQuote.setNavigationOnClickListener(v -> finish());
        binding.btnSubmitQuotation.setOnClickListener(v -> submitQuote());

        binding.chipEta10.setOnClickListener(v -> binding.etEtaMinutes.setText("10"));
        binding.chipEta15.setOnClickListener(v -> binding.etEtaMinutes.setText("15"));
        binding.chipEta25.setOnClickListener(v -> binding.etEtaMinutes.setText("25"));
        binding.chipEta35.setOnClickListener(v -> binding.etEtaMinutes.setText("35"));

        binding.etQuotedPrice.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (binding.tilQuotedPrice.getError() != null) {
                    binding.tilQuotedPrice.setError(null);
                }
                updatePriceAdvisor(s != null ? s.toString() : "");
            }
        });
    }

    private long parsePriceSafely(String raw) {
        if (raw == null) {
            return 0L;
        }
        String cleaned = raw.trim().replace(".", "").replace(",", "");
        if (cleaned.isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(cleaned);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private void updatePriceAdvisor(String rawPrice) {
        long proposedPrice = parsePriceSafely(rawPrice);
        long aiMin = (job != null && job.getChanDoanAi() != null)
                ? job.getChanDoanAi().getEstimatedMinPrice()
                : 0L;
        long aiMax = (job != null && job.getChanDoanAi() != null)
                ? job.getChanDoanAi().getEstimatedMaxPrice()
                : 0L;

        FixBotFeedbackHelper.QuotePriceFeedback feedback =
                FixBotFeedbackHelper.evaluateQuotePrice(proposedPrice, aiMin, aiMax);

        binding.tvFixBotAdvice.setText(feedback.message);

        int bgColor;
        int strokeColor;
        int textColor;
        int mascotRes;

        switch (feedback.level) {
            case IN_AI_RANGE:
                bgColor = ContextCompat.getColor(this, R.color.pill_success_bg);
                strokeColor = Color.parseColor("#A5D6A7");
                textColor = ContextCompat.getColor(this, R.color.pill_success_fg);
                mascotRes = R.drawable.ic_mascot_fixbot_scan;
                break;
            case SLIGHTLY_HIGH:
                bgColor = ContextCompat.getColor(this, R.color.pill_warning_bg);
                strokeColor = Color.parseColor("#FFCC80");
                textColor = ContextCompat.getColor(this, R.color.pill_warning_fg);
                mascotRes = R.drawable.ic_mascot_fixbot_alert;
                break;
            case OVER_PRICE_ALERT:
                bgColor = ContextCompat.getColor(this, R.color.pill_danger_bg);
                strokeColor = Color.parseColor("#EF9A9A");
                textColor = ContextCompat.getColor(this, R.color.pill_danger_fg);
                mascotRes = R.drawable.ic_mascot_fixbot_alert;
                break;
            case NO_AI_REF:
                bgColor = ContextCompat.getColor(this, R.color.surface_container);
                strokeColor = ContextCompat.getColor(this, R.color.outline_variant);
                textColor = ContextCompat.getColor(this, R.color.primary);
                mascotRes = R.drawable.ic_mascot_fixbot_scan;
                break;
            case EMPTY:
            default:
                bgColor = ContextCompat.getColor(this, R.color.surface_container_low);
                strokeColor = ContextCompat.getColor(this, R.color.surface_container_high);
                textColor = ContextCompat.getColor(this, R.color.text_secondary);
                mascotRes = R.drawable.ic_mascot_fixbot_scan;
                break;
        }

        binding.cardFixBotAdvisor.setCardBackgroundColor(bgColor);
        binding.cardFixBotAdvisor.setStrokeColor(strokeColor);
        binding.tvFixBotAdvice.setTextColor(textColor);
        binding.ivFixBotAdviceIcon.setImageResource(mascotRes);
    }

    private void submitQuote() {
        String priceStr = binding.etQuotedPrice.getText() != null
                ? binding.etQuotedPrice.getText().toString().trim()
                : "";

        if (priceStr.isEmpty()) {
            binding.tilQuotedPrice.setError("Vui lòng nhập giá đề xuất");
            return;
        }
        binding.tilQuotedPrice.setError(null);

        long price = parsePriceSafely(priceStr);
        if (price <= 0) {
            binding.tilQuotedPrice.setError("Giá phải lớn hơn 0");
            return;
        }

        String costDetails = binding.etCostDetails.getText() != null
                ? binding.etCostDetails.getText().toString().trim()
                : "";

        String etaStr = binding.etEtaMinutes.getText() != null
                ? binding.etEtaMinutes.getText().toString().trim()
                : "15";
        int eta = 15;
        try {
            int parsedEta = Integer.parseInt(etaStr);
            if (parsedEta > 0) {
                eta = parsedEta;
            }
        } catch (NumberFormatException ignored) {
        }

        setLoading(true);

        BaoGia quotation = new BaoGia();
        quotation.setMaYeuCau(job.getMaYeuCau());
        quotation.setGiaDeXuat(price);
        quotation.setChiTietChiPhi(costDetails);
        quotation.setThoiGianDuKienPhut(eta);
        quotation.setKhoangCachKm(distanceKm);

        if (currentTech != null) {
            quotation.setMaTho(currentTech.getUid());
            quotation.setTenTho(currentTech.getHoTen() != null ? currentTech.getHoTen() : "Thợ Sửa Chữa");
            quotation.setSoDienThoaiTho(currentTech.getSoDienThoai() != null ? currentTech.getSoDienThoai() : "");
            quotation.setAnhTho(currentTech.getAnhDaiDien() != null ? currentTech.getAnhDaiDien() : "");
            quotation.setDiemDanhGiaTho(currentTech.getDiemDanhGia() > 0 ? currentTech.getDiemDanhGia() : 5.0);
            quotation.setSoDonThoHoanThanh(currentTech.getSoDonHoanThanh());
        } else {
            quotation.setMaTho(authRepo.getCurrentUserId() != null ? authRepo.getCurrentUserId() : "tech_demo");
            quotation.setTenTho("Thợ FixNow");
            quotation.setDiemDanhGiaTho(5.0);
        }

        geoRepo.submitQuotation(quotation, new GeoTechnicianRepository.Callback<String>() {
            @Override
            public void onSuccess(String quoteId) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                Toast.makeText(JobDetailQuoteActivity.this, "Đã gửi báo giá thành công tới khách hàng!", Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Gửi báo giá thất bại";
                Toast.makeText(JobDetailQuoteActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean isLoading) {
        binding.progressSubmitQuote.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnSubmitQuotation.setEnabled(!isLoading);
        binding.btnSubmitQuotation.setText(isLoading ? "" : getString(R.string.cta_send_quote));
    }
}
