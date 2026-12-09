package com.fixnow.app.ui.common;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.R;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.utils.AddressGeocoderHelper;
import com.fixnow.app.utils.LocationHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

/**
 * Hộp thoại dùng chung giúp người dùng (Khách hàng, Chủ trọ, Thợ) đặt hoặc cập nhật
 * Địa chỉ gốc bằng cách lấy từ GPS hiện tại hoặc nhập tay và tự động giải mã tọa độ.
 */
public final class BaseAddressDialogHelper {

    public interface OnAddressSavedListener {
        void onAddressSaved(@NonNull String addressText, double lat, double lng, @NonNull String geohash);
    }

    public static final class Session {
        private final AppCompatActivity activity;
        private final AlertDialog dialog;
        private final TextInputLayout tilAddress;
        private final TextInputEditText etAddress;
        private final MaterialButton btnUseGps;
        private final MaterialButton btnPickMap;
        private final ProgressBar pbGps;
        private final TextView tvCoordStatus;

        private double selectedLat;
        private double selectedLng;
        private String lastGpsResolvedText = "";
        private boolean isBusy = false;

        private Session(@NonNull AppCompatActivity activity,
                        @NonNull AlertDialog dialog,
                        @NonNull TextInputLayout tilAddress,
                        @NonNull TextInputEditText etAddress,
                        @NonNull MaterialButton btnUseGps,
                        @NonNull MaterialButton btnPickMap,
                        @NonNull ProgressBar pbGps,
                        @NonNull TextView tvCoordStatus,
                        @Nullable String initialAddress,
                        double initialLat,
                        double initialLng) {
            this.activity = activity;
            this.dialog = dialog;
            this.tilAddress = tilAddress;
            this.etAddress = etAddress;
            this.btnUseGps = btnUseGps;
            this.btnPickMap = btnPickMap;
            this.pbGps = pbGps;
            this.tvCoordStatus = tvCoordStatus;
            this.selectedLat = initialLat;
            this.selectedLng = initialLng;

            if (initialAddress != null && !initialAddress.trim().isEmpty()) {
                String trimmed = initialAddress.trim();
                this.etAddress.setText(trimmed);
                this.etAddress.setSelection(trimmed.length());
                if (isValidCoords(initialLat, initialLng)) {
                    this.lastGpsResolvedText = trimmed;
                }
            }
            updateCoordStatus();
        }

        public boolean isShowing() {
            return dialog.isShowing();
        }

        public void dismiss() {
            if (dialog.isShowing()) {
                dialog.dismiss();
            }
        }

        public double getSelectedLat() {
            return selectedLat;
        }

        public double getSelectedLng() {
            return selectedLng;
        }

        @NonNull
        public String getCurrentInputText() {
            return etAddress.getText() != null ? etAddress.getText().toString().trim() : "";
        }

        public void applyPickedLocation(@Nullable String addressText, double lat, double lng) {
            if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                return;
            }
            String clean = addressText != null ? addressText.trim() : "";
            selectedLat = lat;
            selectedLng = lng;
            lastGpsResolvedText = clean;
            tilAddress.setError(null);
            etAddress.setText(clean);
            etAddress.setSelection(clean.length());
            updateCoordStatus();
        }

