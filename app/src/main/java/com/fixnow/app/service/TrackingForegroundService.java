package com.fixnow.app.service;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.fixnow.app.R;
import com.fixnow.app.ui.technician.ActiveJobProgressActivity;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.firestore.FirebaseFirestore;

public class TrackingForegroundService extends Service {

    public static final String ACTION_START = "com.fixnow.app.service.START_TRACKING";
    public static final String ACTION_STOP = "com.fixnow.app.service.STOP_TRACKING";
    public static final String EXTRA_REQUEST_ID = "extra_request_id";
    public static final String EXTRA_TECH_ID = "extra_tech_id";

    private static final String CHANNEL_ID = "fixnow_tracking_channel";
    private static final int NOTIFICATION_ID = 2026;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;

    private String requestId;
    private String techId;
    private double lastLat = 0;
    private double lastLng = 0;

    public static void startTracking(Context context, String requestId, String techId) {
        Intent intent = new Intent(context, TrackingForegroundService.class);
        intent.setAction(ACTION_START);
        intent.putExtra(EXTRA_REQUEST_ID, requestId);
        intent.putExtra(EXTRA_TECH_ID, techId);
        ContextCompat.startForegroundService(context, intent);
    }

    public static void stopTracking(Context context) {
        Intent intent = new Intent(context, TrackingForegroundService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_START.equals(action)) {
                this.requestId = intent.getStringExtra(EXTRA_REQUEST_ID);
                this.techId = intent.getStringExtra(EXTRA_TECH_ID);
                startForegroundServiceWithNotification();
                startLocationUpdates();
            } else if (ACTION_STOP.equals(action)) {
                stopLocationUpdates();
                stopForeground(true);
                stopSelf();
            }
        }
        return START_NOT_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notify_tracking_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notify_tracking_channel_desc));
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundServiceWithNotification() {
        Intent tapIntent = new Intent(this, ActiveJobProgressActivity.class);
        if (requestId != null && !requestId.trim().isEmpty()) {
            tapIntent.putExtra(EXTRA_REQUEST_ID, requestId.trim());
            tapIntent.putExtra("requestId", requestId.trim());
        }
        tapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent contentIntent = PendingIntent.getActivity(
                this,
                NOTIFICATION_ID,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.notify_tracking_title))
                .setContentText(getString(R.string.notify_tracking_text))
                .setSmallIcon(R.drawable.ic_fixnow_notification)
                .setColor(ContextCompat.getColor(this, R.color.primary))
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        if (!LocationHelper.hasLocationPermission(this)) {
            return;
        }

        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000)
                .setMinUpdateIntervalMillis(5000)
                .setMinUpdateDistanceMeters(15.0f)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null) return;
                for (Location location : locationResult.getLocations()) {
                    if (location != null) {
                        handleNewLocation(location.getLatitude(), location.getLongitude());
                    }
                }
            }
        };

        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
        } catch (Exception ignored) {
        }
    }

    private void handleNewLocation(double lat, double lng) {
        boolean shouldUpdate = false;
        if (lastLat == 0 && lastLng == 0) {
            shouldUpdate = true;
        } else {
            double distance = LocationHelper.distanceInMeters(lastLat, lastLng, lat, lng);
            if (distance >= 15.0) {
                shouldUpdate = true;
            }
        }

        if (shouldUpdate) {
            lastLat = lat;
            lastLng = lng;
            if (requestId != null && !requestId.isEmpty()) {
                FirebaseFirestore.getInstance()
                        .collection(Constants.COLLECTION_YEU_CAU)
                        .document(requestId)
                        .update(
                                "viDoThoHienTai", lat,
                                "kinhDoThoHienTai", lng,
                                "ngayCapNhat", System.currentTimeMillis()
                        );
            }
        }
    }

    private void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopLocationUpdates();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
