package com.fixnow.app.utils;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fixnow.app.data.repository.RepairRepository;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Helper chuyển đổi qua lại giữa tọa độ GPS (vĩ độ / kinh độ) và địa chỉ tiếng Việt
 * sử dụng Android {@link Geocoder} và fallback qua OpenStreetMap Nominatim.
 */
public final class AddressGeocoderHelper {

    private static final String USER_AGENT = "FixNowAndroid/1.0 (https://fixnow.app)";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build();

    private AddressGeocoderHelper() {
    }

    public static final class ResolvedAddress {
        @NonNull
        public final String addressText;
        public final double lat;
        public final double lng;
        @NonNull
        public final String geohash;
        public final boolean coordinatesResolved;

        public ResolvedAddress(@Nullable String addressText,
                               double lat,
                               double lng,
                               @Nullable String geohash,
                               boolean coordinatesResolved) {
            this.addressText = addressText != null ? addressText.trim() : "";
            this.lat = lat;
            this.lng = lng;
            this.geohash = geohash != null ? geohash.trim() : "";
            this.coordinatesResolved = coordinatesResolved;
        }
    }

    public interface Callback {
        void onResult(@NonNull ResolvedAddress result);
    }

    public static void reverseGeocode(@Nullable Context context,
                                      double lat,
                                      double lng,
                                      @NonNull Callback callback) {
        Context appContext = context != null ? context.getApplicationContext() : null;
        EXECUTOR.execute(() -> {
            String resolvedText = "";
            if (appContext != null) {
                resolvedText = tryAndroidReverseGeocode(appContext, lat, lng);
            }
            if (resolvedText.isEmpty()) {
                resolvedText = tryNominatimReverseGeocode(lat, lng);
            }
            if (resolvedText.isEmpty()) {
                resolvedText = formatCoordinateFallback(lat, lng);
            }
            String geohash = (lat != 0.0 || lng != 0.0) ? RepairRepository.computeGeoHash(lat, lng) : "";
            ResolvedAddress result = new ResolvedAddress(resolvedText, lat, lng, geohash, true);
            dispatchMain(() -> callback.onResult(result));
        });
    }

    public static void forwardGeocode(@Nullable Context context,
                                      @Nullable String rawAddress,
                                      double fallbackLat,
                                      double fallbackLng,
                                      @NonNull Callback callback) {
        String trimmed = rawAddress != null ? rawAddress.trim() : "";
        if (trimmed.isEmpty()) {
            dispatchMain(() -> callback.onResult(new ResolvedAddress("", 0.0, 0.0, "", false)));
            return;
        }
        Context appContext = context != null ? context.getApplicationContext() : null;
        EXECUTOR.execute(() -> {
            double[] coords = null;
            if (appContext != null) {
                coords = tryAndroidForwardGeocode(appContext, trimmed);
            }
            if (coords == null) {
                coords = tryNominatimForwardGeocode(trimmed);
            }
            if (coords != null && isValidCoordinatePair(coords[0], coords[1])) {
                String geohash = RepairRepository.computeGeoHash(coords[0], coords[1]);
                ResolvedAddress result = new ResolvedAddress(trimmed, coords[0], coords[1], geohash, true);
                dispatchMain(() -> callback.onResult(result));
            } else {
                boolean hasFallback = isValidCoordinatePair(fallbackLat, fallbackLng);
                double finalLat = hasFallback ? fallbackLat : 0.0;
                double finalLng = hasFallback ? fallbackLng : 0.0;
                String geohash = hasFallback ? RepairRepository.computeGeoHash(finalLat, finalLng) : "";
                ResolvedAddress result = new ResolvedAddress(trimmed, finalLat, finalLng, geohash, hasFallback);
                dispatchMain(() -> callback.onResult(result));
            }
        });
    }

