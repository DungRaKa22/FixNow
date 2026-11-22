package com.fixnow.app.data.repository;

import android.text.TextUtils;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.utils.Constants;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AuthRepository {

    private static volatile AuthRepository INSTANCE;
    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception exception);
    }

    public AuthRepository() {
        this(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance());
    }

    public AuthRepository(FirebaseAuth auth, FirebaseFirestore firestore) {
        this.auth = auth;
        this.firestore = firestore;
    }

    public static AuthRepository getInstance() {
        if (INSTANCE == null) {
            synchronized (AuthRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new AuthRepository();
                }
            }
        }
        return INSTANCE;
    }

    public boolean isUserLoggedIn() {
        return auth.getCurrentUser() != null;
    }

    public String getCurrentUserId() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    public void signOut() {
        auth.signOut();
    }

    public void logout() {
        signOut();
    }

    public void sendPasswordResetEmail(String email, Callback<Void> callback) {
        if (callback == null) {
            return;
        }
        String trimmedEmail = email != null ? email.trim() : "";
        if (!isValidEmail(trimmedEmail)) {
            callback.onError(new IllegalArgumentException("Vui lòng nhập email hợp lệ"));
            return;
        }
        auth.sendPasswordResetEmail(trimmedEmail)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }

    public void loginWithEmail(String email, String password, Callback<NguoiDung> callback) {
        if (!isValidEmail(email)) {
            callback.onError(new IllegalArgumentException("Email không đúng định dạng"));
            return;
        }
        if (!isValidPassword(password)) {
            callback.onError(new IllegalArgumentException("Mật khẩu phải từ 6 ký tự trở lên"));
            return;
        }

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        fetchUserProfile(user.getUid(), callback);
                    } else {
                        callback.onError(new Exception("Không tìm thấy thông tin xác thực"));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public void registerUser(String email, String password, NguoiDung profile, Callback<NguoiDung> callback) {
        if (!isValidEmail(email)) {
            callback.onError(new IllegalArgumentException("Email không đúng định dạng"));
            return;
        }
        if (!isValidPassword(password)) {
            callback.onError(new IllegalArgumentException("Mật khẩu phải từ 6 ký tự trở lên"));
            return;
        }
        if (!isValidProfileForRegistration(profile)) {
            callback.onError(new IllegalArgumentException("Hồ sơ đăng ký không hợp lệ"));
            return;
        }

        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        String uid = user.getUid();
                        profile.setUid(uid);
                        profile.setEmail(email);
                        if (profile.getNgayTao() == 0) {
                            profile.setNgayTao(System.currentTimeMillis());
                        }

                        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                                .document(uid)
                                .set(profile)
                                .addOnSuccessListener(aVoid -> callback.onSuccess(profile))
                                .addOnFailureListener(callback::onError);
                    } else {
                        callback.onError(new Exception("Đăng ký tài khoản thất bại"));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public void getCurrentUserProfile(Callback<NguoiDung> callback) {
        String uid = getCurrentUserId();
        if (uid == null) {
            callback.onError(new IllegalStateException("Người dùng chưa đăng nhập"));
            return;
        }
        fetchUserProfile(uid, callback);
    }

    public void fetchUserProfile(String uid, Callback<NguoiDung> callback) {
        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        NguoiDung user = documentSnapshot.toObject(NguoiDung.class);
                        if (user != null) {
                            callback.onSuccess(user);
                            return;
                        }
                    }
                    callback.onError(new Exception("Không tìm thấy thông tin người dùng trong hệ thống"));
                })
                .addOnFailureListener(callback::onError);
    }

    /**
     * Thêm cơ sở/nhà trọ mới vào danhSachNhaTro của chủ trọ trên Firestore một cách an toàn.
     */
    public void addLandlordProperty(String uid, NhaTro nhaTro, Callback<List<NhaTro>> callback) {
        if (callback == null) {
            return;
        }
        if (uid == null || uid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Uid người dùng không hợp lệ"));
            return;
        }
        NhaTro normalized = normalizeLandlordProperty(nhaTro);
        if (normalized == null) {
            callback.onError(new IllegalArgumentException("Tên nhà trọ không được để trống"));
            return;
        }

        DocumentReference userRef = firestore.collection(Constants.COLLECTION_NGUOI_DUNG).document(uid);
        firestore.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(userRef);
            if (!snapshot.exists()) {
                throw new IllegalStateException("Không tìm thấy hồ sơ người dùng trong hệ thống");
            }
            NguoiDung user = snapshot.toObject(NguoiDung.class);
            List<NhaTro> updatedList = mergeLandlordProperty(
                    user != null ? user.getDanhSachNhaTro() : null,
                    normalized
            );
            transaction.update(userRef, "danhSachNhaTro", updatedList);
            return updatedList;
        }).addOnSuccessListener(callback::onSuccess)
          .addOnFailureListener(callback::onError);
    }

    public static NhaTro normalizeLandlordProperty(NhaTro nhaTro) {
        if (nhaTro == null || nhaTro.getTenNhaTro() == null || nhaTro.getTenNhaTro().trim().isEmpty()) {
            return null;
        }
        String name = nhaTro.getTenNhaTro().trim();
        String address = nhaTro.getDiaChi() != null ? nhaTro.getDiaChi().trim() : "";
        double lat = nhaTro.getViDo();
        double lng = nhaTro.getKinhDo();
        String geohash = nhaTro.getGeohash() != null ? nhaTro.getGeohash().trim() : "";
        if (lat != 0.0 && lng != 0.0 && geohash.isEmpty()) {
            geohash = RepairRepository.computeGeoHash(lat, lng);
        }
        return new NhaTro(name, address, lat, lng, geohash);
    }

    public static List<NhaTro> mergeLandlordProperty(List<NhaTro> existing, NhaTro newProperty) {
        List<NhaTro> merged = new ArrayList<>();
        if (existing != null) {
            for (NhaTro item : existing) {
                if (item != null) {
                    merged.add(item);
                }
            }
        }
        NhaTro normalized = normalizeLandlordProperty(newProperty);
        if (normalized != null) {
            merged.add(normalized);
        }
        return merged;
    }

    public static List<NhaTro> replaceLandlordProperty(List<NhaTro> existing, int index, NhaTro updated) {
        List<NhaTro> copy = new ArrayList<>();
        if (existing != null) {
            for (NhaTro item : existing) {
                if (item != null) {
                    copy.add(item);
                }
            }
        }
        NhaTro normalized = normalizeLandlordProperty(updated);
        if (normalized != null && index >= 0 && index < copy.size()) {
            copy.set(index, normalized);
        }
        return copy;
    }

    @Nullable
    public static List<NhaTro> removeLandlordProperty(List<NhaTro> existing, int index) {
        List<NhaTro> copy = new ArrayList<>();
        if (existing != null) {
            for (NhaTro item : existing) {
                if (item != null) {
                    copy.add(item);
                }
            }
        }
        if (copy.size() <= 1 || index < 0 || index >= copy.size()) {
            return null;
        }
        copy.remove(index);
        return copy;
    }

    public static List<String> normalizeSkillsForRole(@Nullable List<String> skills) {
        Set<String> allowed = new HashSet<>(Arrays.asList(
                Constants.CAT_DIEN,
                Constants.CAT_NUOC,
                Constants.CAT_DIEU_HOA,
                Constants.CAT_MAY_TINH,
                Constants.CAT_GIA_DUNG
        ));
        Set<String> deduped = new LinkedHashSet<>();
        if (skills != null) {
            for (String skill : skills) {
                if (skill != null) {
                    String trimmed = skill.trim();
                    if (allowed.contains(trimmed)) {
                        deduped.add(trimmed);
                    }
                }
            }
        }
        return new ArrayList<>(deduped);
    }

    public static Map<String, Object> buildProfileUpdateMap(String role,
                                                            String hoTen,
                                                            String soDienThoai,
                                                            String gioiThieu,
                                                            @Nullable String anhDaiDien,
                                                            @Nullable List<String> kyNang,
                                                            @Nullable List<NhaTro> danhSachNhaTro) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("hoTen", hoTen != null ? hoTen.trim() : "");
        updates.put("soDienThoai", soDienThoai != null ? soDienThoai.trim() : "");
        updates.put("gioiThieu", gioiThieu != null ? gioiThieu.trim() : "");
        updates.put("anhDaiDien", anhDaiDien != null ? anhDaiDien.trim() : "");

        if (Constants.ROLE_THO.equals(role)) {
            List<String> normalizedSkills = normalizeSkillsForRole(kyNang);
            if (!normalizedSkills.isEmpty()) {
                updates.put("kyNang", normalizedSkills);
            }
        } else if (Constants.ROLE_CHU_TRO.equals(role)) {
            List<NhaTro> normalizedProps = new ArrayList<>();
            if (danhSachNhaTro != null) {
                for (NhaTro prop : danhSachNhaTro) {
                    NhaTro normalized = normalizeLandlordProperty(prop);
                    if (normalized != null) {
                        normalizedProps.add(normalized);
                    }
                }
            }
            if (!normalizedProps.isEmpty()) {
                updates.put("danhSachNhaTro", normalizedProps);
            }
        }
        return updates;
    }

    public void updateUserProfile(String uid,
                                  String role,
                                  String hoTen,
                                  String soDienThoai,
                                  String gioiThieu,
                                  @Nullable String anhDaiDien,
                                  @Nullable List<String> kyNang,
                                  @Nullable List<NhaTro> danhSachNhaTro,
                                  Callback<Void> callback) {
        if (callback == null) {
            return;
        }
        if (uid == null || uid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Uid người dùng không hợp lệ"));
            return;
        }
        Map<String, Object> updates = buildProfileUpdateMap(
                role, hoTen, soDienThoai, gioiThieu, anhDaiDien, kyNang, danhSachNhaTro
        );
        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }

    // Helper kiểm tra email hợp lệ
    public static boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        return email.contains("@") && email.contains(".") && email.indexOf('@') < email.lastIndexOf('.');
    }

    // Helper kiểm tra mật khẩu hợp lệ (tối thiểu 6 ký tự theo tiêu chuẩn Firebase Auth)
    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 6;
    }

    // Helper kiểm tra tính hợp lệ của hồ sơ theo từng vai trò
    public static boolean isValidProfileForRegistration(NguoiDung profile) {
        if (profile == null || profile.getVaiTro() == null) {
            return false;
        }
        String role = profile.getVaiTro();
        if (Constants.ROLE_THO.equals(role)) {
            // Thợ phải có ít nhất 1 kỹ năng chuyên môn
            return profile.getKyNang() != null && !profile.getKyNang().isEmpty();
        }
        if (Constants.ROLE_CHU_TRO.equals(role)) {
            // Chủ trọ phải có ít nhất 1 khu trọ khai báo
            return profile.getDanhSachNhaTro() != null && !profile.getDanhSachNhaTro().isEmpty();
        }
        // Khách hàng không yêu cầu điều kiện phụ
        return Constants.ROLE_KHACH_HANG.equals(role);
    }

    // Helper xác định Activity đích tương ứng với vai trò người dùng
    public static Class<?> resolveDestinationClass(String vaiTro) {
        if (Constants.ROLE_THO.equals(vaiTro)) {
            return com.fixnow.app.ui.technician.TechnicianMainActivity.class;
        }
        if (Constants.ROLE_CHU_TRO.equals(vaiTro)) {
            return com.fixnow.app.ui.customer.CustomerMainActivity.class;
        }
        return com.fixnow.app.ui.customer.CustomerMainActivity.class; // Mặc định khách hàng
    }
}
