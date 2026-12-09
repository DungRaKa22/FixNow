package com.fixnow.app.ui.customer;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.data.remote.media.CloudinaryUploader;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityCreateRequestBinding;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.common.MapPickerActivity;
import com.fixnow.app.ui.viewmodel.CreateRequestViewModel;
import com.fixnow.app.utils.AddressGeocoderHelper;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.chip.Chip;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CreateRequestActivity extends AppCompatActivity {

    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_ADDRESS = "extra_address";
    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LNG = "extra_lng";
    public static final String EXTRA_PREFILL_DESCRIPTION = "extra_prefill_description";

    private static final String KEY_PENDING_CAMERA_URI = "pending_camera_uri";
    private static final String KEY_SELECTED_IMAGE_URI = "selected_image_uri";
    private static final String KEY_PENDING_CAMERA_VIDEO_URI = "pending_camera_video_uri";
    private static final String KEY_SELECTED_VIDEO_URI = "selected_video_uri";
    private static final String KEY_CURRENT_LAT = "current_lat";
    private static final String KEY_CURRENT_LNG = "current_lng";
    private static final String KEY_HAS_EXPLICIT_COORDS = "has_explicit_coords";
    private static final String KEY_HAS_EXPLICIT_ADDRESS = "has_explicit_address";
    private static final String KEY_HAS_RESOLVED_COORDS = "has_resolved_coords";
    private static final int MAX_VIDEO_DURATION_SECONDS = 15;

    private ActivityCreateRequestBinding binding;
    private CreateRequestViewModel viewModel;

    private Uri selectedImageUri;
    private Uri pendingCameraImageUri;
    private Uri selectedVideoUri;
    private Uri pendingCameraVideoUri;
    private String preselectedCategory;

    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;
    private boolean hasExplicitExtraCoords = false;
    private boolean hasExplicitExtraAddress = false;
    private boolean hasResolvedRealCoords = false;
    private boolean pendingFillAddressFromGps = false;

    private ObjectAnimator scanPulseAnimator;
    private ObjectAnimator laserScanAnimator;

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
                    FixNowToast.showWarning(this, R.string.perm_camera_denied);
                }
            });

    private final ActivityResultLauncher<String> pickVideoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && !isFinishing() && !isDestroyed()) {
                    handleVideoSelected(uri);
                }
            });

    private final ActivityResultLauncher<Intent> recordVideoLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || isFinishing() || isDestroyed()) {
                    return;
                }
                Uri capturedUri = null;
                if (pendingCameraVideoUri != null && resolveUriFileSize(pendingCameraVideoUri) > 0) {
                    capturedUri = pendingCameraVideoUri;
                } else if (result.getData() != null && result.getData().getData() != null) {
                    capturedUri = result.getData().getData();
                } else if (pendingCameraVideoUri != null) {
                    capturedUri = pendingCameraVideoUri;
                }
                if (capturedUri != null) {
                    handleVideoSelected(capturedUri);
                }
            });

    private final ActivityResultLauncher<String> videoCameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (Boolean.TRUE.equals(isGranted)) {
                    launchVideoCapture();
                } else {
                    FixNowToast.showWarning(this, R.string.perm_camera_denied);
                }
            });

    private final ActivityResultLauncher<String[]> runtimePermissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (LocationHelper.hasLocationPermission(this)) {
                    if (pendingFillAddressFromGps || !hasExplicitExtraCoords) {
                        loadDeviceLocation(pendingFillAddressFromGps);
                        pendingFillAddressFromGps = false;
                    }
                } else if (result.containsKey(Manifest.permission.ACCESS_FINE_LOCATION)
                        || result.containsKey(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                    pendingFillAddressFromGps = false;
                    FixNowToast.showWarning(this, R.string.perm_location_denied);
                }
            });

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null
                        || isFinishing() || isDestroyed()) {
                    return;
                }
                Intent data = result.getData();
                String pickedAddr = data.getStringExtra(MapPickerActivity.RESULT_ADDRESS);
                double pickedLat = data.getDoubleExtra(MapPickerActivity.RESULT_LAT, 0.0);
                double pickedLng = data.getDoubleExtra(MapPickerActivity.RESULT_LNG, 0.0);
                if (MapPickerActivity.isValidCoords(pickedLat, pickedLng)) {
                    currentLat = pickedLat;
                    currentLng = pickedLng;
                    hasExplicitExtraCoords = true;
                    hasResolvedRealCoords = true;
                }
                if (pickedAddr != null && !pickedAddr.trim().isEmpty()) {
                    String trimmed = pickedAddr.trim();
                    hasExplicitExtraAddress = true;
                    binding.etAddress.setText(trimmed);
                    binding.etAddress.setSelection(trimmed.length());
                    binding.tilAddress.setError(null);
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
                pendingCameraVideoUri = savedInstanceState.getParcelable(KEY_PENDING_CAMERA_VIDEO_URI, Uri.class);
                selectedVideoUri = savedInstanceState.getParcelable(KEY_SELECTED_VIDEO_URI, Uri.class);
            } else {
                pendingCameraImageUri = savedInstanceState.getParcelable(KEY_PENDING_CAMERA_URI);
                selectedImageUri = savedInstanceState.getParcelable(KEY_SELECTED_IMAGE_URI);
                pendingCameraVideoUri = savedInstanceState.getParcelable(KEY_PENDING_CAMERA_VIDEO_URI);
                selectedVideoUri = savedInstanceState.getParcelable(KEY_SELECTED_VIDEO_URI);
            }
            if (selectedImageUri != null) {
                showSelectedImagePreview(selectedImageUri);
            }
            if (selectedVideoUri != null) {
                showSelectedVideoState(resolveUriFileSize(selectedVideoUri));
            }
            if (savedInstanceState.containsKey(KEY_CURRENT_LAT)
                    && savedInstanceState.containsKey(KEY_CURRENT_LNG)) {
                currentLat = savedInstanceState.getDouble(KEY_CURRENT_LAT, currentLat);
                currentLng = savedInstanceState.getDouble(KEY_CURRENT_LNG, currentLng);
            }
            hasExplicitExtraCoords = savedInstanceState.getBoolean(KEY_HAS_EXPLICIT_COORDS, false);
            hasExplicitExtraAddress = savedInstanceState.getBoolean(KEY_HAS_EXPLICIT_ADDRESS, false);
            hasResolvedRealCoords = savedInstanceState.getBoolean(KEY_HAS_RESOLVED_COORDS, false);
        }

        readIntentExtras(savedInstanceState == null);
        populateQuickIssueChips(preselectedCategory);
        updateCreateStepIndicator(1);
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
        if (pendingCameraVideoUri != null) {
            outState.putParcelable(KEY_PENDING_CAMERA_VIDEO_URI, pendingCameraVideoUri);
        }
        if (selectedVideoUri != null) {
            outState.putParcelable(KEY_SELECTED_VIDEO_URI, selectedVideoUri);
        }
        outState.putDouble(KEY_CURRENT_LAT, currentLat);
        outState.putDouble(KEY_CURRENT_LNG, currentLng);
        outState.putBoolean(KEY_HAS_EXPLICIT_COORDS, hasExplicitExtraCoords);
        outState.putBoolean(KEY_HAS_EXPLICIT_ADDRESS, hasExplicitExtraAddress);
        outState.putBoolean(KEY_HAS_RESOLVED_COORDS, hasResolvedRealCoords);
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
        stopAiAnimations();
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
        if (extraAddress != null && !extraAddress.trim().isEmpty()) {
            hasExplicitExtraAddress = true;
            if (isFirstCreation) {
                binding.etAddress.setText(extraAddress.trim());
            }
        }

        String prefillDescription = intent.getStringExtra(EXTRA_PREFILL_DESCRIPTION);
        if (isFirstCreation && prefillDescription != null && !prefillDescription.trim().isEmpty()) {
            binding.etDescription.setText(prefillDescription.trim());
        }

        double extraLat = intent.getDoubleExtra(EXTRA_LAT, 0.0);
        double extraLng = intent.getDoubleExtra(EXTRA_LNG, 0.0);
        if (isFirstCreation && intent.hasExtra(EXTRA_LAT) && intent.hasExtra(EXTRA_LNG)
                && extraLat != 0.0 && extraLng != 0.0) {
            this.currentLat = extraLat;
            this.currentLng = extraLng;
            this.hasExplicitExtraCoords = true;
            this.hasResolvedRealCoords = true;
        }
    }

    private void populateQuickIssueChips(@Nullable String categoryCode) {
        binding.chipGroupQuickIssues.removeAllViews();
        String[] suggestions = getQuickIssueSuggestions(categoryCode);
        for (String issueText : suggestions) {
            Chip chip = new Chip(this);
            chip.setText(issueText);
            chip.setCheckable(false);
            chip.setClickable(true);
            chip.setEnsureMinTouchTargetSize(false);
            chip.setTextSize(12f);
            chip.setChipBackgroundColorResource(R.color.surface_container_low);
            chip.setChipStrokeColorResource(R.color.outline_variant);
            chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
            chip.setTextColor(ContextCompat.getColor(this, R.color.on_surface));
            chip.setOnClickListener(v -> appendQuickIssueToDescription(issueText));
            UiMotionHelper.attachPressScale(chip);
            binding.chipGroupQuickIssues.addView(chip);
        }
    }

    private String[] getQuickIssueSuggestions(@Nullable String categoryCode) {
        if (Constants.CAT_DIEN.equals(categoryCode)) {
            return new String[]{"Nhảy aptomat", "Mất điện ổ cắm", "Chập dây điện", "Hỏng đèn / công tắc"};
        }
        if (Constants.CAT_NUOC.equals(categoryCode)) {
            return new String[]{"Rò rỉ ống nước", "Tắc bồn rửa", "Hỏng vòi nước", "Máy bơm không lên"};
        }
        if (Constants.CAT_DIEU_HOA.equals(categoryCode)) {
            return new String[]{"Không mát", "Chảy nước", "Kêu to bất thường", "Báo lỗi không chạy"};
        }
        if (Constants.CAT_MAY_TINH.equals(categoryCode)) {
            return new String[]{"Không lên nguồn", "Màn hình xanh", "Chậm / treo máy", "Lỗi Wi-Fi"};
        }
        if (Constants.CAT_GIA_DUNG.equals(categoryCode)) {
            return new String[]{"Máy giặt không vắt", "Tủ lạnh không đông", "Bếp từ báo lỗi", "Bình nóng lạnh hỏng"};
        }
        return new String[]{"Nhảy aptomat", "Rò rỉ ống nước", "Điều hòa không mát", "Thiết bị kêu to"};
    }

    private void appendQuickIssueToDescription(String snippet) {
        String current = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim()
                : "";
        String updated;
        if (current.isEmpty()) {
            updated = snippet;
        } else if (current.toLowerCase(Locale.getDefault()).contains(snippet.toLowerCase(Locale.getDefault()))) {
            return;
        } else {
            updated = current + ", " + snippet;
        }
        binding.etDescription.setText(updated);
        binding.etDescription.setSelection(updated.length());
        binding.tilDescription.setError(null);
    }

    private void updateCreateStepIndicator(int activeStep) {
        styleCreateStep(binding.tvCreateStep1Circle, binding.tvCreateStep1Label, "1", activeStep > 1, activeStep == 1);
        styleCreateStep(binding.tvCreateStep2Circle, binding.tvCreateStep2Label, "2", activeStep > 2, activeStep == 2);
        styleCreateStep(binding.tvCreateStep3Circle, binding.tvCreateStep3Label, "3", activeStep > 3, activeStep == 3);

        binding.viewCreateStepLine1.setBackgroundColor(ContextCompat.getColor(
                this, activeStep >= 2 ? R.color.tertiary_container : R.color.outline_variant));
        binding.viewCreateStepLine2.setBackgroundColor(ContextCompat.getColor(
                this, activeStep >= 3 ? R.color.tertiary_container : R.color.outline_variant));
    }

    private void styleCreateStep(TextView circle, TextView label, String stepNum, boolean isDone, boolean isActive) {
        if (isDone) {
            circle.setBackgroundResource(R.drawable.bg_customer_step_done);
            circle.setText("✓");
            circle.setTextColor(ContextCompat.getColor(this, R.color.on_tertiary_container));
            label.setTextColor(ContextCompat.getColor(this, R.color.pill_success_fg));
            label.setTypeface(null, Typeface.BOLD);
        } else if (isActive) {
            circle.setBackgroundResource(R.drawable.bg_stepper_circle_active);
            circle.setText(stepNum);
            circle.setTextColor(ContextCompat.getColor(this, R.color.on_primary));
            label.setTextColor(ContextCompat.getColor(this, R.color.primary));
            label.setTypeface(null, Typeface.BOLD);
        } else {
            circle.setBackgroundResource(R.drawable.bg_stepper_circle_inactive);
            circle.setText(stepNum);
            circle.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            label.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            label.setTypeface(null, Typeface.NORMAL);
        }
    }

    private void setupListeners() {
        binding.toolbarCreateRequest.setNavigationOnClickListener(v -> {
            getOnBackPressedDispatcher().onBackPressed();
            UiMotionHelper.applyBackTransition(this);
        });

        binding.btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        binding.btnCapturePhoto.setOnClickListener(v -> handleCapturePhotoClicked());

        binding.btnRecordVideo.setOnClickListener(v -> handleRecordVideoClicked());
        binding.btnPickVideo.setOnClickListener(v -> pickVideoLauncher.launch("video/*"));
        binding.btnRemoveVideo.setOnClickListener(v -> clearSelectedVideo());

        binding.btnAiDiagnose.setOnClickListener(v -> performAiDiagnosis());
        binding.btnSubmitRequest.setOnClickListener(v -> performSubmitRequest());
        binding.tilAddress.setEndIconOnClickListener(v -> handleUseGpsForAddressClicked());
        binding.btnCreateUseGps.setOnClickListener(v -> handleUseGpsForAddressClicked());
        binding.btnCreatePickMap.setOnClickListener(v -> openMapPickerForAddress());

        UiMotionHelper.attachPressScale(binding.btnCapturePhoto);
        UiMotionHelper.attachPressScale(binding.btnPickGallery);
        UiMotionHelper.attachPressScale(binding.btnRecordVideo);
        UiMotionHelper.attachPressScale(binding.btnPickVideo);
        UiMotionHelper.attachPressScale(binding.btnCreateUseGps);
        UiMotionHelper.attachPressScale(binding.btnCreatePickMap);
        UiMotionHelper.attachPressScale(binding.btnAiDiagnose);
        UiMotionHelper.attachPressScale(binding.btnSubmitRequest);
    }

    private void observeViewModel() {
        viewModel.getUserProfile().observe(this, user -> {
            if (user == null) {
                return;
            }
            if (!hasExplicitExtraAddress) {
                String currentText = binding.etAddress.getText() != null
                        ? binding.etAddress.getText().toString().trim()
                        : "";
                if (currentText.isEmpty() && user.getDiaChiGoc() != null && !user.getDiaChiGoc().trim().isEmpty()) {
                    binding.etAddress.setText(user.getDiaChiGoc().trim());
                }
            }
            if (!hasExplicitExtraCoords && user.hasValidBaseCoordinates()) {
                this.currentLat = user.getViDo();
                this.currentLng = user.getKinhDo();
                this.hasResolvedRealCoords = true;
            }
        });

        viewModel.getIsAiScanning().observe(this, isScanning ->
                setAiLoading(Boolean.TRUE.equals(isScanning)));

        viewModel.getAiResult().observe(this, result -> {
            if (result != null) {
                displayAiResult(result);
                updateCreateStepIndicator(3);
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
                UiMotionHelper.applyForwardTransition(this);
                finish();
            }
        });

        viewModel.getDescriptionError().observe(this, error ->
                binding.tilDescription.setError(error));

        viewModel.getAddressError().observe(this, error ->
                binding.tilAddress.setError(error));

        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                String lower = msg.toLowerCase(Locale.getDefault());
                if (lower.contains("lỗi") || lower.contains("không thể") || lower.contains("thất bại") || lower.contains("quá lâu")) {
                    FixNowToast.showError(CreateRequestActivity.this, msg);
                } else if (lower.contains("vui lòng") || lower.contains("chưa")) {
                    FixNowToast.showWarning(CreateRequestActivity.this, msg);
                } else {
                    FixNowToast.showInfo(CreateRequestActivity.this, msg);
                }
                viewModel.clearToastMessage();
            }
        });
    }

    private void requestLocationAndNotificationPermissions() {
        List<String> permissionsToRequest = new ArrayList<>();

        if (!hasExplicitExtraCoords) {
            if (LocationHelper.hasLocationPermission(this)) {
                loadDeviceLocation(false);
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

    private void openMapPickerForAddress() {
        String currentText = binding.etAddress.getText() != null
                ? binding.etAddress.getText().toString().trim()
                : "";
        double initLat = hasResolvedRealCoords ? currentLat : 0.0;
        double initLng = hasResolvedRealCoords ? currentLng : 0.0;
        Intent intent = MapPickerActivity.createIntent(this, initLat, initLng, currentText);
        intent.putExtra(MapPickerActivity.EXTRA_TITLE, "Chấm vị trí sửa chữa");
        mapPickerLauncher.launch(intent);
        UiMotionHelper.applyForwardTransition(this);
    }

    private void handleUseGpsForAddressClicked() {
        if (LocationHelper.hasLocationPermission(this)) {
            loadDeviceLocation(true);
        } else {
            pendingFillAddressFromGps = true;
            runtimePermissionsLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void loadDeviceLocation(boolean fillAddressText) {
        if (fillAddressText) {
            FixNowToast.showInfo(this, R.string.base_address_fetching_gps);
        }
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            this.currentLat = latitude;
            this.currentLng = longitude;
            if (!isFallback) {
                this.hasResolvedRealCoords = true;
            }
            if (fillAddressText || (!hasExplicitExtraAddress
                    && (binding.etAddress.getText() == null || binding.etAddress.getText().toString().trim().isEmpty())
                    && !isFallback)) {
                AddressGeocoderHelper.reverseGeocode(this, latitude, longitude, result -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    binding.etAddress.setText(result.addressText);
                    binding.etAddress.setSelection(result.addressText.length());
                    binding.tilAddress.setError(null);
                });
            }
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
            FixNowToast.showError(this, R.string.create_camera_open_error);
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

    private void handleRecordVideoClicked() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchVideoCapture();
        } else {
            videoCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchVideoCapture() {
        try {
            File videoFile = File.createTempFile("fixnow_vid_", ".mp4", getCacheDir());
            pendingCameraVideoUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    videoFile
            );
            Intent intent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, MAX_VIDEO_DURATION_SECONDS);
            intent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 0);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraVideoUri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            recordVideoLauncher.launch(intent);
        } catch (ActivityNotFoundException | IOException | IllegalArgumentException | SecurityException e) {
            FixNowToast.showError(this, R.string.video_open_camera_error);
        }
    }

    private void handleVideoSelected(Uri uri) {
        long sizeBytes = resolveUriFileSize(uri);
        if (!CloudinaryUploader.isVideoSizeAllowed(sizeBytes)) {
            FixNowToast.showWarning(this, R.string.video_too_large_error);
            return;
        }
        this.selectedVideoUri = uri;
        showSelectedVideoState(sizeBytes);
    }

    private void showSelectedVideoState(long sizeBytes) {
        if (sizeBytes > 0) {
            String sizeLabel = String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0));
            binding.tvSelectedVideoStatus.setText(getString(R.string.video_attached_status, sizeLabel));
        } else {
            binding.tvSelectedVideoStatus.setText(R.string.video_attached_status_unknown);
        }
        binding.layoutSelectedVideoRow.setVisibility(View.VISIBLE);
    }

    private void clearSelectedVideo() {
        selectedVideoUri = null;
        binding.layoutSelectedVideoRow.setVisibility(View.GONE);
    }

    private long resolveUriFileSize(Uri uri) {
        if (uri == null) {
            return -1L;
        }
        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.SIZE},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    long size = cursor.getLong(sizeIndex);
                    if (size > 0) {
                        return size;
                    }
                }
            }
        } catch (Exception ignored) {
            // Fall through to AssetFileDescriptor fallback
        }
        try (AssetFileDescriptor afd = getContentResolver().openAssetFileDescriptor(uri, "r")) {
            if (afd != null && afd.getLength() > 0) {
                return afd.getLength();
            }
        } catch (Exception ignored) {
            // Ignore unreadable file descriptor
        }
        return -1L;
    }

    private void performAiDiagnosis() {
        String description = binding.etDescription.getText() != null
                ? binding.etDescription.getText().toString().trim()
                : "";
        updateCreateStepIndicator(2);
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
                preselectedCategory,
                selectedVideoUri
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
            updateCreateStepIndicator(2);
            binding.layoutAiScanningBanner.setVisibility(View.VISIBLE);
            FixBotFeedbackHelper.stopPulseAnimation(scanPulseAnimator, binding.ivMascotScanningBanner);
            scanPulseAnimator = FixBotFeedbackHelper.startPulseAnimation(binding.ivMascotScanningBanner);

            if (binding.cardPreviewWrapper.getVisibility() == View.VISIBLE) {
                binding.viewLaserScanScrim.setVisibility(View.VISIBLE);
                UiMotionHelper.stopLaserScanAnimation(laserScanAnimator, binding.viewLaserScanLine);
                laserScanAnimator = UiMotionHelper.startLaserScanAnimation(
                        binding.viewLaserScanLine, binding.cardPreviewWrapper);
            }
        } else {
            stopAiAnimations();
            binding.layoutAiScanningBanner.setVisibility(View.GONE);
            if (viewModel.getAiResult().getValue() != null) {
                updateCreateStepIndicator(3);
            }
        }
    }

    private void stopAiAnimations() {
        FixBotFeedbackHelper.stopPulseAnimation(scanPulseAnimator, binding.ivMascotScanningBanner);
        scanPulseAnimator = null;
        UiMotionHelper.stopLaserScanAnimation(laserScanAnimator, binding.viewLaserScanLine);
        laserScanAnimator = null;
        if (binding != null) {
            binding.viewLaserScanScrim.setVisibility(View.GONE);
        }
    }

    private void setSubmitLoading(boolean isLoading) {
        binding.progressBarSubmit.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnSubmitRequest.setEnabled(!isLoading);
        binding.btnSubmitRequest.setText(isLoading ? "" : getString(R.string.cta_find_technician_5km));
        if (isLoading) {
            updateCreateStepIndicator(3);
        }
    }
}