    @NonNull
    private static String tryAndroidReverseGeocode(@NonNull Context context, double lat, double lng) {
        try {
            if (!Geocoder.isPresent()) {
                return "";
            }
            Geocoder geocoder = new Geocoder(context, new Locale("vi", "VN"));
            @SuppressWarnings("deprecation")
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                return formatAndroidAddress(addresses.get(0));
            }
        } catch (Exception ignored) {
            // Fall through to Nominatim
        }
        return "";
    }

    @Nullable
    private static double[] tryAndroidForwardGeocode(@NonNull Context context, @NonNull String rawAddress) {
        try {
            if (!Geocoder.isPresent()) {
                return null;
            }
            Geocoder geocoder = new Geocoder(context, new Locale("vi", "VN"));
            @SuppressWarnings("deprecation")
            List<Address> addresses = geocoder.getFromLocationName(appendVietnamHint(rawAddress), 1);
            if ((addresses == null || addresses.isEmpty()) && !rawAddress.equals(appendVietnamHint(rawAddress))) {
                @SuppressWarnings("deprecation")
                List<Address> retry = geocoder.getFromLocationName(rawAddress, 1);
                addresses = retry;
            }
            if (addresses != null && !addresses.isEmpty()) {
                Address first = addresses.get(0);
                if (first != null && first.hasLatitude() && first.hasLongitude()) {
                    double lat = first.getLatitude();
                    double lng = first.getLongitude();
                    if (isValidCoordinatePair(lat, lng)) {
                        return new double[]{lat, lng};
                    }
                }
            }
        } catch (Exception ignored) {
            // Fall through to Nominatim
        }
        return null;
    }

    @NonNull
    private static String tryNominatimReverseGeocode(double lat, double lng) {
        String url = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=json&lat=%.6f&lon=%.6f&accept-language=vi&addressdetails=1",
                lat,
                lng
        );
        String body = executeGet(url);
        return parseNominatimReverseJson(body);
    }

    @Nullable
    private static double[] tryNominatimForwardGeocode(@NonNull String rawAddress) {
        try {
            String encoded = URLEncoder.encode(rawAddress, StandardCharsets.UTF_8.name());
            String url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=vn&accept-language=vi&q=" + encoded;
            String body = executeGet(url);
            double[] coords = parseNominatimSearchJson(body);
            if (coords != null) {
                return coords;
            }
            // Retry without countrycodes filter if user typed a broader query
            String fallbackUrl = "https://nominatim.openstreetmap.org/search?format=json&limit=1&accept-language=vi&q=" + encoded;
            return parseNominatimSearchJson(executeGet(fallbackUrl));
        } catch (Exception ignored) {
            return null;
        }
    }

    @Nullable
    private static String executeGet(@NonNull String url) {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build();
        try (Response response = HTTP_CLIENT.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return null;
            }
            ResponseBody responseBody = response.body();
            return responseBody != null ? responseBody.string() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    @NonNull
    static String formatAndroidAddress(@Nullable Address address) {
        if (address == null) {
            return "";
        }
        String line = address.getAddressLine(0);
        if (line != null && !line.trim().isEmpty()) {
            return trimTrailingCountry(line.trim());
        }
        List<String> parts = new ArrayList<>();
        appendUniquePart(parts, address.getSubThoroughfare());
        appendUniquePart(parts, address.getThoroughfare());
        appendUniquePart(parts, address.getSubLocality());
        appendUniquePart(parts, address.getLocality());
        appendUniquePart(parts, address.getSubAdminArea());
        appendUniquePart(parts, address.getAdminArea());
        return String.join(", ", parts);
    }

    @NonNull
    public static String parseNominatimReverseJson(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) {
            return "";
        }
        try {
            JsonElement rootEl = JsonParser.parseString(json);
            if (!rootEl.isJsonObject()) {
                return "";
            }
            JsonObject root = rootEl.getAsJsonObject();
            if (root.has("address") && root.get("address").isJsonObject()) {
                JsonObject addr = root.getAsJsonObject("address");
                List<String> parts = new ArrayList<>();
                String house = optJsonString(addr, "house_number");
                String road = optJsonString(addr, "road");
                if (!house.isEmpty() && !road.isEmpty()) {
                    parts.add(house + " " + road);
                } else {
                    appendUniquePart(parts, house);
                    appendUniquePart(parts, road);
                }
                appendUniquePart(parts, firstNonEmpty(addr, "quarter", "neighbourhood", "suburb", "village", "hamlet"));
                appendUniquePart(parts, firstNonEmpty(addr, "city_district", "district", "county", "town"));
                appendUniquePart(parts, firstNonEmpty(addr, "city", "state", "province"));
                if (!parts.isEmpty()) {
                    return String.join(", ", parts);
                }
            }
            String displayName = optJsonString(root, "display_name");
            return trimTrailingCountry(displayName);
        } catch (Exception ignored) {
            return "";
        }
    }

    @Nullable
    public static double[] parseNominatimSearchJson(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement rootEl = JsonParser.parseString(json);
            if (!rootEl.isJsonArray()) {
                return null;
            }
            JsonArray arr = rootEl.getAsJsonArray();
            if (arr.isEmpty() || !arr.get(0).isJsonObject()) {
                return null;
            }
            JsonObject first = arr.get(0).getAsJsonObject();
            String latStr = optJsonString(first, "lat");
            String lonStr = optJsonString(first, "lon");
            if (latStr.isEmpty() || lonStr.isEmpty()) {
                return null;
            }
            double lat = Double.parseDouble(latStr);
            double lng = Double.parseDouble(lonStr);
            return isValidCoordinatePair(lat, lng) ? new double[]{lat, lng} : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    @NonNull
    public static String appendVietnamHint(@Nullable String rawAddress) {
        if (rawAddress == null) {
            return "";
        }
        String trimmed = rawAddress.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.contains("việt nam") || lower.contains("viet nam") || lower.contains("vietnam")) {
            return trimmed;
        }
        return trimmed + ", Việt Nam";
    }

    @NonNull
    public static String formatCoordinateFallback(double lat, double lng) {
        return String.format(Locale.US, "Vị trí GPS (%.5f, %.5f)", lat, lng);
    }

    private static boolean isValidCoordinatePair(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90.0 && lat <= 90.0
                && lng >= -180.0 && lng <= 180.0
                && (lat != 0.0 || lng != 0.0);
    }

    @NonNull
    private static String trimTrailingCountry(@NonNull String raw) {
        String trimmed = raw.trim();
        String[] suffixes = {", Việt Nam", ", Vietnam", ", Viet Nam"};
        for (String suffix : suffixes) {
            if (trimmed.endsWith(suffix) && trimmed.length() > suffix.length()) {
                return trimmed.substring(0, trimmed.length() - suffix.length()).trim();
            }
        }
        return trimmed;
    }

    private static void appendUniquePart(@NonNull List<String> parts, @Nullable String value) {
        if (value == null) {
            return;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        for (String existing : parts) {
            if (existing.equalsIgnoreCase(trimmed)) {
                return;
            }
        }
        parts.add(trimmed);
    }

    @NonNull
    private static String firstNonEmpty(@NonNull JsonObject obj, @NonNull String... keys) {
        for (String key : keys) {
            String value = optJsonString(obj, key);
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    @NonNull
    private static String optJsonString(@NonNull JsonObject obj, @NonNull String key) {
        if (!obj.has(key) || obj.get(key) == null || obj.get(key).isJsonNull()) {
            return "";
        }
        try {
            return obj.get(key).getAsString().trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    private static void dispatchMain(@NonNull Runnable runnable) {
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            runnable.run();
        } else {
            new Handler(mainLooper).post(runnable);
        }
    }
}
