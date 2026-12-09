package com.fixnow.app.ui.common;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityMapPickerBinding;
import com.fixnow.app.utils.AddressGeocoderHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.fixnow.app.utils.UiMotionHelper;

import org.osmdroid.api.IGeoPoint;
import org.osmdroid.events.DelayedMapListener;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.MapEventsOverlay;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Màn hình chọn vị trí trực tiếp trên bản đồ OpenStreetMap (chạm điểm hoặc kéo bản đồ dưới ghim tâm),
 * hỗ trợ tìm kiếm nhanh khu vực, về GPS hiện tại và tự động giải mã ngược sang địa chỉ tiếng Việt.
 */
public class MapPickerActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_LAT = "extra_initial_lat";
    public static final String EXTRA_INITIAL_LNG = "extra_initial_lng";
    public static final String EXTRA_INITIAL_ADDRESS = "extra_initial_address";
    public static final String EXTRA_TITLE = "extra_title";

    public static final String RESULT_ADDRESS = "result_address";
    public static final String RESULT_LAT = "result_lat";
    public static final String RESULT_LNG = "result_lng";
    public static final String RESULT_GEOHASH = "result_geohash";

    private ActivityMapPickerBinding binding;
    private final AtomicInteger geocodeGeneration = new AtomicInteger(0);

    private double selectedLat = LocationHelper.DEFAULT_LAT;
    private double selectedLng = LocationHelper.DEFAULT_LNG;
    private String selectedAddress = "";
    private String selectedGeohash = "";
    private boolean hasValidInitialCoords = false;
    private long ignoreScrollUntilMs = 0L;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (LocationHelper.hasLocationPermission(this)) {
                    moveToCurrentGps(true);
                } else {
                    FixNowToast.showWarning(this, R.string.perm_location_denied);
                }
            });

    @NonNull
    public static Intent createIntent(@NonNull Context context,
                                      double initialLat,
                                      double initialLng,
                                      @Nullable String initialAddress) {
        Intent intent = new Intent(context, MapPickerActivity.class);
        if (isValidCoords(initialLat, initialLng)) {
            intent.putExtra(EXTRA_INITIAL_LAT, initialLat);
            intent.putExtra(EXTRA_INITIAL_LNG, initialLng);
        }
        if (initialAddress != null && !initialAddress.trim().isEmpty()) {
            intent.putExtra(EXTRA_INITIAL_ADDRESS, initialAddress.trim());
        }
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMapPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        readIntentExtras();
        setupToolbarAndActions();
        setupInteractiveMap();

        if (hasValidInitialCoords) {
            updateCoordinateLabel(selectedLat, selectedLng);
            resolveCenterAddress(selectedLat, selectedLng);
        } else if (LocationHelper.hasLocationPermission(this)) {
            moveToCurrentGps(false);
        } else {
            updateCoordinateLabel(selectedLat, selectedLng);
            resolveCenterAddress(selectedLat, selectedLng);
        }
    }

    private void readIntentExtras() {
        Intent intent = getIntent();
        if (intent == null) {
            return;
        }
        String customTitle = intent.getStringExtra(EXTRA_TITLE);
        if (customTitle != null && !customTitle.trim().isEmpty()) {
            binding.toolbarMapPicker.setTitle(customTitle.trim());
        }
        double lat = intent.getDoubleExtra(EXTRA_INITIAL_LAT, 0.0);
        double lng = intent.getDoubleExtra(EXTRA_INITIAL_LNG, 0.0);
        if (isValidCoords(lat, lng)) {
            selectedLat = lat;
            selectedLng = lng;
            hasValidInitialCoords = true;
        }
        String initAddr = intent.getStringExtra(EXTRA_INITIAL_ADDRESS);
        if (initAddr != null && !initAddr.trim().isEmpty()) {
            selectedAddress = initAddr.trim();
            binding.tvPickedAddress.setText(selectedAddress);
        }
    }

    private void setupToolbarAndActions() {
        binding.toolbarMapPicker.setNavigationOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
            UiMotionHelper.applyBackTransition(this);
        });

        UiMotionHelper.attachPressScale(binding.btnConfirmLocation);
        UiMotionHelper.attachPressScale(binding.btnPickerMyLocation);

        binding.btnPickerMyLocation.setOnClickListener(v -> {
            if (LocationHelper.hasLocationPermission(this)) {
                moveToCurrentGps(true);
            } else {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            }
        });

        binding.btnMapSearch.setOnClickListener(v -> performSearchJump());
        binding.etMapSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearchJump();
                return true;
            }
            return false;
        });

        binding.btnConfirmLocation.setOnClickListener(v -> confirmAndFinish());
    }

    private void setupInteractiveMap() {
        OsmMapHelper.setupMapView(binding.mapViewPicker, selectedLat, selectedLng, 16.0);

        // Hỗ trợ chạm trực tiếp vào bất kỳ điểm nào trên bản đồ để đưa ghim tới đó
        MapEventsOverlay tapOverlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                if (p == null) {
                    return false;
                }
                animatePinBounce();
                ignoreScrollUntilMs = SystemClock.uptimeMillis() + 900L;
                binding.mapViewPicker.getController().animateTo(p);
                selectedLat = p.getLatitude();
                selectedLng = p.getLongitude();
                updateCoordinateLabel(selectedLat, selectedLng);
                resolveCenterAddress(selectedLat, selectedLng);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return singleTapConfirmedHelper(p);
            }
        });
        binding.mapViewPicker.getOverlays().add(tapOverlay);

        // Hỗ trợ kéo/di chuyển bản đồ dưới ghim tâm cố định (debounce 450ms để tránh spam API)
        binding.mapViewPicker.addMapListener(new DelayedMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                onMapCameraSettled();
                return false;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                return false;
            }
        }, 450));
    }

    private void onMapCameraSettled() {
        if (binding == null || binding.mapViewPicker == null || isFinishing() || isDestroyed()) {
            return;
        }
        if (SystemClock.uptimeMillis() < ignoreScrollUntilMs) {
            return;
        }
        IGeoPoint center = binding.mapViewPicker.getMapCenter();
        if (center == null) {
            return;
        }
        double lat = center.getLatitude();
        double lng = center.getLongitude();
        if (!isValidCoords(lat, lng)) {
            return;
        }
        // Bỏ qua nếu di chuyển cực nhỏ (< 3m)
        if (Math.abs(lat - selectedLat) < 0.00003 && Math.abs(lng - selectedLng) < 0.00003
                && !selectedAddress.isEmpty()) {
            return;
        }
        selectedLat = lat;
        selectedLng = lng;
        animatePinBounce();
        updateCoordinateLabel(lat, lng);
        resolveCenterAddress(lat, lng);
    }

    private void performSearchJump() {
        String query = binding.etMapSearch.getText() != null
                ? binding.etMapSearch.getText().toString().trim()
                : "";
        if (query.isEmpty()) {
            return;
        }
        hideKeyboard();
        binding.btnMapSearch.setEnabled(false);
        binding.pbPickedAddress.setVisibility(View.VISIBLE);

        AddressGeocoderHelper.forwardGeocode(this, query, 0.0, 0.0, result -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            binding.btnMapSearch.setEnabled(true);
            binding.pbPickedAddress.setVisibility(View.GONE);
            if (result.coordinatesResolved && isValidCoords(result.lat, result.lng)) {
                selectedLat = result.lat;
                selectedLng = result.lng;
                ignoreScrollUntilMs = SystemClock.uptimeMillis() + 900L;
                binding.mapViewPicker.getController().setZoom(16.0);
                binding.mapViewPicker.getController().animateTo(new GeoPoint(result.lat, result.lng));
                updateCoordinateLabel(result.lat, result.lng);
                resolveCenterAddress(result.lat, result.lng);
            } else {
                FixNowToast.showWarning(this, R.string.map_picker_not_found);
            }
        });
    }

    private void moveToCurrentGps(boolean showToast) {
        binding.pbPickedAddress.setVisibility(View.VISIBLE);
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            selectedLat = latitude;
            selectedLng = longitude;
            ignoreScrollUntilMs = SystemClock.uptimeMillis() + 900L;
            binding.mapViewPicker.getController().setZoom(16.0);
            binding.mapViewPicker.getController().animateTo(new GeoPoint(latitude, longitude));
            updateCoordinateLabel(latitude, longitude);
            resolveCenterAddress(latitude, longitude);
            if (showToast && !isFallback) {
                FixNowToast.showInfo(this, R.string.customer_locate_me_toast);
            }
        });
    }

    private void resolveCenterAddress(double lat, double lng) {
        final int token = geocodeGeneration.incrementAndGet();
        binding.pbPickedAddress.setVisibility(View.VISIBLE);
        binding.tvPickedAddress.setText(R.string.map_picker_resolving);

        AddressGeocoderHelper.reverseGeocode(this, lat, lng, result -> {
            if (isFinishing() || isDestroyed() || geocodeGeneration.get() != token) {
                return;
            }
            binding.pbPickedAddress.setVisibility(View.GONE);
            selectedLat = result.lat;
            selectedLng = result.lng;
            selectedAddress = result.addressText;
            selectedGeohash = result.geohash;
            binding.tvPickedAddress.setText(selectedAddress);
            updateCoordinateLabel(selectedLat, selectedLng);
        });
    }

    private void confirmAndFinish() {
        String finalAddress = !selectedAddress.isEmpty()
                ? selectedAddress
                : AddressGeocoderHelper.formatCoordinateFallback(selectedLat, selectedLng);
        String finalGeohash = !selectedGeohash.isEmpty()
                ? selectedGeohash
                : (isValidCoords(selectedLat, selectedLng)
                        ? RepairRepository.computeGeoHash(selectedLat, selectedLng)
                        : "");

        Intent data = new Intent();
        data.putExtra(RESULT_ADDRESS, finalAddress);
        data.putExtra(RESULT_LAT, selectedLat);
        data.putExtra(RESULT_LNG, selectedLng);
        data.putExtra(RESULT_GEOHASH, finalGeohash);
        setResult(RESULT_OK, data);
        finish();
        UiMotionHelper.applyBackTransition(this);
    }

    private void updateCoordinateLabel(double lat, double lng) {
        binding.tvPickedCoords.setText(String.format(Locale.US, "Tọa độ: %.5f, %.5f", lat, lng));
    }

    private void animatePinBounce() {
        if (binding == null || binding.ivCenterPin == null) {
            return;
        }
        binding.ivCenterPin.animate().cancel();
        binding.ivCenterPin.animate()
                .translationYBy(-10f)
                .setDuration(90)
                .withEndAction(() -> {
                    if (binding != null && binding.ivCenterPin != null) {
                        binding.ivCenterPin.animate()
                                .translationY(-dpToPx(19))
                                .setDuration(130)
                                .start();
                    }
                })
                .start();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    private float dpToPx(int dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    public static boolean isValidCoords(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90.0 && lat <= 90.0
                && lng >= -180.0 && lng <= 180.0
                && (lat != 0.0 || lng != 0.0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null && binding.mapViewPicker != null) {
            binding.mapViewPicker.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding != null && binding.mapViewPicker != null) {
            binding.mapViewPicker.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        if (binding != null && binding.mapViewPicker != null) {
            binding.mapViewPicker.onDetach();
        }
        super.onDestroy();
    }
}
