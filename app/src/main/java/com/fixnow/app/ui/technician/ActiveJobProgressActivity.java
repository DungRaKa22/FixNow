package com.fixnow.app.ui.technician;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityActiveJobProgressBinding;
import com.fixnow.app.service.TrackingForegroundService;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.ActiveJobProgressViewModel;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.UiMotionHelper;

import java.io.File;
import java.io.IOException;

public class ActiveJobProgressActivity extends AppCompatActivity {

    public static final String EXTRA_JOB = "job";
    private static final String KEY_PENDING_CAMERA_URI = "key_pending_camera_uri";
    private static final String KEY_AFTER_PHOTO_URI = "key_after_photo_uri";
    private static final String KEY_TRACKING_STARTED = "key_tracking_started";

    private ActivityActiveJobProgressBinding binding;
    private ActiveJobProgressViewModel viewModel;
    private YeuCauSuaChua currentJob;

    private Uri afterPhotoUri;
    private Uri pendingCameraUri;
    private boolean hasStartedTracking = false;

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
                    FixNowToast.showWarning(this, R.string.perm_camera_denied);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityActiveJobProgressBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        currentJob = (YeuCauSuaChua) getIntent().getSerializableExtra(EXTRA_JOB);
        if (currentJob == null) {
            FixNowToast.showError(this, R.string.tech_active_job_missing);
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
            hasStartedTracking = savedInstanceState.getBoolean(KEY_TRACKING_STARTED, false);
        }

        viewModel = new ViewModelProvider(this).get(ActiveJobProgressViewModel.class);

        initViews(savedInstanceState == null);
        if (afterPhotoUri != null) {
            applyAfterRepairPhoto(afterPhotoUri);
        }
        observeViewModel();
        viewModel.initJobStatus(currentJob.getTrangThai());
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
        outState.putBoolean(KEY_TRACKING_STARTED, hasStartedTracking);
    }

    private void initViews(boolean prefillPrice) {
        binding.toolbarActiveJob.setNavigationOnClickListener(v -> {
            finish();
            UiMotionHelper.applyBackTransition(this);
        });

        UiMotionHelper.attachPressScale(binding.btnCallCustomer);
        UiMotionHelper.attachPressScale(binding.btnStartRepair);
        UiMotionHelper.attachPressScale(binding.btnCompleteRepair);

        binding.tvJobId.setText("Mã đơn: #" + currentJob.getMaYeuCau());
        binding.tvCustomerName.setText("Khách hàng: " + (currentJob.getTenKhachHang() != null ? currentJob.getTenKhachHang() : "Khách hàng"));
        binding.tvCustomerAddress.setText("Địa chỉ: " + (currentJob.getDiaChiText() != null ? currentJob.getDiaChiText() : "---"));
        binding.tvAgreedPrice.setText("Giá đã thỏa thuận: " + RepairRepository.formatVnd(currentJob.getGiaThoaThuan()));

        if (prefillPrice && currentJob.getGiaThoaThuan() > 0) {
            binding.etFinalPrice.setText(String.valueOf(currentJob.getGiaThoaThuan()));
        }

        binding.btnCallCustomer.setOnClickListener(v -> dialCustomer());
        binding.btnCaptureAfterPhoto.setOnClickListener(v -> requestCameraOrCapture());
        binding.btnPickAfterGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        binding.btnStartRepair.setOnClickListener(v -> viewModel.startRepair(currentJob.getMaYeuCau()));
        binding.btnCompleteRepair.setOnClickListener(v -> submitCompletion());
    }

    private void observeViewModel() {
        viewModel.getJobStatus().observe(this, status -> {
            if (Constants.STATUS_DA_CHOT.equals(status)) {
                if (!hasStartedTracking && LocationHelper.hasLocationPermission(this)) {
                    try {
                        TrackingForegroundService.startTracking(
                                this,
                                currentJob.getMaYeuCau(),
                                currentJob.getMaThoDuocChon()
                        );
                        hasStartedTracking = true;
                    } catch (Exception ignored) {
                    }
                }
                binding.btnStartRepair.setVisibility(View.VISIBLE);
                binding.btnStartRepair.setEnabled(!Boolean.TRUE.equals(viewModel.getIsStartingRepair().getValue()));
            } else if (Constants.STATUS_DANG_SUA.equals(status)
                    || Constants.STATUS_CHO_NGHIEM_THU.equals(status)) {
                binding.btnStartRepair.setVisibility(View.GONE);
            }
        });

        viewModel.getIsStartingRepair().observe(this, starting -> {
            if (binding.btnStartRepair.getVisibility() == View.VISIBLE) {
                binding.btnStartRepair.setEnabled(!Boolean.TRUE.equals(starting));
            }
        });

        viewModel.getIsCompleting().observe(this, completing ->
                setLoading(Boolean.TRUE.equals(completing))
        );

        viewModel.getFinalPriceError().observe(this, error ->
                binding.tilFinalPrice.setError(error)
        );

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                if (message.contains("thành công") || message.contains("Đã chuyển") || message.contains("Đã gửi")) {
                    FixNowToast.showSuccess(this, message);
                } else if (message.contains("vui lòng") || message.contains("chụp")) {
                    FixNowToast.showWarning(this, message);
                } else {
                    FixNowToast.showError(this, message);
                }
                viewModel.clearToastMessage();
            }
        });

        viewModel.getCompletionSuccess().observe(this, success -> {
            if (Boolean.TRUE.equals(success)) {
                try {
                    TrackingForegroundService.stopTracking(this);
                } catch (Exception ignored) {
                }
                viewModel.clearCompletionSuccess();
                finish();
                UiMotionHelper.applyBackTransition(this);
            }
        });
    }

    private void dialCustomer() {
        String phone = currentJob.getSoDienThoaiKhach();
        if (phone == null || phone.trim().isEmpty()) {
            FixNowToast.showWarning(this, R.string.tech_active_no_phone);
            return;
        }
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim()));
        try {
            startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            FixNowToast.showError(this, R.string.tech_active_no_dialer);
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
            FixNowToast.showWarning(this, R.string.tech_active_camera_fallback);
        }
    }

    private void applyAfterRepairPhoto(Uri uri) {
        afterPhotoUri = uri;
        binding.ivAfterPhoto.setImageURI(uri);
        binding.ivAfterPhoto.setVisibility(View.VISIBLE);
        binding.layoutPhotoPlaceholder.setVisibility(View.GONE);
    }

    private void submitCompletion() {
        String priceStr = binding.etFinalPrice.getText() != null
                ? binding.etFinalPrice.getText().toString().trim()
                : "";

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

        viewModel.completeRepair(
                this,
                currentJob.getMaYeuCau(),
                priceStr,
                months,
                terms,
                afterPhotoUri
        );
    }

    private void setLoading(boolean isLoading) {
        binding.progressComplete.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnCompleteRepair.setEnabled(!isLoading);
        binding.btnCompleteRepair.setText(isLoading ? "" : "HOÀN TẤT & GỬI NGHIỆM THU");
    }
}
