package com.fixnow.app.ui.technician;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.remote.media.MediaCompressor;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityActiveJobProgressBinding;
import com.fixnow.app.service.TrackingForegroundService;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ActiveJobProgressActivity extends AppCompatActivity {

    public static final String EXTRA_JOB = "job";
    private static final String KEY_PENDING_CAMERA_URI = "key_pending_camera_uri";
    private static final String KEY_AFTER_PHOTO_URI = "key_after_photo_uri";

    private ActivityActiveJobProgressBinding binding;
    private YeuCauSuaChua currentJob;
    private FirebaseFirestore firestore;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Uri afterPhotoUri;
    private Uri pendingCameraUri;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    applyAfterRepairPhoto(uri);
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                    applyAfterRepairPhoto(pendingCameraUri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (Boolean.TRUE.equals(isGranted)) {
                    launchCameraCapture();
                } else {
                    Toast.makeText(this, R.string.perm_camera_denied, Toast.LENGTH_LONG).show();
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

        if (savedInstanceState != null) {
            String savedPendingUri = savedInstanceState.getString(KEY_PENDING_CAMERA_URI);
            if (savedPendingUri != null && !savedPendingUri.isEmpty()) {
                pendingCameraUri = Uri.parse(savedPendingUri);
            }
            String savedAfterUri = savedInstanceState.getString(KEY_AFTER_PHOTO_URI);
            if (savedAfterUri != null && !savedAfterUri.isEmpty()) {
                afterPhotoUri = Uri.parse(savedAfterUri);
            }
        }

        initViews();
        if (afterPhotoUri != null) {
            applyAfterRepairPhoto(afterPhotoUri);
        }
        handleInitialStatus();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingCameraUri != null) {
            outState.putString(KEY_PENDING_CAMERA_URI, pendingCameraUri.toString());
        }
        if (afterPhotoUri != null) {
            outState.putString(KEY_AFTER_PHOTO_URI, afterPhotoUri.toString());
        }
    }

    private void initViews() {
        binding.toolbarActiveJob.setNavigationOnClickListener(v -> finish());

        binding.tvJobId.setText("Mã đơn: #" + currentJob.getMaYeuCau());
        binding.tvCustomerName.setText("Khách hàng: " + (currentJob.getTenKhachHang() != null ? currentJob.getTenKhachHang() : "Khách hàng"));
        binding.tvCustomerAddress.setText("Địa chỉ: " + (currentJob.getDiaChiText() != null ? currentJob.getDiaChiText() : "---"));
        binding.tvAgreedPrice.setText("Giá đã thỏa thuận: " + RepairRepository.formatVnd(currentJob.getGiaThoaThuan()));

        if (currentJob.getGiaThoaThuan() > 0) {
            binding.etFinalPrice.setText(String.valueOf(currentJob.getGiaThoaThuan()));
        }

        binding.btnCallCustomer.setOnClickListener(v -> dialCustomer());
        binding.btnCaptureAfterPhoto.setOnClickListener(v -> requestCameraOrCapture());
        binding.btnPickAfterGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        binding.btnStartRepair.setOnClickListener(v -> startRepair());
        binding.btnCompleteRepair.setOnClickListener(v -> submitCompletion());
    }

    private void dialCustomer() {
        String phone = currentJob.getSoDienThoaiKhach();
        if (phone == null || phone.trim().isEmpty()) {
            Toast.makeText(this, "Chưa có số điện thoại khách hàng", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim()));
        try {
            startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Thiết bị không hỗ trợ ứng dụng gọi điện", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestCameraOrCapture() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCameraCapture();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCameraCapture() {
        try {
            File photoFile = File.createTempFile("after_repair_cam_", ".jpg", getCacheDir());
            pendingCameraUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );
            takePictureLauncher.launch(pendingCameraUri);
        } catch (IOException | IllegalArgumentException e) {
            Toast.makeText(this, "Không thể mở Camera, bạn có thể chọn ảnh từ Thư viện", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyAfterRepairPhoto(Uri uri) {
        afterPhotoUri = uri;
        binding.ivAfterPhoto.setImageURI(uri);
        binding.ivAfterPhoto.setVisibility(View.VISIBLE);
        binding.layoutPhotoPlaceholder.setVisibility(View.GONE);
    }

    private void handleInitialStatus() {
        String status = currentJob.getTrangThai();
        String techId = AuthRepository.getInstance().getCurrentUserId();

        if (Constants.STATUS_DA_CHOT.equals(status)) {
            if (LocationHelper.hasLocationPermission(this)) {
                try {
                    TrackingForegroundService.startTracking(this, currentJob.getMaYeuCau(), techId);
                } catch (Exception ignored) {
                }
            }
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
                    if (isFinishing() || isDestroyed()) return;
                    currentJob.setTrangThai(Constants.STATUS_DANG_SUA);
                    Toast.makeText(ActiveJobProgressActivity.this, "Đã cập nhật: Đang tiến hành sửa chữa", Toast.LENGTH_SHORT).show();
                    binding.btnStartRepair.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    binding.btnStartRepair.setEnabled(true);
                    Toast.makeText(ActiveJobProgressActivity.this, "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void submitCompletion() {
        String priceStr = binding.etFinalPrice.getText() != null
                ? binding.etFinalPrice.getText().toString().trim()
                : "";
        if (priceStr.isEmpty()) {
            binding.tilFinalPrice.setError("Vui lòng nhập chi phí cuối cùng");
            return;
        }

        long finalPrice;
        try {
            finalPrice = Long.parseLong(priceStr.replace(".", "").replace(",", ""));
            if (finalPrice <= 0) {
                binding.tilFinalPrice.setError("Chi phí phải lớn hơn 0");
                return;
            }
        } catch (NumberFormatException e) {
            binding.tilFinalPrice.setError("Chi phí không hợp lệ");
            return;
        }
        binding.tilFinalPrice.setError(null);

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

        String terms = binding.etWarrantyTerms.getText() != null
                ? binding.etWarrantyTerms.getText().toString().trim()
                : "";

        try {
            TrackingForegroundService.stopTracking(this);
        } catch (Exception ignored) {
        }

        setLoading(true);

        final int selectedMonths = months;
        final long selectedPrice = finalPrice;
        final String selectedTerms = terms;
        final Uri photoToUpload = afterPhotoUri;

        if (photoToUpload != null) {
            executor.execute(() -> {
                try {
                    File tempFile = File.createTempFile("after_repair_", ".jpg", getCacheDir());
                    MediaCompressor.compressImageToFile(
                            ActiveJobProgressActivity.this,
                            photoToUpload,
                            tempFile,
                            1280,
                            720,
                            80
                    );
                    CloudinaryUploader.uploadFile(tempFile, new CloudinaryUploader.Callback() {
                        @Override
                        public void onSuccess(String secureUrl, String publicId) {
                            runOnUiThread(() -> saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, secureUrl));
                        }

                        @Override
                        public void onProgress(long bytes, long totalBytes) {
                        }

                        @Override
                        public void onError(String error) {
                            runOnUiThread(() -> saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, ""));
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, ""));
                }
            });
        } else {
            saveCompletionToFirestore(selectedPrice, selectedMonths, selectedTerms, "");
        }
    }

    private void saveCompletionToFirestore(long finalPrice, int months, String terms, String photoUrl) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String safePhotoUrl = photoUrl != null ? photoUrl : "";
        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(currentJob.getMaYeuCau())
                .update(
                        "trangThai", Constants.STATUS_CHO_NGHIEM_THU,
                        "giaCuoiCung", finalPrice,
                        "soThangBaoHanh", months,
                        "dieuKhoanBaoHanh", terms,
                        "danhSachAnhSauSua", safePhotoUrl.isEmpty() ? Collections.emptyList() : Collections.singletonList(safePhotoUrl),
                        "ngayCapNhat", System.currentTimeMillis()
                )
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    Toast.makeText(ActiveJobProgressActivity.this, "Đã gửi nghiệm thu tới khách hàng!", Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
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