        public void fetchGpsNow() {
            if (activity.isFinishing() || activity.isDestroyed() || isBusy) {
                return;
            }
            setBusy(true);
            tvCoordStatus.setText(R.string.base_address_fetching_gps);
            LocationHelper.getCurrentLocation(activity, (latitude, longitude, isFallback) -> {
                if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                    return;
                }
                AddressGeocoderHelper.reverseGeocode(activity, latitude, longitude, result -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                        return;
                    }
                    setBusy(false);
                    selectedLat = result.lat;
                    selectedLng = result.lng;
                    lastGpsResolvedText = result.addressText;
                    tilAddress.setError(null);
                    etAddress.setText(result.addressText);
                    etAddress.setSelection(result.addressText.length());
                    updateCoordStatus();
                });
            });
        }

        private void submit(@NonNull OnAddressSavedListener listener) {
            if (isBusy) {
                return;
            }
            String raw = etAddress.getText() != null ? etAddress.getText().toString().trim() : "";
            if (raw.isEmpty()) {
                tilAddress.setError(activity.getString(R.string.base_address_empty_error));
                return;
            }
            tilAddress.setError(null);
            final String finalText = raw.length() > 300 ? raw.substring(0, 300) : raw;

            boolean matchesResolvedText = !TextUtils.isEmpty(lastGpsResolvedText)
                    && finalText.equals(lastGpsResolvedText)
                    && isValidCoords(selectedLat, selectedLng);

            if (matchesResolvedText) {
                String geohash = RepairRepository.computeGeoHash(selectedLat, selectedLng);
                dialog.dismiss();
                listener.onAddressSaved(finalText, selectedLat, selectedLng, geohash);
                return;
            }

            setBusy(true);
            AddressGeocoderHelper.forwardGeocode(activity, finalText, selectedLat, selectedLng, result -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                setBusy(false);
                if (dialog.isShowing()) {
                    dialog.dismiss();
                }
                listener.onAddressSaved(result.addressText, result.lat, result.lng, result.geohash);
            });
        }

        private void setBusy(boolean busy) {
            this.isBusy = busy;
            pbGps.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnUseGps.setEnabled(!busy);
            btnPickMap.setEnabled(!busy);
            etAddress.setEnabled(!busy);
            Button positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveBtn != null) {
                positiveBtn.setEnabled(!busy);
            }
        }

        private void updateCoordStatus() {
            if (isValidCoords(selectedLat, selectedLng)) {
                tvCoordStatus.setText(String.format(
                        Locale.US,
                        activity.getString(R.string.base_address_coord_ready),
                        selectedLat,
                        selectedLng
                ));
            } else {
                tvCoordStatus.setText(R.string.base_address_coord_pending);
            }
        }
    }

    private BaseAddressDialogHelper() {
    }

    @NonNull
    public static Session show(@NonNull AppCompatActivity activity,
                               @Nullable String currentAddress,
                               double currentLat,
                               double currentLng,
                               @NonNull Runnable onRequestLocationPermission,
                               @NonNull OnAddressSavedListener listener) {
        return show(activity, currentAddress, currentLat, currentLng, onRequestLocationPermission, null, listener);
    }

    @NonNull
    public static Session show(@NonNull AppCompatActivity activity,
                               @Nullable String currentAddress,
                               double currentLat,
                               double currentLng,
                               @NonNull Runnable onRequestLocationPermission,
                               @Nullable Runnable onPickOnMap,
                               @NonNull OnAddressSavedListener listener) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_base_address, null);
        TextInputLayout tilAddress = view.findViewById(R.id.tilDialogBaseAddress);
        TextInputEditText etAddress = view.findViewById(R.id.etDialogBaseAddress);
        MaterialButton btnUseGps = view.findViewById(R.id.btnDialogUseGps);
        MaterialButton btnPickMap = view.findViewById(R.id.btnDialogPickMap);
        ProgressBar pbGps = view.findViewById(R.id.pbDialogGps);
        TextView tvCoordStatus = view.findViewById(R.id.tvDialogCoordStatus);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.base_address_dialog_title)
                .setView(view)
                .setPositiveButton(R.string.base_address_dialog_save, null)
                .setNegativeButton(R.string.forgot_password_cancel, null)
                .create();

        Session session = new Session(
                activity,
                dialog,
                tilAddress,
                etAddress,
                btnUseGps,
                btnPickMap,
                pbGps,
                tvCoordStatus,
                currentAddress,
                currentLat,
                currentLng
        );

        btnUseGps.setOnClickListener(v -> {
            if (LocationHelper.hasLocationPermission(activity)) {
                session.fetchGpsNow();
            } else {
                onRequestLocationPermission.run();
            }
        });

        if (onPickOnMap != null) {
            btnPickMap.setVisibility(View.VISIBLE);
            btnPickMap.setOnClickListener(v -> onPickOnMap.run());
        } else {
            btnPickMap.setVisibility(View.GONE);
        }

        dialog.setOnShowListener(d -> {
            Button positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveBtn != null) {
                positiveBtn.setOnClickListener(v -> session.submit(listener));
            }
        });

        dialog.show();
        return session;
    }

    private static boolean isValidCoords(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90.0 && lat <= 90.0
                && lng >= -180.0 && lng <= 180.0
                && (lat != 0.0 || lng != 0.0);
    }
}
