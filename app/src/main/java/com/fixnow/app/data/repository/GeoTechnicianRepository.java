package com.fixnow.app.data.repository;

import androidx.annotation.Nullable;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.firebase.geofire.GeoQueryBounds;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.OnlineTechnician;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GeoTechnicianRepository {

    private static volatile GeoTechnicianRepository INSTANCE;
    public static final long ONLINE_FRESHNESS_WINDOW_MS = 24L * 60L * 60L * 1000L;
    private final FirebaseFirestore firestore;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception exception);
    }

    public interface ActiveJobListener {
        void onUpdate(@Nullable YeuCauSuaChua job);
        void onError(Exception error);
    }

    public GeoTechnicianRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public GeoTechnicianRepository(FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public static GeoTechnicianRepository getInstance() {
        if (INSTANCE == null) {
            synchronized (GeoTechnicianRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new GeoTechnicianRepository();
                }
            }
        }
        return INSTANCE;
    }

    // Công thức tính điểm khớp lệnh: S = 0.45*(1 - d/5) + 0.35*(rating/5) + 0.20*min(1.0, jobs/20)
    public static double calculateMatchingScore(double distanceKm, double rating, int completedJobs) {
        double d = Math.max(0.0, Math.min(5.0, distanceKm));
        double r = Math.max(0.0, Math.min(5.0, rating));
        double j = Math.max(0, completedJobs);

        double distScore = 0.45 * (1.0 - (d / 5.0));
        double ratingScore = 0.35 * (r / 5.0);
        double jobsScore = 0.20 * Math.min(1.0, j / 20.0);

        return distScore + ratingScore + jobsScore;
    }

    private static final class RequestDistanceEntry {
        final YeuCauSuaChua request;
        final double distanceMeters;

        RequestDistanceEntry(YeuCauSuaChua request, double distanceMeters) {
            this.request = request;
            this.distanceMeters = distanceMeters;
        }
    }

    /**
     * Khử trùng lặp theo maYeuCau khi gộp kết quả từ nhiều GeoQueryBounds,
     * lọc trạng thái CHO_BAO_GIA, bán kính, chuyên môn và sắp xếp gần nhất trước.
     */
    public static List<YeuCauSuaChua> filterAndDeduplicateNearbyRequests(
            List<YeuCauSuaChua> rawRequests,
            double techLat,
            double techLng,
            double radiusKm,
            List<String> techSkills) {
        List<YeuCauSuaChua> result = new ArrayList<>();
        if (rawRequests == null || rawRequests.isEmpty() || radiusKm <= 0.0) {
            return result;
        }

        GeoLocation techLoc = new GeoLocation(techLat, techLng);
        double maxDistanceMeters = radiusKm * 1000.0;
        boolean filterBySkills = techSkills != null && !techSkills.isEmpty();

        Set<String> seenIds = new HashSet<>();
        List<RequestDistanceEntry> matchedEntries = new ArrayList<>();

        for (YeuCauSuaChua req : rawRequests) {
            if (req == null) {
                continue;
            }
            String reqId = req.getMaYeuCau();
            if (reqId != null && !reqId.trim().isEmpty()) {
                if (!seenIds.add(reqId)) {
                    continue;
                }
            }

            if (!Constants.STATUS_CHO_BAO_GIA.equals(req.getTrangThai())) {
                continue;
            }

            if (filterBySkills) {
                String category = req.getChuyenMon();
                if (category == null || !techSkills.contains(category)) {
                    continue;
                }
            }

            GeoLocation reqLoc = new GeoLocation(req.getViDo(), req.getKinhDo());
            double distanceMeters = GeoFireUtils.getDistanceBetween(techLoc, reqLoc);
            if (distanceMeters <= maxDistanceMeters) {
                matchedEntries.add(new RequestDistanceEntry(req, distanceMeters));
            }
        }

        matchedEntries.sort(Comparator.comparingDouble(entry -> entry.distanceMeters));
        for (RequestDistanceEntry entry : matchedEntries) {
            result.add(entry.request);
        }
        return result;
    }

    // Quét các đơn hàng chờ thợ trong bán kính mặc định 5km phù hợp với chuyên môn của thợ
    public void getNearbyRequests(double techLat, double techLng, List<String> techSkills, Callback<List<YeuCauSuaChua>> callback) {
        getNearbyRequests(techLat, techLng, Constants.DEFAULT_SEARCH_RADIUS_KM, techSkills, callback);
    }

    /**
     * Truy vấn các ô GeoHash theo bán kính (chỉ dùng orderBy("geohash") nên không cần composite index),
     * sau đó khử trùng và lọc phía client qua filterAndDeduplicateNearbyRequests.
     */
    public void getNearbyRequests(double techLat, double techLng, double radiusKm, List<String> techSkills, Callback<List<YeuCauSuaChua>> callback) {
        if (callback == null) {
            return;
        }
        if (radiusKm <= 0.0) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        GeoLocation techLoc = new GeoLocation(techLat, techLng);
        List<GeoQueryBounds> bounds = GeoFireUtils.getGeoHashQueryBounds(techLoc, radiusKm * 1000.0);
        if (bounds.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        List<Task<QuerySnapshot>> tasks = new ArrayList<>(bounds.size());
        for (GeoQueryBounds b : bounds) {
            Task<QuerySnapshot> queryTask = firestore.collection(Constants.COLLECTION_YEU_CAU)
                    .orderBy("geohash")
                    .startAt(b.startHash)
                    .endAt(b.endHash)
                    .get();
            tasks.add(queryTask);
        }

        Tasks.whenAllComplete(tasks)
                .addOnCompleteListener(allTasks -> {
                    List<YeuCauSuaChua> rawRequests = new ArrayList<>();
                    Exception firstError = null;
                    int successCount = 0;

                    for (Task<QuerySnapshot> task : tasks) {
                        if (task.isSuccessful() && task.getResult() != null) {
                            successCount++;
                            for (QueryDocumentSnapshot doc : task.getResult()) {
                                YeuCauSuaChua req = doc.toObject(YeuCauSuaChua.class);
                                if (req != null) {
                                    if (req.getMaYeuCau() == null || req.getMaYeuCau().trim().isEmpty()) {
                                        req.setMaYeuCau(doc.getId());
                                    }
                                    rawRequests.add(req);
                                }
                            }
                        } else if (firstError == null) {
                            firstError = task.getException();
                        }
                    }

                    if (successCount == 0 && firstError != null) {
                        callback.onError(firstError);
                        return;
                    }

                    List<YeuCauSuaChua> filtered = filterAndDeduplicateNearbyRequests(
                            rawRequests, techLat, techLng, radiusKm, techSkills
                    );
                    callback.onSuccess(filtered);
                });
    }

    // Thợ gửi báo giá vào subcollection yeu_cau_sua_chua/{maYeuCau}/bao_gia
    public void submitQuotation(BaoGia quotation, Callback<String> callback) {
        if (quotation == null || quotation.getMaYeuCau() == null || quotation.getMaYeuCau().isEmpty()) {
            callback.onError(new IllegalArgumentException("Báo giá không hợp lệ hoặc thiếu mã yêu cầu"));
            return;
        }

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(quotation.getMaYeuCau())
                .collection(Constants.SUB_COLLECTION_BAO_GIA)
                .document();

        quotation.setMaBaoGia(docRef.getId());
        if (quotation.getNgayTao() == 0) {
            quotation.setNgayTao(System.currentTimeMillis());
        }
        quotation.setTrangThai(Constants.QUOTE_CHO_DUYET);

        docRef.set(quotation)
                .addOnSuccessListener(aVoid -> callback.onSuccess(quotation.getMaBaoGia()))
                .addOnFailureListener(callback::onError);
    }

    private static final class OnlineTechnicianDistanceEntry {
        final OnlineTechnician technician;
        final double distanceMeters;

        OnlineTechnicianDistanceEntry(OnlineTechnician technician, double distanceMeters) {
            this.technician = technician;
            this.distanceMeters = distanceMeters;
        }
    }

    /**
     * Xây dựng bản ghi công khai không chứa PII (không email, không SĐT) cho collection
     * {@code tho_truc_tuyen/{uid}}. Luôn điền đầy đủ các trường bắt buộc ngay cả khi
     * {@code isOnline == false} để tuân thủ Firestore Security Rules trên cả create và update.
     */
    public static OnlineTechnician buildOnlineTechnicianPayload(
            NguoiDung techProfile,
            boolean isOnline,
            double lat,
            double lng,
            long nowMillis) {
        String uid = techProfile.getUid() != null ? techProfile.getUid().trim() : "";
        String rawName = techProfile.getHoTen() != null ? techProfile.getHoTen().trim() : "";
        String safeName = rawName.isEmpty()
                ? "Thợ FixNow"
                : (rawName.length() > 100 ? rawName.substring(0, 100) : rawName);
        List<String> skills = techProfile.getKyNang() != null
                ? new ArrayList<>(techProfile.getKyNang())
                : new ArrayList<>();

        boolean hasArgCoords = (lat != 0.0 || lng != 0.0);
        double effectiveLat = hasArgCoords ? lat : techProfile.getViDo();
        double effectiveLng = hasArgCoords ? lng : techProfile.getKinhDo();
        effectiveLat = Math.max(-90.0, Math.min(90.0, effectiveLat));
        effectiveLng = Math.max(-180.0, Math.min(180.0, effectiveLng));

        String geohash;
        if (effectiveLat != 0.0 || effectiveLng != 0.0) {
            geohash = RepairRepository.computeGeoHash(effectiveLat, effectiveLng);
        } else {
            geohash = techProfile.getGeohash() != null ? techProfile.getGeohash() : "";
        }

        double safeRating = Math.max(0.0, Math.min(5.0, techProfile.getDiemDanhGia()));
        long safeNow = Math.max(0L, nowMillis);

        return new OnlineTechnician(
                uid,
                safeName,
                skills,
                effectiveLat,
                effectiveLng,
                geohash,
                safeRating,
                isOnline,
                safeNow
        );
    }

    /**
     * Khử trùng lặp theo uid khi gộp kết quả từ nhiều GeoQueryBounds, chỉ giữ thợ đang trực tuyến,
     * có tọa độ hợp lệ trong bán kính radiusKm, chưa quá hạn freshness 24h và sắp xếp gần nhất trước.
     */
    public static List<OnlineTechnician> filterAndDeduplicateOnlineTechnicians(
            List<OnlineTechnician> raw,
            double centerLat,
            double centerLng,
            double radiusKm,
            long nowMillis) {
        List<OnlineTechnician> result = new ArrayList<>();
        if (raw == null || raw.isEmpty() || radiusKm <= 0.0) {
            return result;
        }

        GeoLocation centerLoc = new GeoLocation(centerLat, centerLng);
        double maxDistanceMeters = radiusKm * 1000.0;
        Set<String> seenUids = new HashSet<>();
        List<OnlineTechnicianDistanceEntry> matchedEntries = new ArrayList<>();

        for (OnlineTechnician tech : raw) {
            if (tech == null) {
                continue;
            }
            String uid = tech.getUid();
            if (uid != null && !uid.trim().isEmpty()) {
                if (!seenUids.add(uid.trim())) {
                    continue;
                }
            }

            if (!tech.isTrangThaiTrucTuyen()) {
                continue;
            }

            if (tech.getViDo() == 0.0 && tech.getKinhDo() == 0.0) {
                continue;
            }

            long updatedAt = tech.getNgayCapNhat();
            if (updatedAt > 0L && (nowMillis - updatedAt) > ONLINE_FRESHNESS_WINDOW_MS) {
                continue;
            }

            GeoLocation techLoc = new GeoLocation(tech.getViDo(), tech.getKinhDo());
            double distanceMeters = GeoFireUtils.getDistanceBetween(centerLoc, techLoc);
            if (distanceMeters <= maxDistanceMeters) {
                matchedEntries.add(new OnlineTechnicianDistanceEntry(tech, distanceMeters));
            }
        }

        matchedEntries.sort(Comparator.comparingDouble(entry -> entry.distanceMeters));
        for (OnlineTechnicianDistanceEntry entry : matchedEntries) {
            result.add(entry.technician);
        }
        return result;
    }

    /**
     * Quét danh sách thợ đang trực tuyến quanh tâm bản đồ từ collection công khai {@code tho_truc_tuyen}
     * chỉ dùng {@code orderBy("geohash")} nên không cần Firestore Composite Index.
     */
    public void getNearbyOnlineTechnicians(
            double centerLat,
            double centerLng,
            double radiusKm,
            Callback<List<OnlineTechnician>> callback) {
        if (callback == null) {
            return;
        }
        if (radiusKm <= 0.0 || firestore == null) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        GeoLocation centerLoc = new GeoLocation(centerLat, centerLng);
        List<GeoQueryBounds> bounds = GeoFireUtils.getGeoHashQueryBounds(centerLoc, radiusKm * 1000.0);
        if (bounds.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        List<Task<QuerySnapshot>> tasks = new ArrayList<>(bounds.size());
        for (GeoQueryBounds b : bounds) {
            Task<QuerySnapshot> queryTask = firestore.collection(Constants.COLLECTION_THO_TRUC_TUYEN)
                    .orderBy("geohash")
                    .startAt(b.startHash)
                    .endAt(b.endHash)
                    .get();
            tasks.add(queryTask);
        }

        Tasks.whenAllComplete(tasks)
                .addOnCompleteListener(allTasks -> {
                    List<OnlineTechnician> rawTechnicians = new ArrayList<>();
                    Exception firstError = null;
                    int successCount = 0;

                    for (Task<QuerySnapshot> task : tasks) {
                        if (task.isSuccessful() && task.getResult() != null) {
                            successCount++;
                            for (QueryDocumentSnapshot doc : task.getResult()) {
                                OnlineTechnician tech = doc.toObject(OnlineTechnician.class);
                                if (tech != null) {
                                    if (tech.getUid() == null || tech.getUid().trim().isEmpty()) {
                                        tech.setUid(doc.getId());
                                    }
                                    rawTechnicians.add(tech);
                                }
                            }
                        } else if (firstError == null) {
                            firstError = task.getException();
                        }
                    }

                    if (successCount == 0 && firstError != null) {
                        callback.onError(firstError);
                        return;
                    }

                    List<OnlineTechnician> filtered = filterAndDeduplicateOnlineTechnicians(
                            rawTechnicians,
                            centerLat,
                            centerLng,
                            radiusKm,
                            System.currentTimeMillis()
                    );
                    callback.onSuccess(filtered);
                });
    }

    // Cập nhật trạng thái trực tuyến và tọa độ thợ (chỉ cập nhật nguoi_dung/{uid})
    public void updateTechnicianOnlineStatus(String uid, boolean isOnline, double lat, double lng, Callback<Void> callback) {
        if (uid == null || uid.isEmpty()) {
            if (callback != null) {
                callback.onError(new IllegalArgumentException("Uid thợ không hợp lệ"));
            }
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("trangThaiTrucTuyen", isOnline);
        if (lat != 0.0 || lng != 0.0) {
            updates.put("viDo", lat);
            updates.put("kinhDo", lng);
            updates.put("geohash", RepairRepository.computeGeoHash(lat, lng));
        }

        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) {
                        callback.onSuccess(null);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError(e);
                    }
                });
    }

    /**
     * Cập nhật trạng thái trực tuyến và tọa độ thợ trên {@code nguoi_dung/{uid}} đồng thời đồng bộ
     * bản ghi công khai không chứa PII sang {@code tho_truc_tuyen/{uid}}.
     */
    public void updateTechnicianOnlineStatus(
            NguoiDung techProfile,
            boolean isOnline,
            double lat,
            double lng,
            Callback<Void> callback) {
        if (techProfile == null || techProfile.getUid() == null || techProfile.getUid().trim().isEmpty()) {
            if (callback != null) {
                callback.onError(new IllegalArgumentException("Hồ sơ thợ không hợp lệ"));
            }
            return;
        }

        String uid = techProfile.getUid().trim();
        if (firestore == null) {
            updateTechnicianOnlineStatus(uid, isOnline, lat, lng, callback);
            return;
        }

        long now = System.currentTimeMillis();
        Map<String, Object> updates = new HashMap<>();
        updates.put("trangThaiTrucTuyen", isOnline);
        if (lat != 0.0 || lng != 0.0) {
            updates.put("viDo", lat);
            updates.put("kinhDo", lng);
            updates.put("geohash", RepairRepository.computeGeoHash(lat, lng));
        }

        OnlineTechnician onlinePayload = buildOnlineTechnicianPayload(techProfile, isOnline, lat, lng, now);

        WriteBatch batch = firestore.batch();
        DocumentReference userRef = firestore.collection(Constants.COLLECTION_NGUOI_DUNG).document(uid);
        DocumentReference onlineRef = firestore.collection(Constants.COLLECTION_THO_TRUC_TUYEN).document(uid);
        batch.update(userRef, updates);
        batch.set(onlineRef, onlinePayload, SetOptions.merge());

        batch.commit()
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) {
                        callback.onSuccess(null);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError(e);
                    }
                });
    }

    public ListenerRegistration listenToTechnicianActiveJob(String maTho, ActiveJobListener listener) {
        if (maTho == null || maTho.trim().isEmpty() || listener == null) {
            return null;
        }
        return firestore.collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("maThoDuocChon", maTho)
                .whereIn("trangThai", Arrays.asList(Constants.STATUS_DA_CHOT, Constants.STATUS_DANG_SUA))
                .limit(1)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshots != null && !snapshots.isEmpty()) {
                        DocumentSnapshot doc = snapshots.getDocuments().get(0);
                        YeuCauSuaChua job = doc.toObject(YeuCauSuaChua.class);
                        if (job != null) {
                            if (job.getMaYeuCau() == null || job.getMaYeuCau().trim().isEmpty()) {
                                job.setMaYeuCau(doc.getId());
                            }
                            listener.onUpdate(job);
                            return;
                        }
                    }
                    listener.onUpdate(null);
                });
    }
}
