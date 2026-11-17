package com.fixnow.app.ui.technician;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityJobDetailQuoteBinding;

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
    }

    private void populateJobDetails() {
        binding.tvJobCategory.setText(job.getChuyenMon() != null ? job.getChuyenMon() : "GIA_DUNG");
        binding.tvJobDistance.setText("Cách " + distanceKm + " km");
        binding.tvJobAddress.setText(job.getDiaChiText() != null ? job.getDiaChiText() : "Địa chỉ liên hệ");
        binding.tvJobDesc.setText(job.getMoTaSuCo() != null ? job.getMoTaSuCo() : "");

        if (job.getDanhSachAnh() != null && !job.getDanhSachAnh().isEmpty()) {
            binding.ivJobDetailImage.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(job.getDanhSachAnh().get(0))
                    .into(binding.ivJobDetailImage);
        }

        if (job.getChanDoanAi() != null) {
            String priceRef = RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMinPrice()) + " – " +
                    RepairRepository.formatVnd(job.getChanDoanAi().getEstimatedMaxPrice());
            binding.tvAiPriceRef.setText(priceRef);
            binding.cardAiRef.setVisibility(View.VISIBLE);
        } else {
            binding.cardAiRef.setVisibility(View.GONE);
        }
    }

    private void loadTechnicianProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                currentTech = user;
            }

            @Override
            public void onError(Exception exception) {
            }
        });
    }

    private void setupListeners() {
        binding.btnSubmitQuotation.setOnClickListener(v -> submitQuote());

        binding.chipEta10.setOnClickListener(v -> binding.etEtaMinutes.setText("10"));
        binding.chipEta15.setOnClickListener(v -> binding.etEtaMinutes.setText("15"));
        binding.chipEta25.setOnClickListener(v -> binding.etEtaMinutes.setText("25"));
        binding.chipEta35.setOnClickListener(v -> binding.etEtaMinutes.setText("35"));
    }

    private void submitQuote() {
        String priceStr = binding.etQuotedPrice.getText() != null
                ? binding.etQuotedPrice.getText().toString().trim()
                : "";

        if (priceStr.isEmpty()) {
            binding.tilQuotedPrice.setError("Vui lòng nhập giá đề xuất");
            return;
        } else {
            binding.tilQuotedPrice.setError(null);
        }

        long price;
        try {
            price = Long.parseLong(priceStr);
            if (price <= 0) {
                binding.tilQuotedPrice.setError("Giá phải lớn hơn 0");
                return;
            }
        } catch (NumberFormatException e) {
            binding.tilQuotedPrice.setError("Giá không hợp lệ");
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
            eta = Integer.parseInt(etaStr);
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
                setLoading(false);
                Toast.makeText(JobDetailQuoteActivity.this, "Đã gửi báo giá thành công tới khách hàng!", Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(Exception exception) {
                setLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Gửi báo giá thất bại";
                Toast.makeText(JobDetailQuoteActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean isLoading) {
        binding.progressSubmitQuote.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnSubmitQuotation.setEnabled(!isLoading);
        binding.btnSubmitQuotation.setText(isLoading ? "" : "GỬI BÁO GIÁ CHO KHÁCH");
    }
}
