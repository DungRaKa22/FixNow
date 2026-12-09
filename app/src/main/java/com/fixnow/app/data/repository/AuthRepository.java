package com.fixnow.app.data.repository;

import android.text.TextUtils;
import android.util.Patterns;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.utils.Constants;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.Serializable;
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

    @Keep
    public static final class PendingGoogleUser implements Serializable {
        private final String uid;
        private final String email;
        private final String displayName;
        private final String photoUrl;

        public PendingGoogleUser(@Nullable String uid,
                                 @Nullable String email,
                                 @Nullable String displayName,
                                 @Nullable String photoUrl) {
            this.uid = uid != null ? uid.trim() : "";
            this.email = email != null ? email.trim() : "";
            this.displayName = sanitizeDisplayName(displayName);
            this.photoUrl = sanitizeAvatarUrl(photoUrl);
        }

        @NonNull
        public String getUid() {
            return uid;
        }

        @NonNull
        public String getEmail() {
            return email;
        }

        @NonNull
        public String getDisplayName() {
            return displayName;
        }

        @NonNull
        public String getPhotoUrl() {
            return photoUrl;
        }
    }

    @Keep
    public static final class GoogleAuthOutcome {
        @Nullable
        public final NguoiDung existingUser;
        @Nullable
        public final PendingGoogleUser pendingGoogleUser;

        private GoogleAuthOutcome(@Nullable NguoiDung existingUser,
                                  @Nullable PendingGoogleUser pendingGoogleUser) {
            this.existingUser = existingUser;
            this.pendingGoogleUser = pendingGoogleUser;
        }

        @NonNull
        public static GoogleAuthOutcome existing(@NonNull NguoiDung user) {
            return new GoogleAuthOutcome(user, null);
        }

        @NonNull
        public static GoogleAuthOutcome needsOnboarding(@NonNull PendingGoogleUser pendingUser) {
            return new GoogleAuthOutcome(null, pendingUser);
        }

        public boolean isExistingUser() {
            return existingUser != null;
        }

        @Nullable
        public NguoiDung getExistingUser() {
            return existingUser;
        }

        @Nullable
        public PendingGoogleUser getPendingGoogleUser() {
            return pendingGoogleUser;
        }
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
        return auth != null && auth.getCurrentUser() != null;
    }

    public String getCurrentUserId() {
        FirebaseUser user = auth != null ? auth.getCurrentUser() : null;
        return user != null ? user.getUid() : null;
    }

    public void signOut() {
        if (auth != null) {
            auth.signOut();
        }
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
                        profile.setDiaChiGoc(sanitizeBaseAddress(profile.getDiaChiGoc()));
                        normalizeBaseCoordinates(profile);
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

    @Nullable
    public PendingGoogleUser getPendingGoogleUser() {
        FirebaseUser firebaseUser = auth != null ? auth.getCurrentUser() : null;
        if (firebaseUser == null) {
            return null;
        }
        return buildPendingGoogleUser(firebaseUser);
    }

    @NonNull
    private static PendingGoogleUser buildPendingGoogleUser(@NonNull FirebaseUser firebaseUser) {
        String rawPhotoUrl = firebaseUser.getPhotoUrl() != null
                ? firebaseUser.getPhotoUrl().toString()
                : "";
        return new PendingGoogleUser(
                firebaseUser.getUid(),
                firebaseUser.getEmail(),
                firebaseUser.getDisplayName(),
                rawPhotoUrl
        );
    }

    public void signInWithGoogleIdToken(String idToken, Callback<GoogleAuthOutcome> callback) {
        if (callback == null) {
            return;
        }
        String trimmedToken = idToken != null ? idToken.trim() : "";
        if (trimmedToken.isEmpty()) {
            callback.onError(new IllegalArgumentException("Không nhận được mã xác thực Google hợp lệ"));
            return;
        }
        if (auth == null) {
            callback.onError(new IllegalStateException("Dịch vụ xác thực chưa sẵn sàng"));
            return;
        }
        AuthCredential credential = GoogleAuthProvider.getCredential(trimmedToken, null);
        auth.signInWithCredential(credential)
                .addOnSuccessListener(authResult -> resolveAuthenticatedGoogleUser(callback))
                .addOnFailureListener(callback::onError);
    }

    public void resolveAuthenticatedGoogleUser(Callback<GoogleAuthOutcome> callback) {
        if (callback == null) {
            return;
        }
        FirebaseUser firebaseUser = auth != null ? auth.getCurrentUser() : null;
        if (firebaseUser == null || firebaseUser.getUid() == null || firebaseUser.getUid().trim().isEmpty()) {
            callback.onError(new IllegalStateException("Không tìm thấy phiên đăng nhập Google"));
            return;
        }
        if (firestore == null) {
            callback.onError(new IllegalStateException("Cơ sở dữ liệu chưa sẵn sàng"));
            return;
        }
        String uid = firebaseUser.getUid();
        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        NguoiDung existingUser = documentSnapshot.toObject(NguoiDung.class);
                        if (existingUser != null) {
                            callback.onSuccess(GoogleAuthOutcome.existing(existingUser));
                            return;
                        }
                    }
                    callback.onSuccess(GoogleAuthOutcome.needsOnboarding(buildPendingGoogleUser(firebaseUser)));
                })
                .addOnFailureListener(callback::onError);
    }

    public void completeGoogleRegistration(NguoiDung profile, Callback<NguoiDung> callback) {
        if (callback == null) {
            return;
        }
        PendingGoogleUser googleUser = getPendingGoogleUser();
        if (googleUser == null || googleUser.getUid().isEmpty()) {
            callback.onError(new IllegalStateException("Phiên đăng nhập Google không tồn tại hoặc đã hết hạn"));
            return;
        }
        String email = googleUser.getEmail();
        if (!isValidEmail(email) || email.length() < 5 || email.length() > 254) {
            callback.onError(new IllegalArgumentException("Email tài khoản Google không hợp lệ"));
            return;
        }
        if (profile == null) {
            callback.onError(new IllegalArgumentException("Hồ sơ đăng ký không hợp lệ"));
            return;
        }

        String sanitizedName = sanitizeDisplayName(profile.getHoTen());
        if (sanitizedName.isEmpty()) {
            sanitizedName = sanitizeDisplayName(googleUser.getDisplayName());
        }
        if (sanitizedName.isEmpty()) {
            callback.onError(new IllegalArgumentException("Vui lòng nhập họ và tên"));
            return;
        }

        if (!isValidPhone(profile.getSoDienThoai())) {
            callback.onError(new IllegalArgumentException("Vui lòng nhập số điện thoại hợp lệ"));
            return;
        }
        String sanitizedPhone = profile.getSoDienThoai().trim();

        String role = profile.getVaiTro();
        if (Constants.ROLE_THO.equals(role)) {
            profile.setKyNang(normalizeSkillsForRole(profile.getKyNang()));
            profile.setDanhSachNhaTro(new ArrayList<>());
        } else if (Constants.ROLE_CHU_TRO.equals(role)) {
            List<NhaTro> normalizedProps = new ArrayList<>();
            if (profile.getDanhSachNhaTro() != null) {
                for (NhaTro item : profile.getDanhSachNhaTro()) {
                    NhaTro normalized = normalizeLandlordProperty(item);
                    if (normalized != null) {
                        if (normalized.getTenNhaTro().length() > 100) {
                            normalized.setTenNhaTro(normalized.getTenNhaTro().substring(0, 100));
                        }
                        if (normalized.getDiaChi() != null && normalized.getDiaChi().length() > 300) {
                            normalized.setDiaChi(normalized.getDiaChi().substring(0, 300));
                        }
                        normalizedProps.add(normalized);
                    }
                    if (normalizedProps.size() >= 50) {
                        break;
                    }
                }
            }
            profile.setDanhSachNhaTro(normalizedProps);
            profile.setKyNang(new ArrayList<>());
        } else if (Constants.ROLE_KHACH_HANG.equals(role)) {
            profile.setKyNang(new ArrayList<>());
            profile.setDanhSachNhaTro(new ArrayList<>());
        }

        if (!isValidProfileForRegistration(profile)) {
            callback.onError(new IllegalArgumentException("Hồ sơ đăng ký không hợp lệ"));
            return;
        }

        String profileAvatar = sanitizeAvatarUrl(profile.getAnhDaiDien());
        String finalAvatar = !profileAvatar.isEmpty()
                ? profileAvatar
                : sanitizeAvatarUrl(googleUser.getPhotoUrl());

        profile.setUid(googleUser.getUid());
        profile.setEmail(email);
        profile.setHoTen(sanitizedName);
        profile.setSoDienThoai(sanitizedPhone);
        profile.setAnhDaiDien(finalAvatar);
        profile.setDiaChiGoc(sanitizeBaseAddress(profile.getDiaChiGoc()));
        normalizeBaseCoordinates(profile);
        profile.setTrangThaiTrucTuyen(Constants.ROLE_THO.equals(role));
        profile.setDiemDanhGia(0.0);
        profile.setSoDonHoanThanh(0);
        profile.setNgayTao(System.currentTimeMillis());
        if (profile.getGioiThieu() != null && profile.getGioiThieu().length() > 1000) {
            profile.setGioiThieu(profile.getGioiThieu().substring(0, 1000));
        }
        if (profile.getGeohash() != null && profile.getGeohash().length() > 20) {
            profile.setGeohash(profile.getGeohash().substring(0, 20));
        }

        persistNewUserProfile(googleUser.getUid(), profile, callback);
    }

    protected void persistNewUserProfile(@NonNull String uid,
                                         @NonNull NguoiDung profile,
                                         @NonNull Callback<NguoiDung> callback) {
        if (firestore == null) {
            callback.onError(new IllegalStateException("Cơ sở dữ liệu chưa sẵn sàng"));
            return;
        }
        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .set(profile)
                .addOnSuccessListener(aVoid -> callback.onSuccess(profile))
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
        return buildProfileUpdateMap(
                role, hoTen, soDienThoai, gioiThieu, anhDaiDien, kyNang, danhSachNhaTro,
                null, null, null, null
        );
    }

    public static Map<String, Object> buildProfileUpdateMap(String role,
                                                            String hoTen,
                                                            String soDienThoai,
                                                            String gioiThieu,
                                                            @Nullable String anhDaiDien,
                                                            @Nullable List<String> kyNang,
                                                            @Nullable List<NhaTro> danhSachNhaTro,
                                                            @Nullable String diaChiGoc,
                                                            @Nullable Double viDo,
                                                            @Nullable Double kinhDo,
                                                            @Nullable String geohash) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("hoTen", hoTen != null ? hoTen.trim() : "");
        updates.put("soDienThoai", soDienThoai != null ? soDienThoai.trim() : "");
        updates.put("gioiThieu", gioiThieu != null ? gioiThieu.trim() : "");
        updates.put("anhDaiDien", anhDaiDien != null ? anhDaiDien.trim() : "");

        if (diaChiGoc != null) {
            updates.put("diaChiGoc", sanitizeBaseAddress(diaChiGoc));
        }
        if (viDo != null && kinhDo != null && isValidCoordinateBounds(viDo, kinhDo)) {
            if (viDo != 0.0 || kinhDo != 0.0) {
                updates.put("viDo", viDo);
                updates.put("kinhDo", kinhDo);
                String normalizedHash = geohash != null ? geohash.trim() : "";
                if (normalizedHash.isEmpty()) {
                    normalizedHash = RepairRepository.computeGeoHash(viDo, kinhDo);
                }
                updates.put("geohash", normalizedHash.length() > 20 ? normalizedHash.substring(0, 20) : normalizedHash);
            } else {
                updates.put("viDo", 0.0);
                updates.put("kinhDo", 0.0);
                updates.put("geohash", "");
            }
        }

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

    public static Map<String, Object> buildBaseAddressUpdateMap(@Nullable String diaChiGoc,
                                                                double viDo,
                                                                double kinhDo,
                                                                @Nullable String geohash) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("diaChiGoc", sanitizeBaseAddress(diaChiGoc));
        if (isValidCoordinateBounds(viDo, kinhDo) && (viDo != 0.0 || kinhDo != 0.0)) {
            updates.put("viDo", viDo);
            updates.put("kinhDo", kinhDo);
            String normalizedHash = geohash != null ? geohash.trim() : "";
            if (normalizedHash.isEmpty()) {
                normalizedHash = RepairRepository.computeGeoHash(viDo, kinhDo);
            }
            updates.put("geohash", normalizedHash.length() > 20 ? normalizedHash.substring(0, 20) : normalizedHash);
        } else {
            updates.put("viDo", 0.0);
            updates.put("kinhDo", 0.0);
            updates.put("geohash", "");
        }
        return updates;
    }

    public void updateBaseAddress(String uid,
                                  @Nullable String diaChiGoc,
                                  double viDo,
                                  double kinhDo,
                                  @Nullable String geohash,
                                  Callback<Void> callback) {
        if (callback == null) {
            return;
        }
        if (uid == null || uid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Uid người dùng không hợp lệ"));
            return;
        }
        if (firestore == null) {
            callback.onError(new IllegalStateException("Cơ sở dữ liệu chưa sẵn sàng"));
            return;
        }
        Map<String, Object> updates = buildBaseAddressUpdateMap(diaChiGoc, viDo, kinhDo, geohash);
        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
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
        updateUserProfile(
                uid, role, hoTen, soDienThoai, gioiThieu, anhDaiDien, kyNang, danhSachNhaTro,
                null, null, null, null, callback
        );
    }

    public void updateUserProfile(String uid,
                                  String role,
                                  String hoTen,
                                  String soDienThoai,
                                  String gioiThieu,
                                  @Nullable String anhDaiDien,
                                  @Nullable List<String> kyNang,
                                  @Nullable List<NhaTro> danhSachNhaTro,
                                  @Nullable String diaChiGoc,
                                  @Nullable Double viDo,
                                  @Nullable Double kinhDo,
                                  @Nullable String geohash,
                                  Callback<Void> callback) {
        if (callback == null) {
            return;
        }
        if (uid == null || uid.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Uid người dùng không hợp lệ"));
            return;
        }
        Map<String, Object> updates = buildProfileUpdateMap(
                role, hoTen, soDienThoai, gioiThieu, anhDaiDien, kyNang, danhSachNhaTro,
                diaChiGoc, viDo, kinhDo, geohash
        );
        firestore.collection(Constants.COLLECTION_NGUOI_DUNG)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }

    @NonNull
    public static String sanitizeAvatarUrl(@Nullable String rawUrl) {
        if (rawUrl == null) {
            return "";
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty() || trimmed.length() > 1000) {
            return "";
        }
        if (trimmed.indexOf('\n') >= 0 || trimmed.indexOf('\r') >= 0) {
            return "";
        }
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            return trimmed;
        }
        return "";
    }

    @NonNull
    public static String sanitizeBaseAddress(@Nullable String rawAddress) {
        if (rawAddress == null) {
            return "";
        }
        String trimmed = rawAddress.trim();
        if (trimmed.length() > 300) {
            return trimmed.substring(0, 300);
        }
        return trimmed;
    }

    private static boolean isValidCoordinateBounds(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90.0 && lat <= 90.0
                && lng >= -180.0 && lng <= 180.0;
    }

    private static void normalizeBaseCoordinates(@NonNull NguoiDung profile) {
        double lat = profile.getViDo();
        double lng = profile.getKinhDo();
        if (isValidCoordinateBounds(lat, lng) && (lat != 0.0 || lng != 0.0)) {
            String hash = profile.getGeohash() != null ? profile.getGeohash().trim() : "";
            if (hash.isEmpty()) {
                hash = RepairRepository.computeGeoHash(lat, lng);
            }
            profile.setGeohash(hash.length() > 20 ? hash.substring(0, 20) : hash);
        } else {
            profile.setViDo(0.0);
            profile.setKinhDo(0.0);
            profile.setGeohash("");
        }
    }

    @NonNull
    public static String sanitizeDisplayName(@Nullable String rawName) {
        if (rawName == null) {
            return "";
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > 100) {
            return trimmed.substring(0, 100);
        }
        return trimmed;
    }

    public static boolean isValidPhone(@Nullable String rawPhone) {
        if (rawPhone == null) {
            return false;
        }
        int len = rawPhone.trim().length();
        return len >= 1 && len <= 20;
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
