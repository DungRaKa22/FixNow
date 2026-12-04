package com.fixnow.app.ui.common;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.fixnow.app.R;
import com.fixnow.app.ui.customer.CustomerMainActivity;
import com.fixnow.app.ui.customer.RequestTrackingActivity;
import com.fixnow.app.ui.technician.TechnicianMainActivity;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Branded Android system notification helper for FixNow alerts
 * (new quotes, request status transitions, and nearby jobs).
 */
public final class FixNowNotificationHelper {

    public static final String ALERTS_CHANNEL_ID = "fixnow_alerts_channel";
    private static final AtomicInteger NOTIFICATION_ID_GENERATOR = new AtomicInteger(3100);

    private FixNowNotificationHelper() {
        // Utility class
    }

    public static void ensureAlertChannel(@Nullable Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        Context appContext = context.getApplicationContext();
        Context target = appContext != null ? appContext : context;
        NotificationManager manager = target.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel existing = manager.getNotificationChannel(ALERTS_CHANNEL_ID);
        if (existing != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                ALERTS_CHANNEL_ID,
                target.getString(R.string.notify_channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription(target.getString(R.string.notify_channel_alerts_desc));
        channel.enableVibration(true);
        channel.enableLights(true);
        manager.createNotificationChannel(channel);
    }

    public static void postQuoteAlert(
            @Nullable Context context,
            @Nullable String requestId,
            @Nullable String title,
            @Nullable String message
    ) {
        if (context == null) {
            return;
        }
        NotificationInboxStore.upsertRecentNotification(context, title, message, FixNowBanner.Type.QUOTE.name(), requestId);
        Intent intent = buildRequestTrackingIntent(context, requestId);
        postAlertNotification(context, intent, title, message, stableNotificationId("quote", requestId));
    }

    public static void postStatusAlert(
            @Nullable Context context,
            @Nullable String requestId,
            @Nullable String title,
            @Nullable String message
    ) {
        if (context == null) {
            return;
        }
        NotificationInboxStore.upsertRecentNotification(context, title, message, FixNowBanner.Type.SUCCESS.name(), requestId);
        Intent intent = buildRequestTrackingIntent(context, requestId);
        postAlertNotification(context, intent, title, message, stableNotificationId("status", requestId));
    }

    public static void postNearbyJobAlert(
            @Nullable Context context,
            @Nullable String title,
            @Nullable String message
    ) {
        if (context == null) {
            return;
        }
        NotificationInboxStore.upsertRecentNotification(context, title, message, FixNowBanner.Type.JOB.name(), null);
        Intent intent = new Intent(context, TechnicianMainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        postAlertNotification(context, intent, title, message, NOTIFICATION_ID_GENERATOR.incrementAndGet());
    }

    @NonNull
    private static Intent buildRequestTrackingIntent(@NonNull Context context, @Nullable String requestId) {
        Intent intent;
        if (requestId != null && !requestId.trim().isEmpty()) {
            intent = new Intent(context, RequestTrackingActivity.class);
            intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, requestId.trim());
        } else {
            intent = new Intent(context, CustomerMainActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return intent;
    }

    private static void postAlertNotification(
            @NonNull Context context,
            @NonNull Intent contentIntent,
            @Nullable String title,
            @Nullable String message,
            int notificationId
    ) {
        String safeTitle = title != null ? title.trim() : "";
        String safeMessage = message != null ? message.trim() : "";
        if (safeTitle.isEmpty() && safeMessage.isEmpty()) {
            return;
        }

        ensureAlertChannel(context);

        if (!hasNotificationPermission(context)) {
            return;
        }

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                contentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_fixnow_notification)
                .setColor(ContextCompat.getColor(context, R.color.primary))
                .setContentTitle(safeTitle.isEmpty() ? context.getString(R.string.app_name) : safeTitle)
                .setContentText(safeMessage)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(safeMessage))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build());
        } catch (SecurityException ignored) {
            // Permission revoked concurrently on Android 13+
        }
    }

    private static boolean hasNotificationPermission(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private static int stableNotificationId(@NonNull String prefix, @Nullable String requestId) {
        if (requestId == null || requestId.trim().isEmpty()) {
            return NOTIFICATION_ID_GENERATOR.incrementAndGet();
        }
        int hash = (prefix + ":" + requestId.trim()).hashCode() & 0x7fffffff;
        return 3000 + (hash % 50000);
    }
}
