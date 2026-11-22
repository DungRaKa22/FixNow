package com.fixnow.app.ui.technician;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.databinding.ActivityTechnicianMainBinding;
import com.fixnow.app.ui.auth.LoginActivity;
import com.fixnow.app.ui.profile.ProfileActivity;
import com.fixnow.app.ui.viewmodel.TechnicianMainViewModel;
import com.fixnow.app.utils.AlertFeedbackHelper;
import com.fixnow.app.utils.AlertTransitionDetector;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TechnicianMainActivity extends AppCompatActivity {

    private ActivityTechnicianMainBinding binding;
    private TechnicianMainViewModel viewModel;

    private NearbyJobAdapter adapter;
    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;

    private ObjectAnimator radarAnimator;
    private boolean isUpdatingSwitchProgrammatically = false;
    private final AlertTransitionDetector alertTransitionDetector = new AlertTransitionDetector();
    private AlertFeedbackHelper alertFeedbackHelper;
    private boolean skipInitialPlaceholderNearbyJobs = true;

    private final ActivityResultLauncher<Intent> profileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && !isFinishing() && !isDestroyed()) {
                    viewModel.reloadTechnicianProfile();
                }
            });

    private final ActivityResultLauncher<String[]> permissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (!LocationHelper.hasLocationPermission(this)) {
                    Toast.makeText(this, R.string.perm_location_denied, Toast.LENGTH_SHORT).show();
                }
                refreshCurrentLocationAndMap();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTechnicianMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        alertFeedbackHelper = new AlertFeedbackHelper(this);
        viewModel = new ViewModelProvider(this).get(TechnicianMainViewModel.class);

        setupUI();
        observeViewModel();
        setupMapWithCurrentCoordinates();
        requestNeededRuntimePermissions();
        viewModel.loadTechnicianProfile();
    }

    private void setupUI() {
        adapter = new NearbyJobAdapter(currentLat, currentLng, (job, distanceKm) -> {
            Intent intent = new Intent(TechnicianMainActivity.this, JobDetailQuoteActivity.class);
            intent.putExtra("job", job);
            intent.putExtra("distanceKm", distanceKm);
            startActivity(intent);
        });

        binding.rvNearbyJobs.setLayoutManager(new LinearLayoutManager(this));
        binding.rvNearbyJobs.setAdapter(adapter);

        updateOnlinePillVisual(binding.switchOnline.isChecked());

        binding.switchOnline.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitchProgrammatically) {
                return;
            }
            updateOnlinePillVisual(isChecked);
            viewModel.updateOnlineStatus(isChecked, currentLat, currentLng);
        });

        binding.cardTechAvatar.setOnClickListener(v ->
                profileLauncher.launch(new Intent(TechnicianMainActivity.this, ProfileActivity.class)));
        binding.btnTechHistory.setOnClickListener(v ->
                startActivity(new Intent(TechnicianMainActivity.this, TechnicianHistoryActivity.class)));
        binding.layoutTechInfo.setOnClickListener(v ->
                startActivity(new Intent(TechnicianMainActivity.this, TechnicianHistoryActivity.class)));
        binding.btnLogout.setOnClickListener(v -> showLogoutConfirmDialog());
    }

    private void observeViewModel() {
        viewModel.getTechnicianProfile().observe(this, user -> {
            String fullName = user != null && user.getHoTen() != null && !user.getHoTen().trim().isEmpty()
                    ? user.getHoTen().trim()
                    : "Thợ Sửa Chữa";
            binding.tvTechName.setText(fullName);
            binding.tvTechAvatarInitials.setText(computeInitials(fullName));

            String avatarUrl = (user != null && user.getAnhDaiDien() != null) ? user.getAnhDaiDien().trim() : "";
            if (avatarUrl.startsWith("https://") || avatarUrl.startsWith("http://")) {
                binding.ivTechAvatar.setVisibility(View.VISIBLE);
                binding.tvTechAvatarInitials.setVisibility(View.GONE);
                Glide.with(this).load(avatarUrl).circleCrop().into(binding.ivTechAvatar);
            } else {
                binding.ivTechAvatar.setVisibility(View.GONE);
                binding.tvTechAvatarInitials.setVisibility(View.VISIBLE);
            }

            double rating = (user != null && user.getDiemDanhGia() > 0) ? user.getDiemDanhGia() : 5.0;
            int completed = user != null ? user.getSoDonHoanThanh() : 0;
            binding.tvTechStats.setText(String.format(Locale.getDefault(), "%.1f • %d đơn", rating, completed));

            if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                viewModel.scanNearbyJobs(currentLat, currentLng);
            }
        });

        viewModel.getOnlineStatusResult().observe(this, isOnline -> {
            if (isOnline != null) {
                setSwitchCheckedSilently(isOnline);
            }
        });

        viewModel.getIsScanningRadar().observe(this, isScanning ->
                binding.progressRadar.setVisibility(Boolean.TRUE.equals(isScanning) ? View.VISIBLE : View.GONE)
        );

        viewModel.getNearbyJobs().observe(this, this::renderNearbyJobs);

        viewModel.getRadarError().observe(this, error -> {
            if (error != null) {
                binding.tvRadarStatus.setText("Lỗi quét radar: " + error);
                binding.tvFloatingRadarBanner.setText("Radar 5km: Tạm gián đoạn kết nối");
            }
        });

        viewModel.getActiveAssignedJob().observe(this, this::renderActiveAssignedJob);

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                viewModel.clearToastMessage();
            }
        });
    }

    private void setSwitchCheckedSilently(boolean checked) {
        isUpdatingSwitchProgrammatically = true;
        binding.switchOnline.setChecked(checked);
        updateOnlinePillVisual(checked);
        isUpdatingSwitchProgrammatically = false;
    }

    private void updateOnlinePillVisual(boolean isOnline) {
        if (isOnline) {
            binding.layoutOnlinePill.setBackgroundResource(R.drawable.bg_pill_success);
            binding.switchOnline.setText("Trực tuyến");
            binding.switchOnline.setTextColor(ContextCompat.getColor(this, R.color.pill_success_fg));
        } else {
            binding.layoutOnlinePill.setBackgroundResource(R.drawable.bg_pill_primary_tonal);
            binding.switchOnline.setText("Tạm nghỉ");
            binding.switchOnline.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void showLogoutConfirmDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.action_logout, (dialog, which) -> {
                    viewModel.logout();
                    Intent intent = new Intent(TechnicianMainActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void requestNeededRuntimePermissions() {
        List<String> permissionsToRequest = new ArrayList<>();
        if (!LocationHelper.hasLocationPermission(this)) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION);
            permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS);
        }

        if (permissionsToRequest.isEmpty()) {
            refreshCurrentLocationAndMap();
        } else {
            permissionsLauncher.launch(permissionsToRequest.toArray(new String[0]));
        }
    }

    private void setupMapWithCurrentCoordinates() {
        OsmMapHelper.clearOverlays(binding.mapViewTechnician);
        OsmMapHelper.setupMapView(binding.mapViewTechnician, currentLat, currentLng, 14.5);
        OsmMapHelper.addRadiusCircle(
                binding.mapViewTechnician,
                currentLat,
                currentLng,
                Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0
        );
        OsmMapHelper.addMarker(binding.mapViewTechnician, currentLat, currentLng, "Vị trí của bạn", "Thợ FixNow");
    }

    private void refreshCurrentLocationAndMap() {
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            this.currentLat = latitude;
            this.currentLng = longitude;
            setupMapWithCurrentCoordinates();
            viewModel.scanNearbyJobs(currentLat, currentLng);
        });
    }

    private String computeInitials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "TH";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        String first = parts[0].substring(0, 1);
        String last = parts[parts.length - 1].substring(0, 1);
        return (first + last).toUpperCase(Locale.ROOT);
    }

    private void renderNearbyJobs(@Nullable List<YeuCauSuaChua> jobs) {
        setupMapWithCurrentCoordinates();

        if (jobs == null || jobs.isEmpty()) {
            binding.layoutNoJobs.setVisibility(View.VISIBLE);
            binding.rvNearbyJobs.setVisibility(View.GONE);
            if (viewModel.getRadarError().getValue() == null) {
                binding.tvRadarStatus.setText("Radar 5km: Chưa có đơn mới");
                binding.tvFloatingRadarBanner.setText("Radar 5km: Chưa phát hiện đơn mới quanh bạn");
            }
            if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                startRadarPulse();
            }
        } else {
            stopRadarPulse();
            binding.layoutNoJobs.setVisibility(View.GONE);
            binding.rvNearbyJobs.setVisibility(View.VISIBLE);
            binding.tvRadarStatus.setText("Radar 5km: Phát hiện " + jobs.size() + " yêu cầu");
            binding.tvFloatingRadarBanner.setText("Phát hiện " + jobs.size() + " yêu cầu sửa chữa trong bán kính 5km");
            adapter.updateJobs(jobs, currentLat, currentLng);

            for (YeuCauSuaChua j : jobs) {
                if (j.getViDo() != 0 && j.getKinhDo() != 0) {
                    OsmMapHelper.addMarker(
                            binding.mapViewTechnician,
                            j.getViDo(),
                            j.getKinhDo(),
                            "[" + (j.getChuyenMon() != null ? j.getChuyenMon() : "") + "] "
                                    + (j.getDiaChiText() != null ? j.getDiaChiText() : ""),
                            j.getMoTaSuCo()
                    );
                }
            }
        }

        if (skipInitialPlaceholderNearbyJobs) {
            skipInitialPlaceholderNearbyJobs = false;
            if (jobs == null || jobs.isEmpty()) {
                return;
            }
        }
        if (alertTransitionDetector.onNearbyJobsUpdated(extractJobIds(jobs))
                && alertFeedbackHelper != null) {
            alertFeedbackHelper.playQuoteAlert();
        }
    }

    private List<String> extractJobIds(@Nullable List<YeuCauSuaChua> jobs) {
        List<String> jobIds = new ArrayList<>();
        if (jobs != null) {
            for (YeuCauSuaChua job : jobs) {
                if (job != null && job.getMaYeuCau() != null) {
                    jobIds.add(job.getMaYeuCau());
                }
            }
        }
        return jobIds;
    }

    private void startRadarPulse() {
        if (radarAnimator == null && binding.layoutNoJobs.getVisibility() == View.VISIBLE) {
            radarAnimator = FixBotFeedbackHelper.startPulseAnimation(binding.ivMascotRadar);
        }
    }

    private void stopRadarPulse() {
        FixBotFeedbackHelper.stopPulseAnimation(radarAnimator, binding.ivMascotRadar);
        radarAnimator = null;
    }

    private void renderActiveAssignedJob(@Nullable YeuCauSuaChua job) {
        String jobId = job != null ? job.getMaYeuCau() : null;
        String status = job != null ? job.getTrangThai() : null;
        if (alertTransitionDetector.onActiveJobUpdated(jobId, status)
                && alertFeedbackHelper != null) {
            alertFeedbackHelper.playSuccessAlert();
        }

        if (job != null) {
            binding.cardActiveJob.setVisibility(View.VISIBLE);
            binding.tvActiveJobDesc.setText("Đơn #" + job.getMaYeuCau() + ": " +
                    (job.getTenKhachHang() != null ? job.getTenKhachHang() : "Khách hàng") +
                    " (" + (job.getDiaChiText() != null ? job.getDiaChiText() : "") + ")");
            binding.btnViewActiveJob.setOnClickListener(v -> {
                Intent intent = new Intent(TechnicianMainActivity.this, ActiveJobProgressActivity.class);
                intent.putExtra(ActiveJobProgressActivity.EXTRA_JOB, job);
                startActivity(intent);
            });
        } else {
            binding.cardActiveJob.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        viewModel.startListeningActiveAssignedJob();
        if (binding.layoutNoJobs.getVisibility() == View.VISIBLE) {
            startRadarPulse();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onResume();
        }
        viewModel.scanNearbyJobs(currentLat, currentLng);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onPause();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        viewModel.stopListeningActiveAssignedJob();
        stopRadarPulse();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (alertFeedbackHelper != null) {
            alertFeedbackHelper.release();
            alertFeedbackHelper = null;
        }
        stopRadarPulse();
        if (binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onDetach();
        }
    }
}
