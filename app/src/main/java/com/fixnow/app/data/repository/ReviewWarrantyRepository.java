package com.fixnow.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.fixnow.app.data.local.FixNowDatabase;
import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ReviewWarrantyRepository {

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception exception);
    }

    private static volatile ReviewWarrantyRepository INSTANCE;
    private final FirebaseFirestore firestore;
    private final ExecutorService diskExecutor;
    private final Handler mainHandler;

    private ReviewWarrantyRepository() {
        this.firestore = FirebaseFirestore.getInstance();
        this.diskExecutor = Executors.newSingleThreadExecutor();
        Looper mainLooper = Looper.getMainLooper();
        this.mainHandler = mainLooper != null ? new Handler(mainLooper) : null;
    }

    protected ReviewWarrantyRepository(FirebaseFirestore firestore) {
        this.firestore = firestore;
        this.diskExecutor = Executors.newSingleThreadExecutor();
        this.mainHandler = null;
    }

    private void postToMain(Runnable action) {
        if (action == null) {
            return;
        }
        if (mainHandler == null || Looper.getMainLooper() == null) {
            action.run();
        } else {
            mainHandler.post(action);
        }
    }

    public static ReviewWarrantyRepository getInstance() {
        if (INSTANCE == null) {
            synchronized (ReviewWarrantyRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new ReviewWarrantyRepository();
                }
            }
        }
        return INSTANCE;
    }

    // Công thức tính lại điểm trung bình sao của thợ
    // newAvg = (oldAvg * completedJobs + newRating) / (completedJobs + 1)
    public static double computeNewAverageRating(double oldAvg, int completedJobs, double newRating) {
        if (newRating < 1.0) newRating = 1.0;
        if (newRating > 5.0) newRating = 5.0;

        if (completedJobs <= 0) {
            return Math.round(newRating * 10.0) / 10.0;
        }

        double totalScore = (oldAvg * completedJobs) + newRating;
        double newAvg = totalScore / (completedJobs + 1);
        return Math.round(newAvg * 10.0) / 10.0;
    }

    // Tính thời điểm hết hạn bảo hành theo số tháng
    public static long calculateWarrantyExpiry(long startTimeMillis, int months) {
        if (months <= 0) return startTimeMillis;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(startTimeMillis);
        cal.add(Calendar.MONTH, months);
        return cal.getTimeInMillis();
    }

    // Tính số ngày bảo hành còn lại
    public static long calculateRemainingWarrantyDays(long expiryTimeMillis, long currentTimeMillis) {
        if (currentTimeMillis >= expiryTimeMillis) return 0;
        long diff = expiryTimeMillis - currentTimeMillis;
        return TimeUnit.MILLISECONDS.toDays(diff);
    }

    // Kiểm tra phiếu bảo hành còn hiệu lực hay không
    public static boolean isWarrantyValid(long expiryTimeMillis, long currentTimeMillis) {
        return currentTimeMillis < expiryTimeMillis;
    }

    // Đóng gói phiếu bảo hành & đánh giá điện tử
    public static BaoHanhDanhGia buildBaoHanhEntity(YeuCauSuaChua request, float rating, String reviewComment, long completionTime) {
        String maHoSo = "BH-" + request.getMaYeuCau();
        long expiry = calculateWarrantyExpiry(completionTime, request.getSoThangBaoHanh());
        String tomTat = request.getMoTaSuCo();
        if (request.getChanDoanAi() != null && request.getChanDoanAi().getDetectedIssue() != null) {
            tomTat = request.getChanDoanAi().getDetectedIssue();
        }
        String techPhone = request.getSoDienThoaiTho() != null ? request.getSoDienThoaiTho().trim() : "";
        return new BaoHanhDanhGia(
                maHoSo,
                request.getMaYeuCau(),
                request.getMaKhachHang(),
                request.getMaThoDuocChon(),
                request.getTenThoDuocChon(),
                techPhone,
                request.getChuyenMon(),
                tomTat,
                request.getGiaCuoiCung(),
                request.getDanhSachAnhSauSua(),
                request.getSoThangBaoHanh(),
                request.getDieuKhoanBaoHanh(),
                expiry,
                rating,
                reviewComment,
                completionTime
        );
    }

    // Thực thi Transaction nghiệm thu đơn, đánh giá sao thợ và lưu phiếu bảo hành
    public void completeJobAndReviewTransaction(Context context,
                                                YeuCauSuaChua request,
                                                float rating,
                                                String reviewComment,
                                                Callback<BaoHanhDanhGia> callback) {
        if (request == null || request.getMaYeuCau() == null || request.getMaThoDuocChon() == null) {
            callback.onError(new IllegalArgumentException("Dữ liệu nghiệm thu không hợp lệ"));
            return;
        }

        long completionTime = System.currentTimeMillis();
        BaoHanhDanhGia baoHanh = buildBaoHanhEntity(request, rating, reviewComment, completionTime);

        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_YEU_CAU).document(request.getMaYeuCau());
        DocumentReference techRef = firestore.collection(Constants.COLLECTION_NGUOI_DUNG).document(request.getMaThoDuocChon());
        DocumentReference warrantyRef = firestore.collection(Constants.COLLECTION_BAO_HANH).document(baoHanh.getMaHoSo());

        firestore.runTransaction(transaction -> {
            // Đọc thông tin thợ hiện tại
            DocumentSnapshot techSnap = transaction.get(techRef);
            double oldAvg = 5.0;
            long oldCompletedJobs = 0;
            if (techSnap.exists()) {
                Double r = techSnap.getDouble("diemDanhGia");
                if (r != null) oldAvg = r;
                Long j = techSnap.getLong("soDonHoanThanh");
                if (j != null) oldCompletedJobs = j;
            }

            // Tính điểm trung bình mới và số đơn mới
            double newAvg = computeNewAverageRating(oldAvg, (int) oldCompletedJobs, rating);
            long newCompletedJobs = oldCompletedJobs + 1;

            // Cập nhật thợ
            transaction.update(techRef,
                    "diemDanhGia", newAvg,
                    "soDonHoanThanh", newCompletedJobs
            );

            // Cập nhật trạng thái yêu cầu sang HOAN_THANH
            transaction.update(reqRef,
                    "trangThai", Constants.STATUS_HOAN_THANH,
                    "ngayCapNhat", completionTime
            );

            // Ghi phiếu bảo hành lên Firestore
            transaction.set(warrantyRef, baoHanh);

            return null;
        }).addOnSuccessListener(aVoid -> {
            // Lưu cache offline vào Room DB (Review Focus #5)
            diskExecutor.execute(() -> {
                try {
                    FixNowDatabase.getInstance(context).baoHanhDao().insert(baoHanh);
                } catch (Exception ignored) {
                }
                postToMain(() -> callback.onSuccess(baoHanh));
            });
        }).addOnFailureListener(e -> postToMain(() -> callback.onError(e)));
    }

    // Tra cứu danh sách bảo hành từ Room Database offline
    public void getWarrantyHistoryOffline(Context context, String customerId, Callback<List<BaoHanhDanhGia>> callback) {
        diskExecutor.execute(() -> {
            try {
                List<BaoHanhDanhGia> list = FixNowDatabase.getInstance(context)
                        .baoHanhDao()
                        .getAllByKhachHang(customerId);
                postToMain(() -> callback.onSuccess(list));
            } catch (Exception e) {
                postToMain(() -> callback.onError(e));
            }
        });
    }

    // Đồng bộ danh sách bảo hành từ Firestore và cập nhật Room DB
    public void syncWarrantyRecords(Context context, String customerId, Callback<List<BaoHanhDanhGia>> callback) {
        firestore.collection(Constants.COLLECTION_BAO_HANH)
                .whereEqualTo("maKhachHang", customerId)
                .orderBy("ngayHoanThanh", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<BaoHanhDanhGia> list = new ArrayList<>();
                    if (queryDocumentSnapshots != null) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            BaoHanhDanhGia item = doc.toObject(BaoHanhDanhGia.class);
                            if (item != null) {
                                list.add(item);
                            }
                        }
                    }

                    // Lưu vào Room DB
                    diskExecutor.execute(() -> {
                        try {
                            FixNowDatabase.getInstance(context).baoHanhDao().insertAll(list);
                        } catch (Exception ignored) {
                        }
                        postToMain(() -> callback.onSuccess(list));
                    });
                })
                .addOnFailureListener(e -> {
                    // Fallback tra cứu offline từ Room DB nếu mất mạng
                    getWarrantyHistoryOffline(context, customerId, callback);
                });
    }

    // Tải lịch sử các đơn đã hoàn thành của Thợ (sắp xếp giảm dần trên client để không cần Composite Index mới)
    public void fetchTechnicianCompletedJobs(String techId, Callback<List<BaoHanhDanhGia>> callback) {
        if (callback == null) {
            return;
        }
        if (techId == null || techId.trim().isEmpty()) {
            postToMain(() -> callback.onError(new IllegalArgumentException("Mã thợ không hợp lệ")));
            return;
        }
        firestore.collection(Constants.COLLECTION_BAO_HANH)
                .whereEqualTo("maTho", techId.trim())
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<BaoHanhDanhGia> list = new ArrayList<>();
                    if (queryDocumentSnapshots != null) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            BaoHanhDanhGia item = doc.toObject(BaoHanhDanhGia.class);
                            if (item != null) {
                                list.add(item);
                            }
                        }
                    }
                    Collections.sort(list, (a, b) -> Long.compare(b.getNgayHoanThanh(), a.getNgayHoanThanh()));
                    postToMain(() -> callback.onSuccess(list));
                })
                .addOnFailureListener(e -> postToMain(() -> callback.onError(e)));
    }
}
