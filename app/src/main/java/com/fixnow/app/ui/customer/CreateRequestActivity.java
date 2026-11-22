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
import androidx.lifecycle.ViewModelProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityCreateRequestBinding;
import com.fixnow.app.ui.viewmodel.CreateRequestViewModel;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CreateRequestActivity extends AppCompatActivity {

    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_ADDRESS = "extra_address";
    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LNG = "extra_lng";
    public static final String EXTRA_PREFILL_DESCRIPTION = "extra_prefill_description";

    private static final String KEY_PENDING_CAMERA_URI = "pending_camera_uri";
    private static final String KEY_SELECTED_IMAGE_URI = "selected_image_uri";

    private ActivityCreateRequestBinding binding;
    private CreateRequestViewModel viewModel;

    private Uri selectedImageUri;
    private Uri pendingCameraImageUri;
    private String preselectedCategory;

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

        viewModel = new ViewModelProvider(this).get(CreateRequestViewModel.class);

        if (savedInstanceState != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pendingCameraImageUri = savedInstanceState.getParcelable(KEY_PENDING_CAMERA_URI, Uri.class);
                selectedImageUri = savedInstanceState.getParcelable(KEY_SELECTED_IMAGE_URI, Uri.class);
            } else {
                pendingCameraImageUri = savedInstanceState.getParcelable(KEY_PENDING_CAMERA_URI);
                selectedImageUri = savedInstanceState.getParcelable(KEY_SELECTED_IMAGE_URI);
            }
            if (selectedImageUri != null) {
                showSelectedImagePreview(selectedImageUri);
            }
        }

        readIntentExtras(savedInstanceState == null);
        setupListeners();
        observeViewModel();
        viewModel.preloadUserProfile();
        requestLocationAndNotificationPermissions();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingCameraImageUri != null) {
            outState.putParcelable(KEY_PENDING_CAMERA_URI, pendingCameraImageUri);
        }
        if (selectedImageUri != null) {
            outState.putParcelable(KEY_SELECTED_IMAGE_URI, selectedImageUri);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (Boolean.TRUE.equals(viewModel.getIsAiScanning().getValue())) {
            setAiLoading(true);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        FixBotFeedbackHelper.stopPulseAnimation(scanPulseAnimator, binding.ivMascotScanningBanner);
        scanPulseAnimator = null;
    }

    private void readIntentExtras(boolean isFirstCreation) {
        Intent intent = getIntent();
        preselectedCategory = intent.getStringExtra(EXTRA_CATEGORY);
        if (preselectedCategory != null && !preselectedCategory.trim().isEmpty()) {
            binding.tvSelectedCategoryBadge.setText("Danh mục: " + formatCategoryLabel(preselectedCategory));
            binding.tvSelectedCategoryBadge.setVisibility(View.VISIBLE);
        } else {
            binding.tvSelectedCategoryBadge.setVisibility(View.GONE);
        }

        String extraAddress = intent.getStringExtra(EXTRA_ADDRESS);
        if (isFirstCreation && extraAddress != null && !extraAddress.trim().isEmpty()) {
            binding.etAddress.setText(extraAddress.trim());
        }

        String prefillDescription = intent.getStringExtra(EXTRA_PREFILL_DESCRIPTION);
        if (isFirstCreation && prefillDescription != null && !prefillDescription.trim().isEmpty()) {
            binding.etDescription.setText(prefillDescription.trim());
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

    private void observeViewModel() {
        viewModel.getIsAiScanning().observe(this, isScanning ->
                setAiLoading(Boolean.TRUE.equals(isScanning)));

        viewModel.getAiResult().observe(this, result -> {
            if (result != null) {
                displayAiResult(result);
            }
        });

        viewModel.getIsSubmitting().observe(this, isSubmitting ->
                setSubmitLoading(Boolean.TRUE.equals(isSubmitting)));

        viewModel.getCreatedRequestId().observe(this, requestId -> {
            if (requestId != null && !requestId.trim().isEmpty()) {
                viewModel.clearCreatedRequestId();
                Intent intent = new Intent(CreateRequestActivity.this, RequestTrackingActivity.class);
                intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, requestId);
                startActivity(intent);
                finish();
            }
        });

        viewModel.getDescriptionError().observe(this, error ->
                binding.tilDescription.setError(error));

        viewModel.getAddressError().observe(this, error ->
                binding.tilAddress.setError(error));

        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Toast.makeText(CreateRequestActivity.this, msg, Toast.LENGTH_LONG).show();
                viewModel.clearToastMessage();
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
        showSelectedImagePreview(uri);
        viewModel.processSelectedImage(this, uri);
    }

    private void showSelectedImagePreview(Uri uri) {
        binding.ivPreview.setImageURI(uri);
        binding.cardPreviewWrapper.setVisibility(View.VISIBLE);
        binding.layoutPlaceholder.setVisibility(View.GONE);
    }

    private void performAiDiagnosis() {
        String description = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim()
                : "";
        viewModel.diagnoseIssue(this, selectedImageUri, description);
    }

    private void displayAiResult(KetQuaChanDoanAi result) {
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
        String address = binding.etAddress.getText() != null
                ? binding.etAddress.getText().toString().trim()
                : "";

        viewModel.submitRequest(
                this,
                selectedImageUri,
                description,
                address,
                currentLat,
                currentLng,
                preselectedCategory
        );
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
}
