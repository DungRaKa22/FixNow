package com.fixnow.app.ui.common;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Local persistent inbox for in-app FixNow notifications (quotes, status updates, nearby jobs).
 * Persisted via SharedPreferences + Gson JSON, capped at 30 most recent items.
 */
public final class NotificationInboxStore {

    public static final int MAX_ITEMS = 30;

    static final String PREFS_NAME = "fixnow_notification_inbox";
    static final String KEY_ITEMS_JSON = "items_json";
    private static final long DEDUP_WINDOW_MS = 3_000L;

    private static final Object LOCK = new Object();
    private static final Gson GSON = new Gson();

    private NotificationInboxStore() {
        // Utility class
    }

    @Keep
    public static class NotificationItem {
        public final String id;
        public final String title;
        public final String message;
        public final String type;
        public final String targetRequestId;
        public final long timestamp;
        public boolean read;

        public NotificationItem(
                @NonNull String id,
                @NonNull String title,
                @NonNull String message,
                @NonNull String type,
                @Nullable String targetRequestId,
                long timestamp,
                boolean read
        ) {
            this.id = id;
            this.title = title;
            this.message = message;
            this.type = type;
            this.targetRequestId = targetRequestId;
            this.timestamp = timestamp;
            this.read = read;
        }
    }

    public static void addNotification(
            @Nullable Context context,
            @Nullable String title,
            @Nullable String message,
            @Nullable String type,
            @Nullable String targetRequestId
    ) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return;
        }
        addNotification(prefs, title, message, type, targetRequestId, System.currentTimeMillis());
    }

    @NonNull
    public static List<NotificationItem> getNotifications(@Nullable Context context) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return Collections.emptyList();
        }
        return getNotifications(prefs);
    }

    public static int getUnreadCount(@Nullable Context context) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return 0;
        }
        return getUnreadCount(prefs);
    }

    public static void markAllRead(@Nullable Context context) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return;
        }
        markAllRead(prefs);
    }

    public static void markRead(@Nullable Context context, @Nullable String notificationId) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return;
        }
        markRead(prefs, notificationId);
    }

    public static void clearAll(@Nullable Context context) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return;
        }
        clearAll(prefs);
    }

    /**
     * Used by system notification alerts to avoid creating duplicate inbox items when a
     * matching in-app banner was just shown, while enriching the item with targetRequestId.
     */
    static void upsertRecentNotification(
            @Nullable Context context,
            @Nullable String title,
            @Nullable String message,
            @Nullable String type,
            @Nullable String targetRequestId
    ) {
        SharedPreferences prefs = getPrefs(context);
        if (prefs == null) {
            return;
        }
        upsertRecentNotification(prefs, title, message, type, targetRequestId, System.currentTimeMillis());
    }

    static void addNotification(
            @Nullable SharedPreferences prefs,
            @Nullable String title,
            @Nullable String message,
            @Nullable String type,
            @Nullable String targetRequestId,
            long timestamp
    ) {
        if (prefs == null) {
            return;
        }
        String safeTitle = safeTrim(title);
        String safeMessage = safeTrim(message);
        if (safeTitle.isEmpty() && safeMessage.isEmpty()) {
            return;
        }
        String safeType = normalizeType(type);
        String safeRequestId = normalizeOptionalId(targetRequestId);

        synchronized (LOCK) {
            List<NotificationItem> items = readItemsLocked(prefs);
            NotificationItem item = new NotificationItem(
                    UUID.randomUUID().toString(),
                    safeTitle,
                    safeMessage,
                    safeType,
                    safeRequestId,
                    timestamp,
                    false
            );
            items.add(0, item);
            trimToCap(items);
            writeItemsLocked(prefs, items);
        }
    }

    static void upsertRecentNotification(
            @Nullable SharedPreferences prefs,
            @Nullable String title,
            @Nullable String message,
            @Nullable String type,
            @Nullable String targetRequestId,
            long timestamp
    ) {
        if (prefs == null) {
            return;
        }
        String safeTitle = safeTrim(title);
        String safeMessage = safeTrim(message);
        if (safeTitle.isEmpty() && safeMessage.isEmpty()) {
            return;
        }
        String safeType = normalizeType(type);
        String safeRequestId = normalizeOptionalId(targetRequestId);

        synchronized (LOCK) {
            List<NotificationItem> items = readItemsLocked(prefs);
            if (!items.isEmpty()) {
                NotificationItem latest = items.get(0);
                boolean withinWindow = Math.abs(timestamp - latest.timestamp) <= DEDUP_WINDOW_MS;
                boolean sameContent = safeTitle.equals(latest.title) && safeMessage.equals(latest.message);
                if (withinWindow && sameContent) {
                    if (latest.targetRequestId == null && safeRequestId != null) {
                        items.set(0, new NotificationItem(
                                latest.id,
                                latest.title,
                                latest.message,
                                latest.type,
                                safeRequestId,
                                latest.timestamp,
                                latest.read
                        ));
                        writeItemsLocked(prefs, items);
                    }
                    return;
                }
            }
            NotificationItem item = new NotificationItem(
                    UUID.randomUUID().toString(),
                    safeTitle,
                    safeMessage,
                    safeType,
                    safeRequestId,
                    timestamp,
                    false
            );
            items.add(0, item);
            trimToCap(items);
            writeItemsLocked(prefs, items);
        }
    }

    @NonNull
    static List<NotificationItem> getNotifications(@Nullable SharedPreferences prefs) {
        if (prefs == null) {
            return Collections.emptyList();
        }
        synchronized (LOCK) {
            return new ArrayList<>(readItemsLocked(prefs));
        }
    }

    static int getUnreadCount(@Nullable SharedPreferences prefs) {
        if (prefs == null) {
            return 0;
        }
        synchronized (LOCK) {
            List<NotificationItem> items = readItemsLocked(prefs);
            int count = 0;
            for (NotificationItem item : items) {
                if (!item.read) {
                    count++;
                }
            }
            return count;
        }
    }

    static void markAllRead(@Nullable SharedPreferences prefs) {
        if (prefs == null) {
            return;
        }
        synchronized (LOCK) {
            List<NotificationItem> items = readItemsLocked(prefs);
            boolean changed = false;
            for (NotificationItem item : items) {
                if (!item.read) {
                    item.read = true;
                    changed = true;
                }
            }
            if (changed) {
                writeItemsLocked(prefs, items);
            }
        }
    }

    static void markRead(@Nullable SharedPreferences prefs, @Nullable String notificationId) {
        if (prefs == null || notificationId == null || notificationId.trim().isEmpty()) {
            return;
        }
        synchronized (LOCK) {
            List<NotificationItem> items = readItemsLocked(prefs);
            boolean changed = false;
            for (NotificationItem item : items) {
                if (notificationId.equals(item.id) && !item.read) {
                    item.read = true;
                    changed = true;
                    break;
                }
            }
            if (changed) {
                writeItemsLocked(prefs, items);
            }
        }
    }

    static void clearAll(@Nullable SharedPreferences prefs) {
        if (prefs == null) {
            return;
        }
        synchronized (LOCK) {
            prefs.edit().remove(KEY_ITEMS_JSON).apply();
        }
    }

    @Nullable
    private static SharedPreferences getPrefs(@Nullable Context context) {
        if (context == null) {
            return null;
        }
        Context appContext = context.getApplicationContext();
        Context target = appContext != null ? appContext : context;
        return target.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    private static List<NotificationItem> readItemsLocked(@NonNull SharedPreferences prefs) {
        String rawJson = prefs.getString(KEY_ITEMS_JSON, null);
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new ArrayList<>();
        }
        List<NotificationItem> result = new ArrayList<>();
        try {
            JsonElement root = JsonParser.parseString(rawJson);
            if (!root.isJsonArray()) {
                return result;
            }
            JsonArray array = root.getAsJsonArray();
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject obj = element.getAsJsonObject();
                String id = getStringField(obj, "id", UUID.randomUUID().toString());
                String title = getStringField(obj, "title", "");
                String message = getStringField(obj, "message", "");
                String type = normalizeType(getStringField(obj, "type", "INFO"));
                String targetRequestId = normalizeOptionalId(getNullableStringField(obj, "targetRequestId"));
                long timestamp = getLongField(obj, "timestamp", 0L);
                boolean read = getBooleanField(obj, "read", false);
                result.add(new NotificationItem(id, title, message, type, targetRequestId, timestamp, read));
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        trimToCap(result);
        return result;
    }

    private static void writeItemsLocked(
            @NonNull SharedPreferences prefs,
            @NonNull List<NotificationItem> items
    ) {
        JsonArray array = new JsonArray();
        for (NotificationItem item : items) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", item.id);
            obj.addProperty("title", item.title);
            obj.addProperty("message", item.message);
            obj.addProperty("type", item.type);
            if (item.targetRequestId != null) {
                obj.addProperty("targetRequestId", item.targetRequestId);
            }
            obj.addProperty("timestamp", item.timestamp);
            obj.addProperty("read", item.read);
            array.add(obj);
        }
        prefs.edit().putString(KEY_ITEMS_JSON, GSON.toJson(array)).apply();
    }

    private static void trimToCap(@NonNull List<NotificationItem> items) {
        while (items.size() > MAX_ITEMS) {
            items.remove(items.size() - 1);
        }
    }

    @NonNull
    private static String safeTrim(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @NonNull
    private static String normalizeType(@Nullable String type) {
        String trimmed = safeTrim(type);
        return trimmed.isEmpty() ? "INFO" : trimmed.toUpperCase(java.util.Locale.ROOT);
    }

    @Nullable
    private static String normalizeOptionalId(@Nullable String id) {
        String trimmed = safeTrim(id);
        return trimmed.isEmpty() ? null : trimmed;
    }

    @NonNull
    private static String getStringField(@NonNull JsonObject obj, @NonNull String key, @NonNull String fallback) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return fallback;
        }
        try {
            return el.getAsString();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    @Nullable
    private static String getNullableStringField(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        try {
            return el.getAsString();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static long getLongField(@NonNull JsonObject obj, @NonNull String key, long fallback) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return fallback;
        }
        try {
            return el.getAsLong();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static boolean getBooleanField(@NonNull JsonObject obj, @NonNull String key, boolean fallback) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return fallback;
        }
        try {
            return el.getAsBoolean();
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
