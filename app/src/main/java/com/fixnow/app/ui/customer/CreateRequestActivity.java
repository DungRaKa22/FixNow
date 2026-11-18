package com.fixnow.app.ui.customer;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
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
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CreateRequestActivity extends AppCompatActivity {

    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_ADDRESS = "extra_address";
    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LNG = "extra_lng";

    private static final String KEY_PENDING_CAMERA_URI = "pending_camera_uri";

    private ActivityCreateRequestBinding binding;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private AiProviderManager aiProviderManager;
    private RepairRepository repairRepository;
    private AuthRepository authRepository;

    private Uri selectedImageUri;
    private Uri pendingCameraImageUri;
    private String base64Image;
    private KetQuaChanDoanAi currentAiResult;
    private String preselectedCategory;
    private NguoiDung currentUserProfile;

    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;
    private boolean hasExplicitExtraCoords = false;

    private ObjectAnimator scanPulseAnimator;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && !isFinishing() && !isDestroyed()) {
                    handleImageSelected(uri);
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraImageUri != null && !isFinishing() && !isDestroyed()) {
                    handleImageSelected(pendingCameraImageUri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (Boolean.TRUE.equals(isGranted)) {
                    launchCameraCapture();
                } else {
                    Toast.makeText(this, R.string.perm_camera_denied, Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String[]> runtimePermissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (!hasExplicitExtraCoords) {
                    if (LocationHelper.hasLocationPermission(this)) {
                        loadDeviceLocation();
                    } else if (result.containsKey(Manifest.permission.ACCESS_FINE_LOCATION)
                            || result.containsKey(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                        Toast.makeText(this, R.string.perm_location_denied, Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCreateRequestBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            pendingCameraImageUri = savedInstanceState.getParcelable(KEY_PENDING_CAMERA_URI);
        }

        aiProviderManager = AiProviderManager.getInstance();
        repairRepository = RepairRepository.getInstance();
        authRepository = AuthRepository.getInstance();

        readIntentExtras();
        setupListeners();
        preloadUserProfile();
        requestLocationAndNotificationPermissions();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingCameraImageUri != null) {
            outState.putParcelable(KEY_PENDING_CAMERA_URI, pendingCameraImageUri);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        FixBotFeedbackHelper.stopPulseAnimation(scanPulseAnimator, binding.ivMascotScanningBanner);
        scanPulseAnimator = null;
    }

    private void readIntentExtras() {
        Intent intent = getIntent();
        preselectedCategory = intent.getStringExtra(EXTRA_CATEGORY);
        if (preselectedCategory != null && !preselectedCategory.trim().isEmpty()) {
            binding.tvSelectedCategoryBadge.setText("Danh mục: " + formatCategoryLabel(preselectedCategory));
            binding.tvSelectedCategoryBadge.setVisibility(View.VISIBLE);
        } else {
            binding.tvSelectedCategoryBadge.setVisibility(View.GONE);
        }

        String extraAddress = intent.getStringExtra(EXTRA_ADDRESS);
        if (extraAddress != null && !extraAddress.trim().isEmpty()) {
            binding.etAddress.setText(extraAddress.trim());
        }

        double extraLat = intent.getDoubleExtra(EXTRA_LAT, 0.0);
        double extraLng = intent.getDoubleExtra(EXTRA_LNG, 0.0);
        if (intent.hasExtra(EXTRA_LAT) && intent.hasExtra(EXTRA_LNG) && extraLat != 0.0 && extraLng != 0.0) {
            this.currentLat = extraLat;
            this.currentLng = extraLng;
            this.hasExplicitExtraCoords = true;
        }
    }

    private void setupListeners() {
        binding.toolbarCreateRequest.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        binding.btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        binding.btnCapturePhoto.setOnClickListener(v -> handleCapturePhotoClicked());

        binding.btnAiDiagnose.setOnClickListener(v -> performAiDiagnosis());
        binding.btnSubmitRequest.setOnClickListener(v -> performSubmitRequest());
    }

    private void preloadUserProfile() {
        if (authRepository.getCurrentUserId() == null) {
            return;
        }
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (!isFinishing() && !isDestroyed()) {
                    currentUserProfile = user;
                }
            }

            @Override
            public void onError(Exception exception) {
                // Fallback an toàn khi gửi đơn
            }
        });
    }

    private void requestLocationAndNotificationPermissions() {
        List<String> permissionsToRequest = new ArrayList<>();

        if (!hasExplicitExtraCoords) {
            if (LocationHelper.hasLocationPermission(this)) {
                loadDeviceLocation();
            } else {
                permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION);
                permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }

        if (!permissionsToRequest.isEmpty()) {
            runtimePermissionsLauncher.launch(permissionsToRequest.toArray(new String[0]));
        }
    }

    private void loadDeviceLocation() {
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            this.currentLat = latitude;
            this.currentLng = longitude;
        });
    }

    private void handleCapturePhotoClicked() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCameraCapture();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCameraCapture() {
        try {
            File photoFile = File.createTempFile("fixnow_cam_", ".jpg", getCacheDir());
            pendingCameraImageUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );
            takePictureLauncher.launch(pendingCameraImageUri);
        } catch (IOException | IllegalArgumentException e) {
            Toast.makeText(this, "Không thể mở Camera, vui lòng chọn ảnh từ Thư viện", Toast.LENGTH_LONG).show();
        }
    }

    private void handleImageSelected(Uri uri) {
        this.selectedImageUri = uri;
        this.base64Image = null;
        binding.ivPreview.setImageURI(uri);
        binding.cardPreviewWrapper.setVisibility(View.VISIBLE);
        binding.layoutPlaceholder.setVisibility(View.GONE);

        // Nén ảnh sang Base64 trong background thread cho AI
        executor.execute(() -> {
            try {
                String encoded = MediaCompressor.compressImageToBase64(
                        CreateRequestActivity.this,
                        uri,
                        MediaCompressor.DEFAULT_MAX_WIDTH,
                        MediaCompressor.DEFAULT_MAX_HEIGHT,
                        MediaCompressor.DEFAULT_JPEG_QUALITY
                );
                if (!isFinishing() && !isDestroyed()) {
                    base64Image = encoded;
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
    }

    private void performAiDiagnosis() {
        String description = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim()
                : "";

        if (base64Image == null && selectedImageUri == null && description.isEmpty()) {
            Toast.makeText(this, "Vui lòng chụp ảnh sự cố hoặc nhập mô tả để AI chẩn đoán", Toast.LENGTH_SHORT).show();
            return;
        }

        setAiLoading(true);

        if (base64Image == null && selectedImageUri != null) {
            // Đảm bảo ảnh vừa chọn được nén xong trước khi gửi AI
            executor.execute(() -> {
                try {
                    String encoded = MediaCompressor.compressImageToBase64(
                            CreateRequestActivity.this,
                            selectedImageUri,
                            MediaCompressor.DEFAULT_MAX_WIDTH,
                            MediaCompressor.DEFAULT_MAX_HEIGHT,
                            MediaCompressor.DEFAULT_JPEG_QUALITY
                    );
                    base64Image = encoded;
                } catch (IOException e) {
                    e.printStackTrace();
                }
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        invokeAiDiagnosticService(description);
                    }
                });
            });
        } else {
            invokeAiDiagnosticService(description);
        }
    }

    private void invokeAiDiagnosticService(String description) {
        aiProviderManager.diagnoseIssue(base64Image, description, new AiDiagnosticService.Callback() {
            @Override
            public void onSuccess(KetQuaChanDoanAi result) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setAiLoading(false);
                    displayAiResult(result);
                });
            }

            @Override
            public void onError(Exception error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setAiLoading(false);
                    String msg = error != null && error.getMessage() != null ? error.getMessage() : "Không thể phân tích";
                    Toast.makeText(CreateRequestActivity.this, "AI gặp lỗi: " + msg, Toast.LENGTH_LONG).show();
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
        }
        binding.tilDescription.setError(null);

        String address = binding.etAddress.getText() != null
                ? binding.etAddress.getText().toString().trim()
                : "";
        if (address.isEmpty()) {
            binding.tilAddress.setError("Vui lòng nhập địa chỉ sửa chữa");
            return;
        }
        binding.tilAddress.setError(null);

        setSubmitLoading(true);

        if (selectedImageUri != null) {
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
                            runOnUiThread(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    resolveProfileAndCreateRequest(description, address, secureUrl);
                                }
                            });
                        }

                        @Override
                        public void onProgress(long bytes, long totalBytes) {
                        }

                        @Override
                        public void onError(String error) {
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                Toast.makeText(CreateRequestActivity.this, "Tải ảnh không thành công, tiếp tục đăng đơn...", Toast.LENGTH_SHORT).show();
                                resolveProfileAndCreateRequest(description, address, "");
                            });
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            resolveProfileAndCreateRequest(description, address, "");
                        }
                    });
                }
            });
        } else {
            resolveProfileAndCreateRequest(description, address, "");
        }
    }

    private void resolveProfileAndCreateRequest(String description, String address, String imageUrl) {
        if (currentUserProfile != null) {
            createFirestoreRequest(currentUserProfile, description, address, imageUrl);
            return;
        }

        if (authRepository.getCurrentUserId() == null) {
            createFirestoreRequest(null, description, address, imageUrl);
            return;
        }

        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                currentUserProfile = user;
                createFirestoreRequest(user, description, address, imageUrl);
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                createFirestoreRequest(null, description, address, imageUrl);
            }
        });
    }

    private void createFirestoreRequest(NguoiDung user, String description, String address, String imageUrl) {
        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMoTaSuCo(description);
        req.setDiaChiText(address);
        req.setViDo(currentLat);
        req.setKinhDo(currentLng);

        if (imageUrl != null && !imageUrl.isEmpty()) {
            req.setDanhSachAnh(Collections.singletonList(imageUrl));
        }

        String aiCategory = currentAiResult != null && currentAiResult.getCategoryCode() != null
                ? currentAiResult.getCategoryCode().trim()
                : "";
        if (currentAiResult != null) {
            req.setChanDoanAi(currentAiResult);
        }
        if (!aiCategory.isEmpty()) {
            req.setChuyenMon(aiCategory);
        } else if (preselectedCategory != null && !preselectedCategory.trim().isEmpty()) {
            req.setChuyenMon(preselectedCategory);
        } else {
            req.setChuyenMon(Constants.CAT_GIA_DUNG);
        }

        String uid = authRepository.getCurrentUserId() != null ? authRepository.getCurrentUserId() : "guest_user";
        String customerName = (user != null && user.getHoTen() != null && !user.getHoTen().trim().isEmpty())
                ? user.getHoTen().trim()
                : "Khách hàng FixNow";
        String customerPhone = (user != null && user.getSoDienThoai() != null && !user.getSoDienThoai().trim().isEmpty())
                ? user.getSoDienThoai().trim()
                : "";

        RepairRepository.prepareRequestForSubmission(req, uid, customerName, customerPhone);

        repairRepository.createRepairRequest(req, new RepairRepository.Callback<String>() {
            @Override
            public void onSuccess(String requestId) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSubmitLoading(false);
                Toast.makeText(CreateRequestActivity.this, "Đăng yêu cầu thành công! Đang phát sóng tìm thợ...", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(CreateRequestActivity.this, RequestTrackingActivity.class);
                intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, requestId);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSubmitLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Đăng đơn thất bại";
                Toast.makeText(CreateRequestActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String formatCategoryLabel(String categoryCode) {
        if (Constants.CAT_DIEN.equals(categoryCode)) return getString(R.string.skill_dien);
        if (Constants.CAT_NUOC.equals(categoryCode)) return getString(R.string.skill_nuoc);
        if (Constants.CAT_DIEU_HOA.equals(categoryCode)) return getString(R.string.skill_dieu_hoa);
        if (Constants.CAT_MAY_TINH.equals(categoryCode)) return getString(R.string.skill_may_tinh);
        if (Constants.CAT_GIA_DUNG.equals(categoryCode)) return getString(R.string.skill_gia_dung);
        return categoryCode;
    }

    private void setAiLoading(boolean isLoading) {
        binding.progressAi.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnAiDiagnose.setEnabled(!isLoading);
        binding.btnAiDiagnose.setText(isLoading ? "" : "Chẩn đoán bằng AI (Vision AI)");

        if (isLoading) {
            binding.layoutAiScanningBanner.setVisibility(View.VISIBLE);
            FixBotFeedbackHelper.stopPulseAnimation(scanPulseAnimator, binding.ivMascotScanningBanner);
            scanPulseAnimator = FixBotFeedbackHelper.startPulseAnimation(binding.ivMascotScanningBanner);
        } else {
            FixBotFeedbackHelper.stopPulseAnimation(scanPulseAnimator, binding.ivMascotScanningBanner);
            scanPulseAnimator = null;
            binding.layoutAiScanningBanner.setVisibility(View.GONE);
        }
    }

    private void setSubmitLoading(boolean isLoading) {
        binding.progressBarSubmit.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnSubmitRequest.setEnabled(!isLoading);
        binding.btnSubmitRequest.setText(isLoading ? "" : getString(R.string.cta_find_technician_5km));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
