package com.fixnow.app.ui.customer;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.model.OnlineTechnician;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.databinding.ActivityCustomerMainBinding;
import com.fixnow.app.ui.common.BaseAddressDialogHelper;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.common.MapPickerActivity;
import com.fixnow.app.ui.common.NotificationCenterBottomSheet;
import com.fixnow.app.ui.common.NotificationInboxStore;
import com.fixnow.app.ui.profile.ProfileActivity;
import com.fixnow.app.ui.viewmodel.CustomerMainViewModel;
import com.fixnow.app.utils.AddressGeocoderHelper;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class CustomerMainActivity extends AppCompatActivity {

    private static final String TAG_NOTIFICATIONS_SHEET = "notifications";

    private ActivityCustomerMainBinding binding;
    private CustomerMainViewModel viewModel;

    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;
    private boolean hasDeviceLocation = false;

    private double mapCenterLat = LocationHelper.DEFAULT_LAT;
    private double mapCenterLng = LocationHelper.DEFAULT_LNG;
    private String mapCenterTitle = "Vị trí của bạn";
    private String mapCenterSnippet = "Khách hàng";
    private List<OnlineTechnician> latestOnlineTechnicians = Collections.emptyList();
    private boolean hasTriggeredOnlineTechScan = false;

    private String activeRequestId;
    private boolean isUpdatingChipSelection = false;
    private AlertDialog activeAddPropertyDialog;
    private BaseAddressDialogHelper.Session activeBaseAddressDialogSession;
    private boolean pendingGpsFetchInDialog = false;
    private String currentReverseGeocodedAddress = "";

    private final FragmentManager.FragmentLifecycleCallbacks notificationSheetCallbacks =
            new FragmentManager.FragmentLifecycleCallbacks() {
                @Override
                public void onFragmentDestroyed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                    if (f instanceof NotificationCenterBottomSheet) {
                        refreshNotificationBadge();
                    }
                }
            };

    private final ActivityResultLauncher<Intent> profileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && !isFinishing() && !isDestroyed()) {
                    viewModel.reloadUserProfile();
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

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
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
                if (LocationHelper.hasLocationPermission(this)) {
                    refreshDeviceLocationOnMap(false);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCustomerMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(CustomerMainViewModel.class);
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(notificationSheetCallbacks, false);

        setupUI();
        observeViewModel();
        initLocationAndMap();
        viewModel.loadUserProfile();
        refreshNotificationBadge();
    }

    @Override
    protected void onStart() {
        super.onStart();
        viewModel.startListeningActiveRequest();
    }

    @Override
    protected void onStop() {
        super.onStop();
        viewModel.stopListeningActiveRequest();
    }

    private void setupUI() {
        // 2-Row Service Category Grid + Quick AI Scan Tile with Press-Scale Feedback
        binding.cardCatDien.setOnClickListener(v -> openCreateRequest(Constants.CAT_DIEN));
        binding.cardCatNuoc.setOnClickListener(v -> openCreateRequest(Constants.CAT_NUOC));
        binding.cardCatDieuHoa.setOnClickListener(v -> openCreateRequest(Constants.CAT_DIEU_HOA));
        binding.cardCatMayTinh.setOnClickListener(v -> openCreateRequest(Constants.CAT_MAY_TINH));
        binding.cardCatGiaDung.setOnClickListener(v -> openCreateRequest(Constants.CAT_GIA_DUNG));
        binding.cardCatAiScan.setOnClickListener(v -> openCreateRequest(null));

        UiMotionHelper.attachPressScale(binding.cardCatDien);
        UiMotionHelper.attachPressScale(binding.cardCatNuoc);
        UiMotionHelper.attachPressScale(binding.cardCatDieuHoa);
        UiMotionHelper.attachPressScale(binding.cardCatMayTinh);
        UiMotionHelper.attachPressScale(binding.cardCatGiaDung);
        UiMotionHelper.attachPressScale(binding.cardCatAiScan);
        UiMotionHelper.attachPressScale(binding.btnQuickAiScan);
        UiMotionHelper.attachPressScale(binding.btnNotificationBell);
        UiMotionHelper.attachPressScale(binding.cardUserAvatar);
        UiMotionHelper.attachPressScale(binding.btnLocateMe);
        UiMotionHelper.attachPressScale(binding.layoutLocationPill);

        // Quick Base Address Edit Pill CTA (all roles)
        binding.layoutLocationPill.setOnClickListener(v -> showBaseAddressDialog());

        // Notification Center Bell CTA
        binding.btnNotificationBell.setOnClickListener(v -> {
            if (!isFinishing() && !isDestroyed()
                    && getSupportFragmentManager().findFragmentByTag(TAG_NOTIFICATIONS_SHEET) == null) {
                NotificationCenterBottomSheet.newInstance()
                        .show(getSupportFragmentManager(), TAG_NOTIFICATIONS_SHEET);
            }
        });

        // Profile Avatar CTA
        binding.cardUserAvatar.setOnClickListener(v -> openProfileScreen());

        // Hero AI Scan CTA
        binding.btnQuickAiScan.setOnClickListener(v -> openCreateRequest(null));

        // Floating Locate Me CTA over MapView
        binding.btnLocateMe.setOnClickListener(v -> handleLocateMeClick());

        // Add landlord property CTA
        binding.btnAddProperty.setOnClickListener(v -> showAddPropertyDialog());

        // Active request tracking navigation
        binding.btnViewActiveRequest.setOnClickListener(v -> openActiveTrackingScreen());

        // Bottom Navigation (Profile tab replaces accidental Logout)
        binding.bottomNavCustomer.setSelectedItemId(R.id.nav_home);
        binding.bottomNavCustomer.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                binding.scrollCustomerHome.smoothScrollTo(0, 0);
                return true;
            } else if (itemId == R.id.nav_active_order) {
                if (activeRequestId != null && !activeRequestId.isEmpty()) {
                    openActiveTrackingScreen();
                } else {
                    Snackbar.make(binding.getRoot(), R.string.no_active_order_hint, Snackbar.LENGTH_LONG)
                            .setAnchorView(binding.bottomNavCustomer)
                            .setAction(R.string.customer_no_active_order_action, v -> openCreateRequest(null))
                            .show();
                }
                return false;
            } else if (itemId == R.id.nav_warranty) {
                startActivity(new Intent(CustomerMainActivity.this, WarrantyHistoryActivity.class));
                UiMotionHelper.applyForwardTransition(this);
                return false;
            } else if (itemId == R.id.nav_profile) {
                openProfileScreen();
                return false;
            }
            return false;
        });
    }

    private void openProfileScreen() {
        profileLauncher.launch(new Intent(CustomerMainActivity.this, ProfileActivity.class));
        UiMotionHelper.applyForwardTransition(this);
    }

    private void refreshNotificationBadge() {
        if (binding == null) {
            return;
        }
        int unread = NotificationInboxStore.getUnreadCount(this);
        binding.viewNotificationUnreadDot.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
    }

    private void handleLocateMeClick() {
        if (LocationHelper.hasLocationPermission(this)) {
            refreshDeviceLocationOnMap(true);
        } else {
            FixNowToast.showWarning(this, R.string.perm_location_denied);
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void observeViewModel() {
        viewModel.getUserProfile().observe(this, this::renderUserProfile);
        viewModel.getLandlordProperties().observe(this, this::renderLandlordProperties);
        viewModel.getSelectedProperty().observe(this, this::applySelectedProperty);
        viewModel.getNearbyOnlineTechnicians().observe(this, this::renderNearbyOnlineTechnicians);

        viewModel.getActiveRequest().observe(this, req -> {
            if (req != null && req.getMaYeuCau() != null && !req.getMaYeuCau().isEmpty()) {
                activeRequestId = req.getMaYeuCau();
                showActiveRequestBanner(req);
            } else {
                activeRequestId = null;
                binding.cardActiveRequest.setVisibility(View.GONE);
            }
        });

        viewModel.getIsSavingProperty().observe(this, isSaving -> {
            if (activeAddPropertyDialog != null && activeAddPropertyDialog.isShowing()) {
                Button positiveBtn = activeAddPropertyDialog.getButton(AlertDialog.BUTTON_POSITIVE);
                if (positiveBtn != null) {
                    positiveBtn.setEnabled(!Boolean.TRUE.equals(isSaving));
                }
            }
        });

        viewModel.getPropertyAddedEvent().observe(this, added -> {
            if (Boolean.TRUE.equals(added)) {
                viewModel.clearPropertyAddedEvent();
                if (activeAddPropertyDialog != null && activeAddPropertyDialog.isShowing()) {
                    activeAddPropertyDialog.dismiss();
                    activeAddPropertyDialog = null;
                }
            }
        });

        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                if (msg.toLowerCase(Locale.getDefault()).contains("lỗi")
                        || msg.toLowerCase(Locale.getDefault()).contains("không thể")) {
                    FixNowToast.showError(CustomerMainActivity.this, msg);
                } else {
                    FixNowToast.showSuccess(CustomerMainActivity.this, msg);
                }
                viewModel.clearToastMessage();
            }
        });
    }

    private void renderUserProfile(@Nullable NguoiDung user) {
        if (user == null) {
            return;
        }
        String fullName = user.getHoTen() != null ? user.getHoTen().trim() : "";
        if (!fullName.isEmpty()) {
            binding.tvCustomerGreeting.setText("Xin chào, " + fullName + "!");
            binding.tvUserAvatarInitial.setText(fullName.substring(0, 1).toUpperCase(Locale.getDefault()));
        } else {
            binding.tvUserAvatarInitial.setText("K");
        }

        String avatarUrl = user.getAnhDaiDien() != null ? user.getAnhDaiDien().trim() : "";
        if (avatarUrl.startsWith("https://") || avatarUrl.startsWith("http://")) {
            binding.ivUserAvatar.setVisibility(View.VISIBLE);
            binding.tvUserAvatarInitial.setVisibility(View.GONE);
            Glide.with(this).load(avatarUrl).circleCrop().into(binding.ivUserAvatar);
        } else {
            binding.ivUserAvatar.setVisibility(View.GONE);
            binding.tvUserAvatarInitial.setVisibility(View.VISIBLE);
        }

        if (Constants.ROLE_CHU_TRO.equals(user.getVaiTro())) {
            binding.cardLandlordProperties.setVisibility(View.VISIBLE);
        } else {
            binding.cardLandlordProperties.setVisibility(View.GONE);
        }

        // Cập nhật địa chỉ gốc & tâm bản đồ cho mọi vai trò khi hồ sơ tải về
        applyAddressAndMapForState(user, viewModel.getSelectedProperty().getValue());
    }

    private void showBaseAddressDialog() {
        NguoiDung user = viewModel.getUserProfile().getValue();
        String initialAddr = (user != null && user.getDiaChiGoc() != null && !user.getDiaChiGoc().trim().isEmpty())
                ? user.getDiaChiGoc().trim()
                : currentReverseGeocodedAddress;
        double initialLat = (user != null && user.hasValidBaseCoordinates())
                ? user.getViDo()
                : (hasDeviceLocation ? currentLat : 0.0);
        double initialLng = (user != null && user.hasValidBaseCoordinates())
                ? user.getKinhDo()
                : (hasDeviceLocation ? currentLng : 0.0);

        activeBaseAddressDialogSession = BaseAddressDialogHelper.show(
                this,
                initialAddr,
                initialLat,
                initialLng,
                () -> {
                    pendingGpsFetchInDialog = true;
                    locationPermissionLauncher.launch(new String[]{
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
                            ? activeBaseAddressDialogSession.getCurrentInputText() : initialAddr;
                    mapPickerLauncher.launch(MapPickerActivity.createIntent(this, seedLat, seedLng, seedAddr));
                    UiMotionHelper.applyForwardTransition(this);
                },
                (addressText, lat, lng, geohash) -> viewModel.updateBaseAddress(addressText, lat, lng, geohash)
        );
    }

    private void applyAddressAndMapForState(@Nullable NguoiDung user, @Nullable NhaTro property) {
        if (property != null) {
            String displayAddress = formatPropertyAddress(property);
            if (!displayAddress.isEmpty()) {
                binding.tvCurrentAddress.setText(displayAddress);
            } else if (user != null && user.getDiaChiGoc() != null && !user.getDiaChiGoc().trim().isEmpty()) {
                binding.tvCurrentAddress.setText(user.getDiaChiGoc().trim());
            } else if (!currentReverseGeocodedAddress.isEmpty()) {
                binding.tvCurrentAddress.setText(currentReverseGeocodedAddress);
            } else {
                binding.tvCurrentAddress.setText(R.string.base_address_tap_to_set);
            }

            if (property.getViDo() != 0.0 || property.getKinhDo() != 0.0) {
                renderMapAt(
                        property.getViDo(),
                        property.getKinhDo(),
                        property.getTenNhaTro(),
                        property.getDiaChi()
                );
                return;
            }
            if (user != null && user.hasValidBaseCoordinates()) {
                renderMapAt(user.getViDo(), user.getKinhDo(), property.getTenNhaTro(), displayAddress);
                return;
            }
            renderMapAt(currentLat, currentLng, property.getTenNhaTro(), displayAddress);
            return;
        }

        String baseAddr = (user != null && user.getDiaChiGoc() != null) ? user.getDiaChiGoc().trim() : "";
        if (!baseAddr.isEmpty()) {
            binding.tvCurrentAddress.setText(baseAddr);
        } else if (!currentReverseGeocodedAddress.isEmpty()) {
            binding.tvCurrentAddress.setText(currentReverseGeocodedAddress);
        } else {
            binding.tvCurrentAddress.setText(R.string.base_address_tap_to_set);
        }

        if (user != null && user.hasValidBaseCoordinates()) {
            renderMapAt(
                    user.getViDo(),
                    user.getKinhDo(),
                    !baseAddr.isEmpty() ? baseAddr : "Địa chỉ gốc của bạn",
                    "Khu vực mặc định"
            );
        } else {
            renderMapAt(currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
        }
    }

    private void openActiveTrackingScreen() {
        if (activeRequestId != null && !activeRequestId.isEmpty()) {
            Intent intent = new Intent(CustomerMainActivity.this, RequestTrackingActivity.class);
            intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, activeRequestId);
            startActivity(intent);
            UiMotionHelper.applyForwardTransition(this);
        }
    }

    private void openCreateRequest(String category) {
        Intent intent = new Intent(CustomerMainActivity.this, CreateRequestActivity.class);
        if (category != null && !category.isEmpty()) {
            intent.putExtra(CreateRequestActivity.EXTRA_CATEGORY, category);
        }

        NguoiDung user = viewModel.getUserProfile().getValue();
        String baseAddr = (user != null && user.getDiaChiGoc() != null) ? user.getDiaChiGoc().trim() : "";
        NhaTro currentSelected = viewModel.getSelectedProperty().getValue();
        if (currentSelected != null) {
            String formattedAddress = formatPropertyAddress(currentSelected);
            if (!formattedAddress.isEmpty()) {
                intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, formattedAddress);
            } else if (!baseAddr.isEmpty()) {
                intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, baseAddr);
            } else if (!currentReverseGeocodedAddress.isEmpty()) {
                intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, currentReverseGeocodedAddress);
            }
            if (currentSelected.getViDo() != 0.0 && currentSelected.getKinhDo() != 0.0) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, currentSelected.getViDo());
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, currentSelected.getKinhDo());
            } else if (user != null && user.hasValidBaseCoordinates()) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, user.getViDo());
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, user.getKinhDo());
            } else if (hasDeviceLocation) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, currentLat);
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, currentLng);
            }
        } else {
            if (!baseAddr.isEmpty()) {
                intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, baseAddr);
            } else if (!currentReverseGeocodedAddress.isEmpty()) {
                intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, currentReverseGeocodedAddress);
            }
            if (user != null && user.hasValidBaseCoordinates()) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, user.getViDo());
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, user.getKinhDo());
            } else if (hasDeviceLocation) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, currentLat);
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, currentLng);
            }
        }

        startActivity(intent);
        UiMotionHelper.applyForwardTransition(this);
    }

    private void initLocationAndMap() {
        renderMapAt(currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
        if (LocationHelper.hasLocationPermission(this)) {
            refreshDeviceLocationOnMap(false);
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void refreshDeviceLocationOnMap(boolean forceRecenter) {
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            this.currentLat = latitude;
            this.currentLng = longitude;
            this.hasDeviceLocation = !isFallback;

            if (!isFallback) {
                AddressGeocoderHelper.reverseGeocode(this, latitude, longitude, result -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    this.currentReverseGeocodedAddress = result.addressText;
                    NguoiDung user = viewModel.getUserProfile().getValue();
                    NhaTro prop = viewModel.getSelectedProperty().getValue();
                    boolean hasBaseAddr = user != null && user.getDiaChiGoc() != null
                            && !user.getDiaChiGoc().trim().isEmpty();
                    boolean hasPropAddr = prop != null && !formatPropertyAddress(prop).isEmpty();
                    if (!hasBaseAddr && !hasPropAddr && !result.addressText.isEmpty()) {
                        binding.tvCurrentAddress.setText(result.addressText);
                    }
                });
            }

            NguoiDung user = viewModel.getUserProfile().getValue();
            boolean hasUserBaseCoords = user != null && user.hasValidBaseCoordinates();
            NhaTro currentSelected = viewModel.getSelectedProperty().getValue();
            boolean hasPropCoords = currentSelected != null
                    && (currentSelected.getViDo() != 0.0 || currentSelected.getKinhDo() != 0.0);

            if (forceRecenter || (!hasUserBaseCoords && !hasPropCoords)) {
                renderMapAt(currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
                if (forceRecenter) {
                    FixNowToast.showInfo(this, R.string.customer_locate_me_toast);
                }
            }
        });
    }

    private void renderMapAt(double lat, double lng, String title, String snippet) {
        if (binding == null || binding.mapViewCustomer == null) {
            return;
        }
        this.mapCenterLat = lat;
        this.mapCenterLng = lng;
        this.mapCenterTitle = title;
        this.mapCenterSnippet = snippet;
        this.latestOnlineTechnicians = Collections.emptyList();
        this.hasTriggeredOnlineTechScan = true;

        binding.tvOnlineTechCount.setText("Đang quét thợ trực tuyến quanh 5km...");
        redrawMapOverlays();
        viewModel.loadNearbyOnlineTechnicians(lat, lng);
    }

    private void renderNearbyOnlineTechnicians(@Nullable List<OnlineTechnician> technicians) {
        if (binding == null || !hasTriggeredOnlineTechScan) {
            return;
        }
        this.latestOnlineTechnicians = technicians != null ? technicians : Collections.emptyList();
        redrawMapOverlays();

        int count = this.latestOnlineTechnicians.size();
        if (count > 0) {
            binding.tvOnlineTechCount.setText("Có " + count + " thợ trực tuyến quanh 5km");
        } else {
            binding.tvOnlineTechCount.setText("Chưa có thợ trực tuyến quanh 5km");
        }
    }

    private void redrawMapOverlays() {
        if (binding == null || binding.mapViewCustomer == null) {
            return;
        }
        OsmMapHelper.clearOverlays(binding.mapViewCustomer);
        OsmMapHelper.setupMapView(binding.mapViewCustomer, mapCenterLat, mapCenterLng, 14.5);
        OsmMapHelper.addRadiusCircle(binding.mapViewCustomer, mapCenterLat, mapCenterLng,
                Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0);
        OsmMapHelper.addMarker(binding.mapViewCustomer, mapCenterLat, mapCenterLng,
                mapCenterTitle, mapCenterSnippet);

        GeoLocation centerLoc = new GeoLocation(mapCenterLat, mapCenterLng);
        for (OnlineTechnician tech : latestOnlineTechnicians) {
            if (tech == null) {
                continue;
            }
            String name = (tech.getHoTen() != null && !tech.getHoTen().trim().isEmpty())
                    ? tech.getHoTen().trim()
                    : "FixNow";
            String ratingText = String.format(Locale.US, "%.1f", tech.getDiemDanhGia());
            String markerTitle = "Thợ " + name + " (★ " + ratingText + ")";

            double distanceKm = GeoFireUtils.getDistanceBetween(
                    centerLoc,
                    new GeoLocation(tech.getViDo(), tech.getKinhDo())
            ) / 1000.0;
            String distanceText = String.format(Locale.US, "%.1f km", distanceKm);
            String skillsText = formatTechnicianSkills(tech.getKyNang());
            String markerSnippet = skillsText.isEmpty()
                    ? "Cách khoảng " + distanceText
                    : skillsText + " • Cách " + distanceText;

            OsmMapHelper.addTechnicianMarker(
                    binding.mapViewCustomer,
                    tech.getViDo(),
                    tech.getKinhDo(),
                    markerTitle,
                    markerSnippet
            );
        }
    }

    private String formatTechnicianSkills(@Nullable List<String> skills) {
        if (skills == null || skills.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String skill : skills) {
            String label = mapCategoryToDisplayName(skill);
            if (!label.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(label);
            }
        }
        return sb.toString();
    }

    private String mapCategoryToDisplayName(@Nullable String code) {
        if (code == null) {
            return "";
        }
        switch (code) {
            case Constants.CAT_DIEN:
                return "Điện";
            case Constants.CAT_NUOC:
                return "Nước";
            case Constants.CAT_DIEU_HOA:
                return "Điều hòa";
            case Constants.CAT_MAY_TINH:
                return "Máy tính";
            case Constants.CAT_GIA_DUNG:
                return "Gia dụng";
            default:
                return code;
        }
    }

    private void renderLandlordProperties(List<NhaTro> properties) {
        isUpdatingChipSelection = true;
        binding.chipGroupProperties.setOnCheckedStateChangeListener(null);
        binding.chipGroupProperties.removeAllViews();

        if (properties == null || properties.isEmpty()) {
            binding.chipGroupProperties.setVisibility(View.GONE);
            binding.tvLandlordEmpty.setVisibility(View.VISIBLE);
            isUpdatingChipSelection = false;
            return;
        }

        binding.tvLandlordEmpty.setVisibility(View.GONE);
        binding.chipGroupProperties.setVisibility(View.VISIBLE);

        NhaTro currentSelected = viewModel.getSelectedProperty().getValue();
        int targetSelectChipId = View.NO_ID;
        int validCount = 0;

        for (NhaTro property : properties) {
            if (property == null || property.getTenNhaTro() == null || property.getTenNhaTro().trim().isEmpty()) {
                continue;
            }
            Chip chip = new Chip(this);
            int chipId = View.generateViewId();
            chip.setId(chipId);
            chip.setText(property.getTenNhaTro().trim());
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setChipIconResource(R.drawable.ic_apartment);
            chip.setChipIconVisible(true);
            chip.setTag(property);

            binding.chipGroupProperties.addView(chip);
            validCount++;

            if (targetSelectChipId == View.NO_ID && currentSelected != null && isSameProperty(currentSelected, property)) {
                targetSelectChipId = chipId;
            }
        }

        if (validCount == 0) {
            binding.chipGroupProperties.setVisibility(View.GONE);
            binding.tvLandlordEmpty.setVisibility(View.VISIBLE);
            isUpdatingChipSelection = false;
            return;
        }

        if (targetSelectChipId != View.NO_ID) {
            binding.chipGroupProperties.check(targetSelectChipId);
        }

        binding.chipGroupProperties.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingChipSelection) {
                return;
            }
            if (checkedIds == null || checkedIds.isEmpty()) {
                viewModel.selectProperty(null);
                return;
            }
            int checkedId = checkedIds.get(0);
            Chip selectedChip = group.findViewById(checkedId);
            if (selectedChip != null && selectedChip.getTag() instanceof NhaTro) {
                viewModel.selectProperty((NhaTro) selectedChip.getTag());
            }
        });
        isUpdatingChipSelection = false;
    }

    private void applySelectedProperty(@Nullable NhaTro property) {
        syncSelectedChip(property);
        applyAddressAndMapForState(viewModel.getUserProfile().getValue(), property);
    }

    private void syncSelectedChip(@Nullable NhaTro selected) {
        int childCount = binding.chipGroupProperties.getChildCount();
        if (childCount == 0) {
            return;
        }
        int targetChipId = View.NO_ID;
        if (selected != null) {
            for (int i = 0; i < childCount; i++) {
                View child = binding.chipGroupProperties.getChildAt(i);
                if (child instanceof Chip && isSameProperty(selected, child.getTag())) {
                    targetChipId = child.getId();
                    break;
                }
            }
        }
        if (targetChipId == View.NO_ID) {
            if (binding.chipGroupProperties.getCheckedChipId() != View.NO_ID) {
                isUpdatingChipSelection = true;
                binding.chipGroupProperties.clearCheck();
                isUpdatingChipSelection = false;
            }
        } else if (binding.chipGroupProperties.getCheckedChipId() != targetChipId) {
            isUpdatingChipSelection = true;
            binding.chipGroupProperties.check(targetChipId);
            isUpdatingChipSelection = false;
        }
    }

    private boolean isSameProperty(@NonNull NhaTro target, @Nullable Object tag) {
        if (!(tag instanceof NhaTro)) {
            return false;
        }
        if (target == tag) {
            return true;
        }
        NhaTro other = (NhaTro) tag;
        return Objects.equals(target.getTenNhaTro(), other.getTenNhaTro())
                && Objects.equals(target.getDiaChi(), other.getDiaChi())
                && Double.compare(target.getViDo(), other.getViDo()) == 0
                && Double.compare(target.getKinhDo(), other.getKinhDo()) == 0;
    }

    private String formatPropertyAddress(NhaTro property) {
        if (property == null) {
            return "";
        }
        String name = property.getTenNhaTro() != null ? property.getTenNhaTro().trim() : "";
        String address = property.getDiaChi() != null ? property.getDiaChi().trim() : "";
        if (!name.isEmpty() && !address.isEmpty()) {
            return name + " - " + address;
        }
        return !address.isEmpty() ? address : name;
    }

    private void showAddPropertyDialog() {
        int horizontalPadding = dpToPx(20);
        int topPadding = dpToPx(8);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(horizontalPadding, topPadding, horizontalPadding, 0);

        TextInputLayout tilName = new TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        tilName.setHint(getString(R.string.landlord_property_name_label));
        tilName.setPlaceholderText(getString(R.string.landlord_property_name_hint));
        tilName.setBoxCornerRadii(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        TextInputEditText etName = new TextInputEditText(tilName.getContext());
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        tilName.addView(etName);
        container.addView(tilName, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextInputLayout tilAddress = new TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        tilAddress.setHint(getString(R.string.landlord_property_address_label));
        tilAddress.setPlaceholderText(getString(R.string.landlord_property_address_hint));
        tilAddress.setBoxCornerRadii(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addressParams.topMargin = dpToPx(12);
        TextInputEditText etAddress = new TextInputEditText(tilAddress.getContext());
        etAddress.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        tilAddress.addView(etAddress);
        container.addView(tilAddress, addressParams);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.landlord_dialog_title)
                .setView(container)
                .setPositiveButton("Lưu khu trọ", null)
                .setNegativeButton("Hủy", null)
                .create();

        activeAddPropertyDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (activeAddPropertyDialog == d) {
                activeAddPropertyDialog = null;
            }
        });

        dialog.setOnShowListener(d -> {
            Button positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveBtn.setEnabled(!Boolean.TRUE.equals(viewModel.getIsSavingProperty().getValue()));
            positiveBtn.setOnClickListener(v -> {
                String propName = etName.getText() != null ? etName.getText().toString().trim() : "";
                String propAddress = etAddress.getText() != null ? etAddress.getText().toString().trim() : "";

                if (propName.isEmpty()) {
                    tilName.setError("Vui lòng nhập tên nhà trọ");
                    return;
                }
                tilName.setError(null);

                if (propAddress.isEmpty()) {
                    tilAddress.setError("Vui lòng nhập địa chỉ khu trọ");
                    return;
                }
                tilAddress.setError(null);

                double propLat = hasDeviceLocation ? currentLat : 0.0;
                double propLng = hasDeviceLocation ? currentLng : 0.0;
                viewModel.addLandlordProperty(propName, propAddress, propLat, propLng);
            });
        });

        dialog.show();
    }

    private void showActiveRequestBanner(YeuCauSuaChua req) {
        binding.cardActiveRequest.setVisibility(View.VISIBLE);
        String desc = req.getMoTaSuCo();
        if (req.getChanDoanAi() != null && req.getChanDoanAi().getDetectedIssue() != null) {
            desc = req.getChanDoanAi().getDetectedIssue() + (desc != null && !desc.isEmpty() ? " - " + desc : "");
        }
        binding.tvActiveRequestDesc.setText(desc != null && !desc.isEmpty() ? desc : "Yêu cầu sửa chữa đang được tìm thợ");

        String status = req.getTrangThai();
        if (Constants.STATUS_CHO_NGHIEM_THU.equals(status)) {
            binding.tvActiveRequestStatus.setText("CHỜ NGHIỆM THU");
            binding.tvActiveRequestStatus.setBackgroundResource(R.drawable.bg_pill_success);
            binding.tvActiveRequestStatus.setTextColor(getColor(R.color.pill_success_fg));
            binding.btnViewActiveRequest.setText(R.string.cta_complete_warranty);
            binding.btnViewActiveRequest.setBackgroundTintList(getColorStateList(R.color.tertiary_container));
            binding.btnViewActiveRequest.setTextColor(getColor(R.color.on_tertiary_container));
        } else {
            binding.tvActiveRequestStatus.setBackgroundResource(R.drawable.bg_pill_primary_tonal);
            binding.tvActiveRequestStatus.setTextColor(getColor(R.color.primary));
            binding.btnViewActiveRequest.setText("THEO DÕI BÁO GIÁ & TIẾN ĐỘ");
            binding.btnViewActiveRequest.setBackgroundTintList(getColorStateList(R.color.primary));
            binding.btnViewActiveRequest.setTextColor(getColor(R.color.on_primary));

            if (Constants.STATUS_CHO_BAO_GIA.equals(status)) {
                binding.tvActiveRequestStatus.setText("ĐANG CHỜ BÁO GIÁ");
            } else if (Constants.STATUS_DA_CHOT.equals(status)) {
                binding.tvActiveRequestStatus.setText("ĐÃ CHỐT THỢ");
            } else if (Constants.STATUS_DANG_SUA.equals(status)) {
                binding.tvActiveRequestStatus.setText("ĐANG TIẾN HÀNH SỬA");
            }
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshNotificationBadge();
        if (binding.mapViewCustomer != null) {
            binding.mapViewCustomer.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding.mapViewCustomer != null) {
            binding.mapViewCustomer.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        getSupportFragmentManager().unregisterFragmentLifecycleCallbacks(notificationSheetCallbacks);
        if (activeAddPropertyDialog != null && activeAddPropertyDialog.isShowing()) {
            activeAddPropertyDialog.dismiss();
            activeAddPropertyDialog = null;
        }
        if (activeBaseAddressDialogSession != null && activeBaseAddressDialogSession.isShowing()) {
            activeBaseAddressDialogSession.dismiss();
            activeBaseAddressDialogSession = null;
        }
        if (binding != null && binding.mapViewCustomer != null) {
            binding.mapViewCustomer.onDetach();
        }
    }
}
