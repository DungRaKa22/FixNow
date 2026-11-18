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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityTechnicianMainBinding;
import com.fixnow.app.ui.auth.LoginActivity;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class TechnicianMainActivity extends AppCompatActivity {

    private ActivityTechnicianMainBinding binding;
    private GeoTechnicianRepository geoRepo;
    private AuthRepository authRepo;

    private NearbyJobAdapter adapter;
    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;

    private NguoiDung currentTech;
    private ListenerRegistration activeJobListener;
    private YeuCauSuaChua currentActiveJob;
    private ObjectAnimator radarAnimator;
    private boolean isUpdatingSwitchProgrammatically = false;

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

        geoRepo = GeoTechnicianRepository.getInstance();
        authRepo = AuthRepository.getInstance();

        setupUI();
        setupMapWithCurrentCoordinates();
        requestNeededRuntimePermissions();
        loadTechnicianProfile();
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
            if (currentTech == null || currentTech.getUid() == null) {
                Toast.makeText(this, "Đang tải hồ sơ thợ, vui lòng thử lại", Toast.LENGTH_SHORT).show();
                setSwitchCheckedSilently(!isChecked);
                return;
            }

            geoRepo.updateTechnicianOnlineStatus(
                    currentTech.getUid(),
                    isChecked,
                    currentLat,
                    currentLng,
                    new GeoTechnicianRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            if (isFinishing() || isDestroyed()) return;
                            currentTech.setTrangThaiTrucTuyen(isChecked);
                            Toast.makeText(
                                    TechnicianMainActivity.this,
                                    isChecked ? "Đang trực tuyến nhận đơn" : "Đã chuyển ngoại tuyến",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }

                        @Override
                        public void onError(Exception exception) {
                            if (isFinishing() || isDestroyed()) return;
                            setSwitchCheckedSilently(!isChecked);
                            Toast.makeText(
                                    TechnicianMainActivity.this,
                                    "Cập nhật trạng thái thất bại",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }
            );
        });

        binding.btnLogout.setOnClickListener(v -> showLogoutConfirmDialog());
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
                    authRepo.logout();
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
            scanNearbyJobs();
        });
    }

    private void loadTechnicianProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (isFinishing() || isDestroyed()) return;
                currentTech = user;
                String fullName = user != null && user.getHoTen() != null && !user.getHoTen().trim().isEmpty()
                        ? user.getHoTen().trim()
                        : "Thợ Sửa Chữa";
                binding.tvTechName.setText(fullName);
                binding.tvTechAvatarInitials.setText(computeInitials(fullName));

                double rating = (user != null && user.getDiemDanhGia() > 0) ? user.getDiemDanhGia() : 5.0;
                int completed = user != null ? user.getSoDonHoanThanh() : 0;
                binding.tvTechStats.setText(String.format(Locale.getDefault(), "%.1f • %d đơn", rating, completed));

                if (user != null) {
                    setSwitchCheckedSilently(user.isTrangThaiTrucTuyen());
                }

                if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                    startListeningToActiveAssignedJob();
                }
                scanNearbyJobs();
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                scanNearbyJobs();
            }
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

    private void scanNearbyJobs() {
        binding.progressRadar.setVisibility(View.VISIBLE);
        List<String> skills = currentTech != null ? currentTech.getKyNang() : Collections.emptyList();

        geoRepo.getNearbyRequests(currentLat, currentLng, skills, new GeoTechnicianRepository.Callback<List<YeuCauSuaChua>>() {
            @Override
            public void onSuccess(List<YeuCauSuaChua> jobs) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressRadar.setVisibility(View.GONE);
                setupMapWithCurrentCoordinates();

                if (jobs == null || jobs.isEmpty()) {
                    binding.layoutNoJobs.setVisibility(View.VISIBLE);
                    binding.rvNearbyJobs.setVisibility(View.GONE);
                    binding.tvRadarStatus.setText("Radar 5km: Chưa có đơn mới");
                    binding.tvFloatingRadarBanner.setText("Radar 5km: Chưa phát hiện đơn mới quanh bạn");
                    startRadarPulse();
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
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressRadar.setVisibility(View.GONE);
                binding.tvRadarStatus.setText("Lỗi quét radar: " + exception.getMessage());
                binding.tvFloatingRadarBanner.setText("Radar 5km: Tạm gián đoạn kết nối");
            }
        });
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

    private void startListeningToActiveAssignedJob() {
        if (currentTech == null || currentTech.getUid() == null) {
            return;
        }
        RepairRepository.safeRemoveListener(activeJobListener);
        activeJobListener = FirebaseFirestore.getInstance()
                .collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("maThoDuocChon", currentTech.getUid())
                .whereIn("trangThai", Arrays.asList(Constants.STATUS_DA_CHOT, Constants.STATUS_DANG_SUA))
                .limit(1)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || isFinishing() || isDestroyed()) return;
                    if (snapshots != null && !snapshots.isEmpty()) {
                        YeuCauSuaChua job = snapshots.getDocuments().get(0).toObject(YeuCauSuaChua.class);
                        if (job != null) {
                            currentActiveJob = job;
                            binding.cardActiveJob.setVisibility(View.VISIBLE);
                            binding.tvActiveJobDesc.setText("Đơn #" + job.getMaYeuCau() + ": " +
                                    (job.getTenKhachHang() != null ? job.getTenKhachHang() : "Khách hàng") +
                                    " (" + (job.getDiaChiText() != null ? job.getDiaChiText() : "") + ")");
                            binding.btnViewActiveJob.setOnClickListener(v -> {
                                Intent intent = new Intent(TechnicianMainActivity.this, ActiveJobProgressActivity.class);
                                intent.putExtra(ActiveJobProgressActivity.EXTRA_JOB, currentActiveJob);
                                startActivity(intent);
                            });
                            return;
                        }
                    }
                    binding.cardActiveJob.setVisibility(View.GONE);
                });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (currentTech != null) {
            startListeningToActiveAssignedJob();
        }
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
        scanNearbyJobs();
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
        RepairRepository.safeRemoveListener(activeJobListener);
        activeJobListener = null;
        stopRadarPulse();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        RepairRepository.safeRemoveListener(activeJobListener);
        activeJobListener = null;
        stopRadarPulse();
        if (binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onDetach();
        }
    }
}
