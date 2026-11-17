package com.fixnow.app.ui.technician;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.R;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.remote.media.MediaCompressor;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityActiveJobProgressBinding;
import com.fixnow.app.service.TrackingForegroundService;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ActiveJobProgressActivity extends AppCompatActivity {

    public static final String EXTRA_JOB = "job";

    private ActivityActiveJobProgressBinding binding;
    private YeuCauSuaChua currentJob;
    private FirebaseFirestore firestore;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Uri afterPhotoUri;

    private final ActivityResultLauncher<String> photoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    afterPhotoUri = uri;
                    binding.ivAfterPhoto.setImageURI(uri);
                    binding.ivAfterPhoto.setVisibility(View.VISIBLE);
                    binding.layoutPhotoPlaceholder.setVisibility(View.GONE);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityActiveJobProgressBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        firestore = FirebaseFirestore.getInstance();

        currentJob = (YeuCauSuaChua) getIntent().getSerializableExtra(EXTRA_JOB);
        if (currentJob == null) {
            Toast.makeText(this, "Không tìm thấy thông tin đơn", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        handleInitialStatus();
    }

    private void initViews() {
        binding.tvJobId.setText("Mã đơn: #" + currentJob.getMaYeuCau());
        binding.tvCustomerName.setText("Khách hàng: " + (currentJob.getTenKhachHang() != null ? currentJob.getTenKhachHang() : "Khách hàng"));
        binding.tvCustomerAddress.setText("Địa chỉ: " + (currentJob.getDiaChiText() != null ? currentJob.getDiaChiText() : "---"));
        binding.tvAgreedPrice.setText("Giá đã thỏa thuận: " + RepairRepository.formatVnd(currentJob.getGiaThoaThuan()));

        if (currentJob.getGiaThoaThuan() > 0) {
            binding.etFinalPrice.setText(String.valueOf(currentJob.getGiaThoaThuan()));
        }

        binding.btnCaptureAfterPhoto.setOnClickListener(v -> photoLauncher.launch("image/*"));
        binding.btnStartRepair.setOnClickListener(v -> startRepair());
        binding.btnCompleteRepair.setOnClickListener(v -> submitCompletion());
    }

    private void handleInitialStatus() {
        String status = currentJob.getTrangThai();
        String techId = AuthRepository.getInstance().getCurrentUserId();

        if (Constants.STATUS_DA_CHOT.equals(status)) {
            // Thợ đang trên đường tới -> Bật tracking GPS ngầm
            TrackingForegroundService.startTracking(this, currentJob.getMaYeuCau(), techId);
            binding.btnStartRepair.setVisibility(View.VISIBLE);
            binding.btnStartRepair.setEnabled(true);
        } else if (Constants.STATUS_DANG_SUA.equals(status)) {
            binding.btnStartRepair.setVisibility(View.GONE);
        }
    }

    private void startRepair() {
        binding.btnStartRepair.setEnabled(false);
        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(currentJob.getMaYeuCau())
                .update(
                        "trangThai", Constants.STATUS_DANG_SUA,
                        "ngayCapNhat", System.currentTimeMillis()
                )
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(ActiveJobProgressActivity.this, "Đã cập nhật: Đang tiến hành sửa chữa", Toast.LENGTH_SHORT).show();
                    binding.btnStartRepair.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    binding.btnStartRepair.setEnabled(true);
                    Toast.makeText(ActiveJobProgressActivity.this, "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void submitCompletion() {
        String priceStr = binding.etFinalPrice.getText() != null ? binding.etFinalPrice.getText().toString().trim() : "";
        if (priceStr.isEmpty()) {
            binding.tilFinalPrice.setError("Vui lòng nhập chi phí cuối cùng");
            return;
        }
        binding.tilFinalPrice.setError(null);

        long finalPrice;
        try {
            finalPrice = Long.parseLong(priceStr);
        } catch (NumberFormatException e) {
            binding.tilFinalPrice.setError("Chi phí không hợp lệ");
            return;
        }

        int months = 3;
        int checkedRadioId = binding.rgWarrantyMonths.getCheckedRadioButtonId();
        if (checkedRadioId == R.id.rb1Month) {
            months = 1;
        } else if (checkedRadioId == R.id.rb3Months) {
            months = 3;
        } else if (checkedRadioId == R.id.rb6Months) {
            months = 6;
        } else if (checkedRadioId == R.id.rb12Months) {
            months = 12;
        }

        String terms = binding.etWarrantyTerms.getText() != null ? binding.etWarrantyTerms.getText().toString().trim() : "";

        // Dừng tracking GPS ngầm khi đã hoàn tất
        TrackingForegroundService.stopTracking(this);

        setLoading(true);

        final int selectedMonths = months;
        final long selectedPrice = finalPrice;
        final String selectedTerms = terms;

        if (afterPhotoUri != null) {
            try {
                File tempFile = new File(getCacheDir(), "after_repair_" + System.currentTimeMillis() + ".jpg");
                MediaCompressor.compressImageToFile(this, afterPhotoUri, tempFile, 1280, 720, 80);
                CloudinaryUploader.uploadFile(tempFile, new CloudinaryUploader.Callback() {
                    @Override
                    public void onSuccess(String secureUrl, String publicId) {
                        saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, secureUrl);
                    }

                    @Override
                    public void onProgress(long bytes, long totalBytes) {
                    }

                    @Override
                    public void onError(String error) {
                        saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, "");
                    }
                });
            } catch (Exception e) {
                saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, "");
            }
        } else {
            saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, "");
        }
    }

    private void saveCompletionToFirestore(long finalPrice, int months, String terms, String photoUrl) {
        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(currentJob.getMaYeuCau())
                .update(
                        "trangThai", Constants.STATUS_CHO_NGHIEM_THU,
                        "giaCuoiCung", finalPrice,
                        "soThangBaoHanh", months,
                        "dieuKhoanBaoHanh", terms,
                        "danhSachAnhSauSua", photoUrl.isEmpty() ? Collections.emptyList() : Collections.singletonList(photoUrl),
                        "ngayCapNhat", System.currentTimeMillis()
                )
                .addOnSuccessListener(aVoid -> {
                    setLoading(false);
                    Toast.makeText(ActiveJobProgressActivity.this, "Đã gửi nghiệm thu tới khách hàng!", Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(ActiveJobProgressActivity.this, "Gửi nghiệm thu thất bại: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setLoading(boolean isLoading) {
        binding.progressComplete.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnCompleteRepair.setEnabled(!isLoading);
        binding.btnCompleteRepair.setText(isLoading ? "" : "HOÀN TẤT & GỬI NGHIỆM THU");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
