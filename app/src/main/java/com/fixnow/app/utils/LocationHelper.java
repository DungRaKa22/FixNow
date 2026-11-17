package com.fixnow.app.utils;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

public class LocationHelper {

    // Vị trí mặc định khi người dùng từ chối cấp quyền GPS hoặc thiết bị tắt định vị (Cầu Giấy, Hà Nội)
    public static final double DEFAULT_LAT = 21.036237;
    public static final double DEFAULT_LNG = 105.790583;

    public interface LocationResultCallback {
        void onLocationResult(double latitude, double longitude, boolean isFallback);
    }

    public static boolean hasLocationPermission(Context context) {
        if (context == null) return false;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public static void getCurrentLocation(Context context, LocationResultCallback callback) {
        if (context == null || callback == null) return;

        // Review Focus #2: Kiểm tra quyền vị trí GPS. Nếu người dùng từ chối, ứng dụng KHÔNG crash mà dùng tọa độ dự phòng
        if (!hasLocationPermission(context)) {
            callback.onLocationResult(DEFAULT_LAT, DEFAULT_LNG, true);
            return;
        }

        try {
            FusedLocationProviderClient fusedClient = LocationServices.getFusedLocationProviderClient(context);
            CancellationTokenSource cts = new CancellationTokenSource();

            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            callback.onLocationResult(location.getLatitude(), location.getLongitude(), false);
                        } else {
                            // Thử lấy vị trí cuối cùng được lưu
                            fusedClient.getLastLocation().addOnSuccessListener(lastLoc -> {
                                if (lastLoc != null) {
                                    callback.onLocationResult(lastLoc.getLatitude(), lastLoc.getLongitude(), false);
                                } else {
                                    callback.onLocationResult(DEFAULT_LAT, DEFAULT_LNG, true);
                                }
                            }).addOnFailureListener(e -> callback.onLocationResult(DEFAULT_LAT, DEFAULT_LNG, true));
                        }
                    })
                    .addOnFailureListener(e -> callback.onLocationResult(DEFAULT_LAT, DEFAULT_LNG, true));
        } catch (Exception e) {
            callback.onLocationResult(DEFAULT_LAT, DEFAULT_LNG, true);
        }
    }

    public static double distanceInMeters(double lat1, double lng1, double lat2, double lng2) {
        float[] results = new float[1];
        Location.distanceBetween(lat1, lng1, lat2, lng2, results);
        return results[0];
    }
}
