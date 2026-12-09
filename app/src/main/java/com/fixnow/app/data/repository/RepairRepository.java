package com.fixnow.app.data.repository;

import androidx.annotation.Nullable;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.fixnow.app.data.model.BaoGia;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class RepairRepository {

    private static volatile RepairRepository INSTANCE;
    private final FirebaseFirestore firestore;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception exception);
    }

    public interface RequestListener {
        void onUpdate(@Nullable YeuCauSuaChua request);
        void onError(Exception error);
    }

    public interface QuotationsListener {
        void onUpdate(List<BaoGia> quotations);
        void onError(Exception error);
    }

    public RepairRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public RepairRepository(FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public static RepairRepository getInstance() {
        if (INSTANCE == null) {
            synchronized (RepairRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new RepairRepository();
                }
            }
        }
        return INSTANCE;
    }

    public void createRepairRequest(YeuCauSuaChua request, Callback<String> callback) {
        if (request == null) {
            callback.onError(new IllegalArgumentException("Yêu cầu sửa chữa không được rỗng"));
            return;
        }

        DocumentReference docRef;
        if (request.getMaYeuCau() == null || request.getMaYeuCau().trim().isEmpty()) {
            docRef = firestore.collection(Constants.COLLECTION_YEU_CAU).document();
            request.setMaYeuCau(docRef.getId());
        } else {
            docRef = firestore.collection(Constants.COLLECTION_YEU_CAU).document(request.getMaYeuCau());
        }

        if (request.getViDo() != 0 && request.getKinhDo() != 0) {
            request.setGeohash(computeGeoHash(request.getViDo(), request.getKinhDo()));
        }

        long now = System.currentTimeMillis();
        if (request.getNgayTao() == 0) {
            request.setNgayTao(now);
        }
        request.setNgayCapNhat(now);

        if (request.getTrangThai() == null || request.getTrangThai().isEmpty()) {
            request.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        }

        docRef.set(request)
                .addOnSuccessListener(aVoid -> callback.onSuccess(request.getMaYeuCau()))
                .addOnFailureListener(callback::onError);
    }

    public ListenerRegistration listenToRequest(String maYeuCau, RequestListener listener) {
        if (maYeuCau == null || maYeuCau.isEmpty() || listener == null) {
            return null;
        }
        return firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(maYeuCau)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshot != null && snapshot.exists()) {
                        YeuCauSuaChua req = snapshot.toObject(YeuCauSuaChua.class);
                        if (req != null) {
                            listener.onUpdate(req);
                        }
                    }
                });
    }

    public ListenerRegistration listenToQuotations(String maYeuCau, QuotationsListener listener) {
        if (maYeuCau == null || maYeuCau.isEmpty() || listener == null) {
            return null;
        }
        return firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(maYeuCau)
                .collection(Constants.SUB_COLLECTION_BAO_GIA)
                .orderBy("giaDeXuat", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    List<BaoGia> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (com.google.firebase.firestore.DocumentSnapshot doc : snapshots.getDocuments()) {
                            BaoGia q = doc.toObject(BaoGia.class);
                            if (q != null) {
                                list.add(q);
                            }
                        }
                    }
                    listener.onUpdate(list);
                });
    }

    public void cancelRequest(String maYeuCau, Callback<Void> callback) {
        if (maYeuCau == null || maYeuCau.isEmpty()) {
            callback.onError(new IllegalArgumentException("Mã yêu cầu không hợp lệ"));
            return;
        }
        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(maYeuCau)
                .update(
                        "trangThai", Constants.STATUS_DA_HUY,
                        "ngayCapNhat", System.currentTimeMillis()
                )
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }

    public static boolean canAcceptQuotation(@Nullable String currentRequestStatus) {
        return Constants.STATUS_CHO_BAO_GIA.equals(currentRequestStatus);
    }

    public void acceptQuotation(String maYeuCau, BaoGia quote, Callback<Void> callback) {
        if (maYeuCau == null || maYeuCau.trim().isEmpty()
                || quote == null || quote.getMaBaoGia() == null || quote.getMaBaoGia().trim().isEmpty()) {
            if (callback != null) {
                callback.onError(new IllegalArgumentException("Dữ liệu chốt báo giá không hợp lệ"));
            }
            return;
        }
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_YEU_CAU).document(maYeuCau);
        DocumentReference quoteRef = reqRef.collection(Constants.SUB_COLLECTION_BAO_GIA).document(quote.getMaBaoGia());

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            if (!reqSnap.exists()) {
                throw new IllegalStateException("Yêu cầu sửa chữa không tồn tại");
            }
            String currentStatus = reqSnap.getString("trangThai");
            if (!canAcceptQuotation(currentStatus)) {
                throw new IllegalStateException("Yêu cầu không còn ở trạng thái chờ báo giá");
            }

            DocumentSnapshot quoteSnap = transaction.get(quoteRef);
            if (!quoteSnap.exists()) {
                throw new IllegalStateException("Báo giá không còn tồn tại");
            }
            if (Constants.QUOTE_TU_CHOI.equals(quoteSnap.getString("trangThai"))) {
                throw new IllegalStateException("Báo giá này đã bị từ chối");
            }

            transaction.update(reqRef,
                    "trangThai", Constants.STATUS_DA_CHOT,
                    "maBaoGiaDuocChon", quote.getMaBaoGia(),
                    "maThoDuocChon", quote.getMaTho(),
                    "tenThoDuocChon", quote.getTenTho(),
                    "soDienThoaiTho", quote.getSoDienThoaiTho(),
                    "giaThoaThuan", quote.getGiaDeXuat(),
                    "ngayCapNhat", System.currentTimeMillis()
            );
            transaction.update(quoteRef,
                    "trangThai", Constants.QUOTE_CHAP_NHAN
            );
            return null;
        }).addOnSuccessListener(aVoid -> {
            if (callback != null) {
                callback.onSuccess(null);
            }
        }).addOnFailureListener(e -> {
            if (callback != null) {
                callback.onError(e);
            }
        });
    }

    public ListenerRegistration listenToCustomerActiveRequest(String maKhachHang, RequestListener listener) {
        if (maKhachHang == null || maKhachHang.trim().isEmpty() || listener == null) {
            return null;
        }
        return firestore.collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("maKhachHang", maKhachHang)
                .whereIn("trangThai", Arrays.asList(
                        Constants.STATUS_CHO_BAO_GIA,
                        Constants.STATUS_DA_CHOT,
                        Constants.STATUS_DANG_SUA,
                        Constants.STATUS_CHO_NGHIEM_THU
                ))
                .orderBy("ngayTao", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (snapshots != null && !snapshots.isEmpty()) {
                        DocumentSnapshot doc = snapshots.getDocuments().get(0);
                        YeuCauSuaChua req = doc.toObject(YeuCauSuaChua.class);
                        if (req != null) {
                            if (req.getMaYeuCau() == null || req.getMaYeuCau().trim().isEmpty()) {
                                req.setMaYeuCau(doc.getId());
                            }
                            listener.onUpdate(req);
                            return;
                        }
                    }
                    listener.onUpdate(null);
                });
    }

    public void markRepairInProgress(String maYeuCau, Callback<Void> callback) {
        if (maYeuCau == null || maYeuCau.trim().isEmpty()) {
            if (callback != null) {
                callback.onError(new IllegalArgumentException("Mã yêu cầu không hợp lệ"));
            }
            return;
        }
        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(maYeuCau)
                .update(
                        "trangThai", Constants.STATUS_DANG_SUA,
                        "ngayCapNhat", System.currentTimeMillis()
                )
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

    public void submitRepairForReview(String maYeuCau,
                                      long finalPrice,
                                      int warrantyMonths,
                                      String warrantyTerms,
                                      String photoUrl,
                                      Callback<Void> callback) {
        if (maYeuCau == null || maYeuCau.trim().isEmpty()) {
            if (callback != null) {
                callback.onError(new IllegalArgumentException("Mã yêu cầu không hợp lệ"));
            }
            return;
        }
        if (finalPrice <= 0) {
            if (callback != null) {
                callback.onError(new IllegalArgumentException("Chi phí cuối cùng phải lớn hơn 0"));
            }
            return;
        }
        String safeTerms = warrantyTerms != null ? warrantyTerms.trim() : "";
        String safePhotoUrl = photoUrl != null ? photoUrl.trim() : "";
        List<String> afterPhotos = safePhotoUrl.isEmpty()
                ? Collections.emptyList()
                : Collections.singletonList(safePhotoUrl);

        firestore.collection(Constants.COLLECTION_YEU_CAU)
                .document(maYeuCau)
                .update(
                        "trangThai", Constants.STATUS_CHO_NGHIEM_THU,
                        "giaCuoiCung", finalPrice,
                        "soThangBaoHanh", warrantyMonths,
                        "dieuKhoanBaoHanh", safeTerms,
                        "danhSachAnhSauSua", afterPhotos,
                        "ngayCapNhat", System.currentTimeMillis()
                )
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

    // Sinh GeoHash 
    public static String computeGeoHash(double latitude, double longitude) {
        return GeoFireUtils.getGeoHashForLocation(new GeoLocation(latitude, longitude));
    }

    // Định dạng tiền tệ VNĐ: e.g. 180000 -> "180.000 ₫"
    public static String formatVnd(long amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("vi", "VN"));
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", symbols);
        return df.format(amount) + " ₫";
    }

    // Đóng gói thông tin yêu cầu trước khi submit
    public static void prepareRequestForSubmission(YeuCauSuaChua request, String userId, String userName, String userPhone) {
        request.setMaKhachHang(userId);
        request.setTenKhachHang(userName);
        request.setSoDienThoaiKhach(userPhone);
        request.setTrangThai(Constants.STATUS_CHO_BAO_GIA);

        if (request.getChanDoanAi() != null
                && request.getChanDoanAi().getCategoryCode() != null
                && !request.getChanDoanAi().getCategoryCode().trim().isEmpty()) {
            request.setChuyenMon(request.getChanDoanAi().getCategoryCode().trim());
        }

        if (request.getViDo() != 0 && request.getKinhDo() != 0) {
            request.setGeohash(computeGeoHash(request.getViDo(), request.getKinhDo()));
        }

        long now = System.currentTimeMillis();
        request.setNgayTao(now);
        request.setNgayCapNhat(now);
    }

    // Quản lý an toàn vòng đời ListenerRegistration (Review Focus #3)
    public static void safeRemoveListener(@Nullable ListenerRegistration registration) {
        if (registration != null) {
            registration.remove();
        }
    }
}
