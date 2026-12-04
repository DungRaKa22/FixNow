package com.fixnow.app.ui.common;

import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class NotificationInboxStoreTest {

    private InMemorySharedPreferences prefs;

    @Before
    public void setUp() {
        prefs = new InMemorySharedPreferences();
    }

    @Test
    public void addNotification_persistsNewestFirstAndTracksUnreadCount() {
        NotificationInboxStore.addNotification(prefs, "Báo giá #1", "Thợ A báo giá 200k", "QUOTE", "req-1", 1_000L);
        NotificationInboxStore.addNotification(prefs, "Cập nhật đơn", "Thợ đang di chuyển", "INFO", "req-2", 2_000L);

        List<NotificationInboxStore.NotificationItem> items = NotificationInboxStore.getNotifications(prefs);
        assertEquals(2, items.size());
        assertEquals(2, NotificationInboxStore.getUnreadCount(prefs));

        assertEquals("Cập nhật đơn", items.get(0).title);
        assertEquals("Thợ đang di chuyển", items.get(0).message);
        assertEquals("INFO", items.get(0).type);
        assertEquals("req-2", items.get(0).targetRequestId);
        assertEquals(2_000L, items.get(0).timestamp);
        assertFalse(items.get(0).read);
        assertNotNull(items.get(0).id);

        assertEquals("Báo giá #1", items.get(1).title);
        assertEquals("QUOTE", items.get(1).type);
        assertEquals("req-1", items.get(1).targetRequestId);
        assertFalse(items.get(1).read);
    }

    @Test
    public void addNotification_enforcesMaxCapOf30KeepingMostRecent() {
        for (int i = 1; i <= 35; i++) {
            NotificationInboxStore.addNotification(
                    prefs,
                    "Thông báo #" + i,
                    "Nội dung #" + i,
                    "JOB",
                    "req-" + i,
                    i * 1_000L
            );
        }

        List<NotificationInboxStore.NotificationItem> items = NotificationInboxStore.getNotifications(prefs);
        assertEquals(NotificationInboxStore.MAX_ITEMS, items.size());
        assertEquals(30, NotificationInboxStore.getUnreadCount(prefs));
        assertEquals("Thông báo #35", items.get(0).title);
        assertEquals("Thông báo #6", items.get(items.size() - 1).title);
    }

    @Test
    public void markAllRead_clearsUnreadCountAndPreservesItems() {
        NotificationInboxStore.addNotification(prefs, "T1", "M1", "QUOTE", "r1", 1_000L);
        NotificationInboxStore.addNotification(prefs, "T2", "M2", "SUCCESS", "r2", 2_000L);
        assertEquals(2, NotificationInboxStore.getUnreadCount(prefs));

        NotificationInboxStore.markAllRead(prefs);

        assertEquals(0, NotificationInboxStore.getUnreadCount(prefs));
        List<NotificationInboxStore.NotificationItem> items = NotificationInboxStore.getNotifications(prefs);
        assertEquals(2, items.size());
        assertTrue(items.get(0).read);
        assertTrue(items.get(1).read);
    }

    @Test
    public void markRead_marksSingleItemWithoutAffectingOthers() {
        NotificationInboxStore.addNotification(prefs, "T1", "M1", "QUOTE", "r1", 1_000L);
        NotificationInboxStore.addNotification(prefs, "T2", "M2", "JOB", null, 2_000L);

        List<NotificationInboxStore.NotificationItem> before = NotificationInboxStore.getNotifications(prefs);
        String firstId = before.get(0).id;

        NotificationInboxStore.markRead(prefs, firstId);

        assertEquals(1, NotificationInboxStore.getUnreadCount(prefs));
        List<NotificationInboxStore.NotificationItem> after = NotificationInboxStore.getNotifications(prefs);
        assertTrue(after.get(0).read);
        assertFalse(after.get(1).read);
    }

    @Test
    public void clearAll_removesAllItemsAndResetsUnreadCount() {
        NotificationInboxStore.addNotification(prefs, "T1", "M1", "INFO", null, 1_000L);
        assertEquals(1, NotificationInboxStore.getUnreadCount(prefs));

        NotificationInboxStore.clearAll(prefs);

        assertEquals(0, NotificationInboxStore.getUnreadCount(prefs));
        assertTrue(NotificationInboxStore.getNotifications(prefs).isEmpty());
    }

    @Test
    public void upsertRecentNotification_enrichesMatchingItemWithoutDuplicating() {
        NotificationInboxStore.addNotification(prefs, "Có báo giá mới", "Thợ A báo giá 220k", "QUOTE", null, 10_000L);
        NotificationInboxStore.upsertRecentNotification(prefs, "Có báo giá mới", "Thợ A báo giá 220k", "QUOTE", "req-99", 11_000L);

        List<NotificationInboxStore.NotificationItem> items = NotificationInboxStore.getNotifications(prefs);
        assertEquals(1, items.size());
        assertEquals("req-99", items.get(0).targetRequestId);
        assertEquals(1, NotificationInboxStore.getUnreadCount(prefs));
    }

    @Test
    public void upsertRecentNotification_addsNewItemOutsideDedupWindow() {
        NotificationInboxStore.addNotification(prefs, "Việc mới gần bạn", "Sửa điều hòa 1.2km", "JOB", null, 10_000L);
        NotificationInboxStore.upsertRecentNotification(prefs, "Việc mới gần bạn", "Sửa điều hòa 1.2km", "JOB", null, 20_000L);

        List<NotificationInboxStore.NotificationItem> items = NotificationInboxStore.getNotifications(prefs);
        assertEquals(2, items.size());
    }

    @Test
    public void handlesNullBlankAndCorruptJsonGracefully() {
        // Null prefs and context
        NotificationInboxStore.addNotification((android.content.Context) null, "T", "M", "INFO", null);
        assertEquals(0, NotificationInboxStore.getUnreadCount((android.content.Context) null));
        assertTrue(NotificationInboxStore.getNotifications((android.content.Context) null).isEmpty());
        NotificationInboxStore.markAllRead((android.content.Context) null);
        NotificationInboxStore.clearAll((android.content.Context) null);

        // Blank title & message ignored
        NotificationInboxStore.addNotification(prefs, "   ", null, null, "  ", 1_000L);
        assertTrue(NotificationInboxStore.getNotifications(prefs).isEmpty());

        // Null type defaults to INFO; blank targetRequestId normalizes to null
        NotificationInboxStore.addNotification(prefs, "Chỉ có tiêu đề", null, null, "   ", 5_000L);
        List<NotificationInboxStore.NotificationItem> valid = NotificationInboxStore.getNotifications(prefs);
        assertEquals(1, valid.size());
        assertEquals("INFO", valid.get(0).type);
        assertNull(valid.get(0).targetRequestId);

        // Corrupt JSON recovers cleanly
        prefs.edit().putString(NotificationInboxStore.KEY_ITEMS_JSON, "{not-valid-json").apply();
        assertTrue(NotificationInboxStore.getNotifications(prefs).isEmpty());
        assertEquals(0, NotificationInboxStore.getUnreadCount(prefs));
    }

    private static final class InMemorySharedPreferences implements SharedPreferences {

        private final Map<String, Object> storage = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(storage);
        }

        @Nullable
        @Override
        public String getString(String key, @Nullable String defValue) {
            Object val = storage.get(key);
            return val instanceof String ? (String) val : defValue;
        }

        @Nullable
        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, @Nullable Set<String> defValues) {
            Object val = storage.get(key);
            return val instanceof Set ? new HashSet<>((Set<String>) val) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object val = storage.get(key);
            return val instanceof Integer ? (Integer) val : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object val = storage.get(key);
            return val instanceof Long ? (Long) val : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object val = storage.get(key);
            return val instanceof Float ? (Float) val : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object val = storage.get(key);
            return val instanceof Boolean ? (Boolean) val : defValue;
        }

        @Override
        public boolean contains(String key) {
            return storage.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new InMemoryEditor(storage);
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
            // No-op
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
            // No-op
        }
    }

    private static final class InMemoryEditor implements SharedPreferences.Editor {

        private final Map<String, Object> target;
        private final Map<String, Object> pending = new HashMap<>();
        private final Set<String> removals = new HashSet<>();
        private boolean clearRequested = false;

        InMemoryEditor(Map<String, Object> target) {
            this.target = target;
        }

        @Override
        public SharedPreferences.Editor putString(String key, @Nullable String value) {
            if (value == null) {
                removals.add(key);
            } else {
                pending.put(key, value);
                removals.remove(key);
            }
            return this;
        }

        @Override
        public SharedPreferences.Editor putStringSet(String key, @Nullable Set<String> values) {
            if (values == null) {
                removals.add(key);
            } else {
                pending.put(key, new HashSet<>(values));
                removals.remove(key);
            }
            return this;
        }

        @Override
        public SharedPreferences.Editor putInt(String key, int value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor putLong(String key, long value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor putFloat(String key, float value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor putBoolean(String key, boolean value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor remove(String key) {
            removals.add(key);
            pending.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor clear() {
            clearRequested = true;
            pending.clear();
            removals.clear();
            return this;
        }

        @Override
        public boolean commit() {
            apply();
            return true;
        }

        @Override
        public void apply() {
            if (clearRequested) {
                target.clear();
            }
            for (String key : removals) {
                target.remove(key);
            }
            target.putAll(pending);
        }
    }
}
