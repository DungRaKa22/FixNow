package com.fixnow.app.data.repository;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GeoTechnicianRepository {

    private static volatile GeoTechnicianRepository INSTANCE;
    private final FirebaseFirestore firestore;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception exception);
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

    // Quét các đơn hàng chờ thợ trong bán kính 5km phù hợp với chuyên môn của thợ
    public void getNearbyRequests(double techLat, double techLng, List<String> techSkills, Callback<List<YeuCauSuaChua>> callback) {
        GeoLocation techLoc = new GeoLocation(techLat, techLng);

        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("trangThai", Constants.STATUS_CHO_BAO_GIA)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<YeuCauSuaChua> matchingRequests = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        YeuCauSuaChua req = doc.toObject(YeuCauSuaChua.class);
                        if (req != null) {
                            // Kiểm tra khoảng cách trong bán kính 5000m
                            GeoLocation reqLoc = new GeoLocation(req.getViDo(), req.getKinhDo());
                            double distanceMeters = GeoFireUtils.getDistanceBetween(techLoc, reqLoc);

                            if (distanceMeters <= Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0) {
                                // Kiểm tra chuyên môn có khớp không
                                if (techSkills == null || techSkills.isEmpty() || techSkills.contains(req.getChuyenMon())) {
                                    matchingRequests.add(req);
                                }
                            }
                        }
                    }
                    callback.onSuccess(matchingRequests);
                })
                .addOnFailureListener(callback::onError);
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

    // Cập nhật trạng thái trực tuyến và tọa độ thợ
    public void updateTechnicianOnlineStatus(String uid, boolean isOnline, double lat, double lng, Callback<Void> callback) {
        if (uid == null || uid.isEmpty()) {
            callback.onError(new IllegalArgumentException("Uid thợ không hợp lệ"));
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("trangThaiTrucTuyen", isOnline);
        if (lat != 0 && lng != 0) {
            updates.put("viDo", lat);
            updates.put("kinhDo", lng);
            updates.put("geohash", RepairRepository.computeGeoHash(lat, lng));
        }

        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }
}
