package com.fixnow.app.ui.customer;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.remote.ai.AiDiagnosticService;
import com.fixnow.app.data.remote.ai.AiProviderManager;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.remote.media.MediaCompressor;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityCreateRequestBinding;
import com.fixnow.app.utils.Constants;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CreateRequestActivity extends AppCompatActivity {

    public static final String EXTRA_CATEGORY = "extra_category";

    private ActivityCreateRequestBinding binding;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private AiProviderManager aiProviderManager;
    private RepairRepository repairRepository;
    private AuthRepository authRepository;

    private Uri selectedImageUri;
    private String base64Image;
    private KetQuaChanDoanAi currentAiResult;
    private String preselectedCategory;

    // Default location (Xuân Thủy, Cầu Giấy, Hà Nội)
    private static final double DEFAULT_LAT = 21.036237;
    private static final double DEFAULT_LNG = 105.790583;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    handleImageSelected(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCreateRequestBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        aiProviderManager = AiProviderManager.getInstance();
        repairRepository = RepairRepository.getInstance();
        authRepository = AuthRepository.getInstance();

        preselectedCategory = getIntent().getStringExtra(EXTRA_CATEGORY);

        setupListeners();
    }

    private void setupListeners() {
        binding.btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        binding.btnCapturePhoto.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        binding.btnAiDiagnose.setOnClickListener(v -> performAiDiagnosis());
        binding.btnSubmitRequest.setOnClickListener(v -> performSubmitRequest());
    }

    private void handleImageSelected(Uri uri) {
        this.selectedImageUri = uri;
        binding.ivPreview.setImageURI(uri);
        binding.ivPreview.setVisibility(View.VISIBLE);
        binding.layoutPlaceholder.setVisibility(View.GONE);

        // Nén ảnh sang Base64 trong background thread cho AI
        executor.execute(() -> {
            try {
                base64Image = MediaCompressor.compressImageToBase64(
                        CreateRequestActivity.this,
                        uri,
                        MediaCompressor.DEFAULT_MAX_WIDTH,
                        MediaCompressor.DEFAULT_MAX_HEIGHT,
                        MediaCompressor.DEFAULT_JPEG_QUALITY
                );
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
    }

    private void performAiDiagnosis() {
        String description = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim()
                : "";

        if (base64Image == null && description.isEmpty()) {
            Toast.makeText(this, "Vui lòng chụp ảnh sự cố hoặc nhập mô tả để AI chẩn đoán", Toast.LENGTH_SHORT).show();
            return;
        }

        setAiLoading(true);

        aiProviderManager.diagnoseIssue(base64Image, description, new AiDiagnosticService.Callback() {
            @Override
            public void onSuccess(KetQuaChanDoanAi result) {
                runOnUiThread(() -> {
                    setAiLoading(false);
                    displayAiResult(result);
                });
            }

            @Override
            public void onError(Exception error) {
                runOnUiThread(() -> {
                    setAiLoading(false);
                    Toast.makeText(CreateRequestActivity.this, "AI gặp lỗi: " + error.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void displayAiResult(KetQuaChanDoanAi result) {
        this.currentAiResult = result;
        binding.cardAiResult.setVisibility(View.VISIBLE);

        binding.tvAiDetectedIssue.setText(result.getDetectedIssue());
        binding.tvAiSeverity.setText("Mức độ: " + (result.getSeverity() != null ? result.getSeverity() : "TRUNG_BINH"));

        String priceRange = RepairRepository.formatVnd(result.getEstimatedMinPrice()) + " – " +
                RepairRepository.formatVnd(result.getEstimatedMaxPrice());
        binding.tvAiPriceRange.setText(priceRange);

        if (result.getPriceExplanation() != null && !result.getPriceExplanation().isEmpty()) {
            binding.tvAiPriceExplanation.setText(result.getPriceExplanation());
            binding.tvAiPriceExplanation.setVisibility(View.VISIBLE);
        } else {
            binding.tvAiPriceExplanation.setVisibility(View.GONE);
        }

        if (result.getSafetyAdvice() != null && !result.getSafetyAdvice().isEmpty()) {
            binding.tvAiSafetyAdvice.setText(result.getSafetyAdvice());
            binding.layoutSafetyAdvice.setVisibility(View.VISIBLE);
        } else {
            binding.layoutSafetyAdvice.setVisibility(View.GONE);
        }
    }

    private void performSubmitRequest() {
        String description = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim()
                : "";

        if (description.isEmpty()) {
            binding.tilDescription.setError("Vui lòng mô tả sự cố");
            return;
        } else {
            binding.tilDescription.setError(null);
        }

        String address = binding.etAddress.getText() != null
                ? binding.etAddress.getText().toString().trim()
                : "123 Xuân Thủy, Cầu Giấy, Hà Nội";

        setSubmitLoading(true);

        if (selectedImageUri != null) {
            // Nén ảnh sang tệp tạm và upload lên Cloudinary unsigned
            executor.execute(() -> {
                try {
                    File tempFile = File.createTempFile("fixnow_upload_", ".jpg", getCacheDir());
                    MediaCompressor.compressImageToFile(
                            CreateRequestActivity.this,
                            selectedImageUri,
                            tempFile,
                            MediaCompressor.DEFAULT_MAX_WIDTH,
                            MediaCompressor.DEFAULT_MAX_HEIGHT,
                            MediaCompressor.DEFAULT_JPEG_QUALITY
                    );

                    CloudinaryUploader.uploadFile(tempFile, new CloudinaryUploader.Callback() {
                        @Override
                        public void onSuccess(String secureUrl, String publicId) {
                            runOnUiThread(() -> createFirestoreRequest(description, address, secureUrl));
                        }

                        @Override
                        public void onProgress(long bytes, long totalBytes) {
                        }

                        @Override
                        public void onError(String error) {
                            runOnUiThread(() -> {
                                // Nếu upload ảnh gặp sự cố, vẫn cho phép gửi yêu cầu kèm cảnh báo
                                Toast.makeText(CreateRequestActivity.this, "Tải ảnh không thành công, tiếp tục đăng đơn...", Toast.LENGTH_SHORT).show();
                                createFirestoreRequest(description, address, "");
                            });
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> createFirestoreRequest(description, address, ""));
                }
            });
        } else {
            createFirestoreRequest(description, address, "");
        }
    }

    private void createFirestoreRequest(String description, String address, String imageUrl) {
        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMoTaSuCo(description);
        req.setDiaChiText(address);
        req.setViDo(DEFAULT_LAT);
        req.setKinhDo(DEFAULT_LNG);

        if (!imageUrl.isEmpty()) {
            req.setDanhSachAnh(Collections.singletonList(imageUrl));
        }

        if (currentAiResult != null) {
            req.setChanDoanAi(currentAiResult);
            req.setChuyenMon(currentAiResult.getCategoryCode());
        } else if (preselectedCategory != null) {
            req.setChuyenMon(preselectedCategory);
        } else {
            req.setChuyenMon(Constants.CAT_GIA_DUNG);
        }

        String uid = authRepository.getCurrentUserId() != null ? authRepository.getCurrentUserId() : "guest_user";
        RepairRepository.prepareRequestForSubmission(req, uid, "Khách hàng FixNow", "0901234567");

        repairRepository.createRepairRequest(req, new RepairRepository.Callback<String>() {
            @Override
            public void onSuccess(String requestId) {
                setSubmitLoading(false);
                Toast.makeText(CreateRequestActivity.this, "Đăng yêu cầu thành công! Đang phát sóng tìm thợ...", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(CreateRequestActivity.this, RequestTrackingActivity.class);
                intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, requestId);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(Exception exception) {
                setSubmitLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Đăng đơn thất bại";
                Toast.makeText(CreateRequestActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setAiLoading(boolean isLoading) {
        binding.progressAi.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnAiDiagnose.setEnabled(!isLoading);
        binding.btnAiDiagnose.setText(isLoading ? "" : "CHẨN ĐOÁN BẰNG AI (GEMINI 2.5 FLASH)");
    }

    private void setSubmitLoading(boolean isLoading) {
        binding.progressBarSubmit.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnSubmitRequest.setEnabled(!isLoading);
        binding.btnSubmitRequest.setText(isLoading ? "" : "ĐĂNG YÊU CẦU TÌM THỢ (BÁN KÍNH 5KM)");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
