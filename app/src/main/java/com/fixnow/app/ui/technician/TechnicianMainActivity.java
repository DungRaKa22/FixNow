package com.fixnow.app.ui.technician;

import android.Manifest;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.databinding.ActivityTechnicianMainBinding;
import com.fixnow.app.ui.common.BaseAddressDialogHelper;
import com.fixnow.app.ui.common.FixNowBanner;
import com.fixnow.app.ui.common.FixNowNotificationHelper;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.common.MapPickerActivity;
import com.fixnow.app.ui.common.NotificationCenterBottomSheet;
import com.fixnow.app.ui.common.NotificationInboxStore;
import com.fixnow.app.ui.profile.ProfileActivity;
import com.fixnow.app.ui.viewmodel.TechnicianMainViewModel;
import com.fixnow.app.utils.AddressGeocoderHelper;
import com.fixnow.app.utils.AlertFeedbackHelper;
import com.fixnow.app.utils.AlertTransitionDetector;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TechnicianMainActivity extends AppCompatActivity
        implements NotificationCenterBottomSheet.OnInboxChangedListener {

    private ActivityTechnicianMainBinding binding;
    private TechnicianMainViewModel viewModel;

    private NearbyJobAdapter adapter;
    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;

    private ObjectAnimator radarAnimator;
    private AnimatorSet radarRippleAnimator;
    private boolean isUpdatingSwitchProgrammatically = false;
    private final AlertTransitionDetector alertTransitionDetector = new AlertTransitionDetector();
    private AlertFeedbackHelper alertFeedbackHelper;
    private boolean skipInitialPlaceholderNearbyJobs = true;

    @Nullable
    private YeuCauSuaChua currentActiveJob;
    @Nullable
    private BaseAddressDialogHelper.Session activeBaseAddressDialogSession;
    private boolean pendingGpsFetchInDialog = false;
    private String reverseGeocodedHintAddress = "";

    private final FragmentManager.FragmentLifecycleCallbacks notificationSheetCallbacks =
            new FragmentManager.FragmentLifecycleCallbacks() {
                @Override
                public void onFragmentDestroyed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                    if (f instanceof NotificationCenterBottomSheet) {
                        refreshUnreadNotificationDot();
                    }
                }
            };

    private final ActivityResultLauncher<Intent> profileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && !isFinishing() && !isDestroyed()) {
                    viewModel.reloadTechnicianProfile();
                }
            });

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null
                        && !isFinishing() && !isDestroyed()) {
                    Intent data = result.getData();
                    String pickedAddr = data.getStringExtra(MapPickerActivity.RESULT_ADDRESS);
                    double pickedLat = data.getDoubleExtra(MapPickerActivity.RESULT_LAT, 0.0);
                    double pickedLng = data.getDoubleExtra(MapPickerActivity.RESULT_LNG, 0.0);
                    if (activeBaseAddressDialogSession != null && activeBaseAddressDialogSession.isShowing()) {
                        activeBaseAddressDialogSession.applyPickedLocation(pickedAddr, pickedLat, pickedLng);
                    }
                }
            });

    private final ActivityResultLauncher<String[]> permissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (pendingGpsFetchInDialog) {
                    pendingGpsFetchInDialog = false;
                    if (LocationHelper.hasLocationPermission(this)) {
                        if (activeBaseAddressDialogSession != null && activeBaseAddressDialogSession.isShowing()) {
                            activeBaseAddressDialogSession.fetchGpsNow();
                        }
                    } else {
                        FixNowToast.showWarning(this, R.string.perm_location_denied);
                    }
                    return;
                }
                if (!LocationHelper.hasLocationPermission(this)) {
                    FixNowToast.showWarning(this, R.string.perm_location_denied);
                }
                refreshCurrentLocationAndMap(false);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTechnicianMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        alertFeedbackHelper = new AlertFeedbackHelper(this);
        viewModel = new ViewModelProvider(this).get(TechnicianMainViewModel.class);
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(notificationSheetCallbacks, false);

        setupUI();
        observeViewModel();
        setupMapWithCurrentCoordinates();
        requestNeededRuntimePermissions();
        viewModel.loadTechnicianProfile();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupUI() {
        adapter = new NearbyJobAdapter(currentLat, currentLng, (job, distanceKm) -> {
            Intent intent = new Intent(TechnicianMainActivity.this, JobDetailQuoteActivity.class);
            intent.putExtra("job", job);
            intent.putExtra("distanceKm", distanceKm);
            startActivity(intent);
            UiMotionHelper.applyForwardTransition(this);
        });

        binding.rvNearbyJobs.setLayoutManager(new LinearLayoutManager(this));
        binding.rvNearbyJobs.setNestedScrollingEnabled(false);
        binding.rvNearbyJobs.setAdapter(adapter);

        // Ngăn NestedScrollView chặn thao tác kéo/thu phóng bản đồ
        binding.mapViewTechnician.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.getParent().requestDisallowInterceptTouchEvent(false);
            }
            return false;
        });

        updateOnlinePillVisual(binding.switchOnline.isChecked());

        UiMotionHelper.attachPressScale(binding.cardTechAvatar);
        UiMotionHelper.attachPressScale(binding.btnNotifications);
        UiMotionHelper.attachPressScale(binding.layoutBaseAddressPill);
        UiMotionHelper.attachPressScale(binding.btnRescanRadar);
        UiMotionHelper.attachPressScale(binding.btnRecenterMap);
        UiMotionHelper.attachPressScale(binding.btnViewActiveJob);

        binding.switchOnline.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitchProgrammatically) {
                return;
            }
            updateOnlinePillVisual(isChecked);
            viewModel.updateOnlineStatus(isChecked, currentLat, currentLng);
        });

        binding.cardTechAvatar.setOnClickListener(v -> openProfileScreen());
        binding.btnNotifications.setOnClickListener(v -> openNotificationCenter());
        binding.layoutBaseAddressPill.setOnClickListener(v -> showBaseAddressDialog());
        binding.btnRescanRadar.setOnClickListener(v -> viewModel.scanNearbyJobs(currentLat, currentLng));
        binding.btnRecenterMap.setOnClickListener(v -> {
            refreshCurrentLocationAndMap(true);
            FixNowToast.showInfo(this, R.string.tech_recenter_map_desc);
        });

        binding.bottomNavTechnician.setSelectedItemId(R.id.nav_tech_home);
        binding.bottomNavTechnician.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_tech_home) {
                binding.scrollTechHome.smoothScrollTo(0, 0);
                return true;
            } else if (itemId == R.id.nav_tech_active_job) {
                if (currentActiveJob != null) {
                    openActiveJob(currentActiveJob);
                } else {
                    Snackbar.make(binding.getRoot(), R.string.tech_no_active_job_hint, Snackbar.LENGTH_LONG)
                            .setAnchorView(binding.bottomNavTechnician)
                            .show();
                }
                return false;
            } else if (itemId == R.id.nav_tech_history) {
                openHistoryScreen();
                return false;
            } else if (itemId == R.id.nav_tech_profile) {
                openProfileScreen();
                return false;
            }
            return false;
        });

        refreshUnreadNotificationDot();
    }

    private void openProfileScreen() {
        profileLauncher.launch(new Intent(TechnicianMainActivity.this, ProfileActivity.class));
        UiMotionHelper.applyForwardTransition(this);
    }

    private void showBaseAddressDialog() {
        NguoiDung tech = viewModel.getTechnicianProfile().getValue();
        String savedAddr = (tech != null && tech.getDiaChiGoc() != null && !tech.getDiaChiGoc().trim().isEmpty())
                ? tech.getDiaChiGoc().trim()
                : reverseGeocodedHintAddress;
        double initialLat = (tech != null && tech.hasValidBaseCoordinates()) ? tech.getViDo() : currentLat;
        double initialLng = (tech != null && tech.hasValidBaseCoordinates()) ? tech.getKinhDo() : currentLng;

        activeBaseAddressDialogSession = BaseAddressDialogHelper.show(
                this,
                savedAddr,
                initialLat,
                initialLng,
                () -> {
                    pendingGpsFetchInDialog = true;
                    permissionsLauncher.launch(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    });
                },
                () -> {
                    double seedLat = activeBaseAddressDialogSession != null
                            ? activeBaseAddressDialogSession.getSelectedLat() : initialLat;
                    double seedLng = activeBaseAddressDialogSession != null
                            ? activeBaseAddressDialogSession.getSelectedLng() : initialLng;
                    String seedAddr = activeBaseAddressDialogSession != null
                            ? activeBaseAddressDialogSession.getCurrentInputText() : savedAddr;
                    mapPickerLauncher.launch(MapPickerActivity.createIntent(this, seedLat, seedLng, seedAddr));
                    UiMotionHelper.applyForwardTransition(this);
                },
                (addressText, lat, lng, geohash) -> {
                    if (lat != 0.0 || lng != 0.0) {
                        currentLat = lat;
                        currentLng = lng;
                        setupMapWithCurrentCoordinates();
                    }
                    viewModel.updateBaseAddress(addressText, lat, lng, geohash);
                }
        );
    }

    private void openNotificationCenter() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved() || fm.findFragmentByTag("notifications") != null) {
            return;
        }
        NotificationCenterBottomSheet.newInstance().show(fm, "notifications");
    }

    private void openHistoryScreen() {
        startActivity(new Intent(TechnicianMainActivity.this, TechnicianHistoryActivity.class));
        UiMotionHelper.applyForwardTransition(this);
    }

    private void openActiveJob(YeuCauSuaChua job) {
        if (job == null) {
            return;
        }
        Intent intent = new Intent(TechnicianMainActivity.this, ActiveJobProgressActivity.class);
        intent.putExtra(ActiveJobProgressActivity.EXTRA_JOB, job);
        startActivity(intent);
        UiMotionHelper.applyForwardTransition(this);
    }

    private void scrollToNearbyJobsSection() {
        if (binding != null && binding.scrollTechHome != null && binding.layoutNearbyHeader != null) {
            binding.scrollTechHome.smoothScrollTo(0, Math.max(0, binding.layoutNearbyHeader.getTop() - 12));
        }
    }

    @Override
    public void onNotificationInboxChanged() {
        refreshUnreadNotificationDot();
    }

    private void refreshUnreadNotificationDot() {
        if (binding == null) {
            return;
        }
        boolean hasUnread = NotificationInboxStore.getUnreadCount(this) > 0;
        binding.viewUnreadDot.setVisibility(hasUnread ? View.VISIBLE : View.GONE);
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

            updateBaseAddressPillDisplay(user);

            if (user != null && user.hasValidBaseCoordinates()) {
                currentLat = user.getViDo();
                currentLng = user.getKinhDo();
                setupMapWithCurrentCoordinates();
            }

            if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                viewModel.scanNearbyJobs(currentLat, currentLng);
            }
        });

        viewModel.getOnlineStatusResult().observe(this, isOnline -> {
            if (isOnline != null) {
                setSwitchCheckedSilently(isOnline);
            }
        });

        viewModel.getIsScanningRadar().observe(this, isScanning -> {
            boolean scanning = Boolean.TRUE.equals(isScanning);
            binding.progressRadar.setVisibility(scanning ? View.VISIBLE : View.GONE);
            binding.btnRescanRadar.setEnabled(!scanning);
        });

        viewModel.getNearbyJobs().observe(this, this::renderNearbyJobs);

        viewModel.getRadarError().observe(this, error -> {
            if (error != null) {
                binding.tvRadarStatus.setText("Tạm lỗi mạng");
                binding.tvFloatingRadarBanner.setText("Radar 5km: Tạm gián đoạn kết nối");
            }
        });

        viewModel.getActiveAssignedJob().observe(this, this::renderActiveAssignedJob);

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                if (message.contains("Lỗi") || message.contains("thất bại") || message.contains("Không thể")) {
                    FixNowToast.showError(this, message);
                } else {
                    FixNowToast.showInfo(this, message);
                }
                viewModel.clearToastMessage();
            }
        });
    }

    private void updateBaseAddressPillDisplay(@Nullable NguoiDung user) {
        String savedAddr = (user != null && user.getDiaChiGoc() != null) ? user.getDiaChiGoc().trim() : "";
        if (!savedAddr.isEmpty()) {
            binding.tvBaseAddress.setText(savedAddr);
        } else if (!reverseGeocodedHintAddress.isEmpty()) {
            binding.tvBaseAddress.setText(reverseGeocodedHintAddress);
        } else {
            binding.tvBaseAddress.setText(R.string.base_address_tech_tap_to_set);
        }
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
            binding.switchOnline.setText(R.string.tech_radar_online);
            binding.switchOnline.setTextColor(ContextCompat.getColor(this, R.color.pill_success_fg));
            binding.tvOnlineStatusTitle.setText(R.string.tech_status_card_online_title);
        } else {
            binding.layoutOnlinePill.setBackgroundResource(R.drawable.bg_pill_primary_tonal);
            binding.switchOnline.setText(R.string.tech_radar_offline);
            binding.switchOnline.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            binding.tvOnlineStatusTitle.setText(R.string.tech_status_card_offline_title);
        }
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
            refreshCurrentLocationAndMap(false);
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

    private void refreshCurrentLocationAndMap(boolean forceGpsCenter) {
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            NguoiDung tech = viewModel.getTechnicianProfile().getValue();
            boolean hasSavedBase = tech != null && tech.hasValidBaseCoordinates();

            if (!isFallback) {
                AddressGeocoderHelper.reverseGeocode(this, latitude, longitude, result -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    reverseGeocodedHintAddress = result.addressText;
                    updateBaseAddressPillDisplay(viewModel.getTechnicianProfile().getValue());
                });
            }

            if (forceGpsCenter || !hasSavedBase) {
                this.currentLat = latitude;
                this.currentLng = longitude;
                setupMapWithCurrentCoordinates();
                viewModel.scanNearbyJobs(currentLat, currentLng);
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

    private void renderNearbyJobs(@Nullable List<YeuCauSuaChua> jobs) {
        setupMapWithCurrentCoordinates();
        int jobCount = jobs != null ? jobs.size() : 0;
        binding.tvKpiNearbyCount.setText(getString(R.string.tech_kpi_nearby_format, jobCount));

        if (jobs == null || jobs.isEmpty()) {
            binding.layoutNoJobs.setVisibility(View.VISIBLE);
            binding.rvNearbyJobs.setVisibility(View.GONE);
            if (viewModel.getRadarError().getValue() == null) {
                binding.tvRadarStatus.setText("0 đơn");
                binding.tvFloatingRadarBanner.setText("Radar 5km: Chưa phát hiện đơn mới");
            }
            if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                startRadarPulse();
            }
        } else {
            stopRadarPulse();
            binding.layoutNoJobs.setVisibility(View.GONE);
            binding.rvNearbyJobs.setVisibility(View.VISIBLE);
            binding.tvRadarStatus.setText(jobCount + " đơn chờ");
            binding.tvFloatingRadarBanner.setText("Phát hiện " + jobCount + " yêu cầu quanh 5km");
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
        if (alertTransitionDetector.onNearbyJobsUpdated(extractJobIds(jobs))) {
            if (alertFeedbackHelper != null) {
                alertFeedbackHelper.playQuoteAlert();
            }
            String title = getString(R.string.tech_banner_new_job_title);
            String msg = getString(R.string.tech_banner_new_job_msg, jobCount);
            FixNowBanner.show(
                    this,
                    FixNowBanner.Type.JOB,
                    title,
                    msg,
                    getString(R.string.tech_banner_new_job_action),
                    this::scrollToNearbyJobsSection
            );
            FixNowNotificationHelper.postNearbyJobAlert(this, title, msg);
            refreshUnreadNotificationDot();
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
        if (binding.layoutNoJobs.getVisibility() != View.VISIBLE) {
            return;
        }
        if (radarAnimator == null) {
            radarAnimator = FixBotFeedbackHelper.startPulseAnimation(binding.ivMascotRadar);
        }
        if (radarRippleAnimator == null) {
            radarRippleAnimator = UiMotionHelper.startRadarRipple(binding.viewRadarRing);
        }
    }

    private void stopRadarPulse() {
        FixBotFeedbackHelper.stopPulseAnimation(radarAnimator, binding.ivMascotRadar);
        radarAnimator = null;
        UiMotionHelper.stopRadarRipple(radarRippleAnimator, binding.viewRadarRing);
        radarRippleAnimator = null;
    }

    private void renderActiveAssignedJob(@Nullable YeuCauSuaChua job) {
        this.currentActiveJob = job;
        String jobId = job != null ? job.getMaYeuCau() : null;
        String status = job != null ? job.getTrangThai() : null;
        if (alertTransitionDetector.onActiveJobUpdated(jobId, status)) {
            if (alertFeedbackHelper != null) {
                alertFeedbackHelper.playSuccessAlert();
            }
            if (job != null) {
                String title = getString(R.string.tech_banner_assigned_title);
                String address = job.getDiaChiText() != null && !job.getDiaChiText().trim().isEmpty()
                        ? job.getDiaChiText().trim()
                        : "khách hàng";
                String msg = getString(
                        R.string.tech_banner_assigned_msg,
                        job.getMaYeuCau() != null ? job.getMaYeuCau() : "",
                        address
                );
                FixNowBanner.show(
                        this,
                        FixNowBanner.Type.SUCCESS,
                        title,
                        msg,
                        getString(R.string.tech_banner_assigned_action),
                        () -> openActiveJob(job)
                );
                FixNowNotificationHelper.postStatusAlert(this, job.getMaYeuCau(), title, msg);
                refreshUnreadNotificationDot();
            }
        }

        if (job != null) {
            binding.cardActiveJob.setVisibility(View.VISIBLE);
            binding.tvActiveJobDesc.setText("Đơn #" + job.getMaYeuCau() + ": " +
                    (job.getTenKhachHang() != null ? job.getTenKhachHang() : "Khách hàng") +
                    " (" + (job.getDiaChiText() != null ? job.getDiaChiText() : "") + ")");
            binding.btnViewActiveJob.setOnClickListener(v -> openActiveJob(job));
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
        refreshUnreadNotificationDot();
        if (binding != null && binding.bottomNavTechnician != null) {
            binding.bottomNavTechnician.getMenu().findItem(R.id.nav_tech_home).setChecked(true);
        }
        if (binding != null && binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onResume();
        }
        viewModel.scanNearbyJobs(currentLat, currentLng);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding != null && binding.mapViewTechnician != null) {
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
        getSupportFragmentManager().unregisterFragmentLifecycleCallbacks(notificationSheetCallbacks);
        if (activeBaseAddressDialogSession != null && activeBaseAddressDialogSession.isShowing()) {
            activeBaseAddressDialogSession.dismiss();
            activeBaseAddressDialogSession = null;
        }
        if (alertFeedbackHelper != null) {
            alertFeedbackHelper.release();
            alertFeedbackHelper = null;
        }
        stopRadarPulse();
        if (binding != null && binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onDetach();
        }
        super.onDestroy();
    }
}
