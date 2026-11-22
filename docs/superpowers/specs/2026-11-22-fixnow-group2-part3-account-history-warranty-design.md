# FixNow Group 2 — Part 3 Design: Quên Mật Khẩu, Quản Lý Hồ Sơ, Lịch Sử Thu Nhập Thợ & Sổ Bảo Hành Mở Rộng

**Ngày:** 2026-11-22  
**Phạm vi:** Nhóm 2 — Phần 3 (triển khai độc lập trước các phần Video `ExoPlayer`, Marker Thợ trên bản đồ Khách và Âm báo/Haptic)  
**Trạng thái:** Ready for User Approval (đã qua Builder Review)

---

## 1. Mục tiêu & Lý do (Intent & Why)

Sau khi hoàn thiện lõi MVP, nâng cấp UX/UI FixBot, tách 10 `ViewModel` chuẩn MVVM và cấu hình môi trường live (Firebase Auth, Firestore Rules/Indexes, Gemini API, Cloudinary Unsigned), người dùng thực tế vẫn còn 4 điểm nghẽn thường gặp trong vòng đời sử dụng hằng ngày:
1. **Không tự khôi phục được mật khẩu** khi quên trên màn hình đăng nhập.
2. **Không thể sửa thông tin cá nhân** sau khi đăng ký (tên, SĐT, giới thiệu, ảnh đại diện, sửa/xóa khu trọ của `CHU_TRO`, thay đổi chuyên môn `kyNang` của `THO`).
3. **Thợ (`THO`) chưa có màn hình xem lịch sử đơn đã hoàn thành & thống kê thu nhập** theo tháng / tổng thể.
4. **Khách hàng xem Sổ bảo hành (`WarrantyHistoryActivity`)** chưa thể gọi lại thợ cũ trực tiếp (do thiếu `soDienThoaiTho` trong `BaoHanhDanhGia`) hoặc tạo nhanh yêu cầu bảo hành lại từ chính thẻ bảo hành.

Phần 3 giải quyết trọn vẹn 4 luồng này thành một đợt nâng cấp độc lập, nhất quán với kiến trúc MVVM, Light M3 Expressive + FixBot và giới hạn gói Spark miễn phí.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
- Cho phép khôi phục mật khẩu qua email (`FirebaseAuth.sendPasswordResetEmail`) ngay tại `LoginActivity`.
- Cung cấp màn hình `ProfileActivity` (MVVM `ProfileViewModel`) cho cả 3 vai trò (`KHACH_HANG`, `CHU_TRO`, `THO`), gồm upload ảnh đại diện lên Cloudinary Unsigned và hiển thị ảnh thật trên Avatar của `CustomerMainActivity` & `TechnicianMainActivity`.
- Cung cấp màn hình `TechnicianHistoryActivity` (MVVM `TechnicianHistoryViewModel`) hiển thị tổng thu nhập, thu nhập tháng hiện tại, số đơn, điểm trung bình, bộ lọc *(Tất cả / Tháng này)* và danh sách các đơn đã nghiệm thu của Thợ.
- Lưu `soDienThoaiTho` vào `BaoHanhDanhGia`, nâng Room DB từ `version = 1` lên `version = 2` bằng `MIGRATION_1_2` không mất dữ liệu cũ, bổ sung nút **Gọi thợ** (`ACTION_DIAL`) & **Yêu cầu bảo hành lại** / **Đặt sửa lại** trên thẻ bảo hành, nối sang `CreateRequestActivity` có điền sẵn danh mục & mô tả.
- Cập nhật 1 trường `soDienThoaiTho` (nullable) trong `firestore.rules` thông qua subagent chuyên trách `firestore-rules-author`.

### Non-Goals (để dành cho các phần độc lập khác)
- Đăng nhập mạng xã hội (Google / Zalo OAuth) — giữ gọn Email/Password trên gói Spark.
- Chuyển/chỉ định đơn bảo hành riêng tư bỏ qua cơ chế phát sóng 5 km (`maThoChiDinh`, `maBaoHanhGoc`).
- Quay/upload/phát Video sự cố (`ExoPlayer`), Marker Thợ trực tuyến trên bản đồ Khách, Âm báo/Haptic.
- Cloud Functions hoặc backend server ngoài.

### Anti-Goals (các lỗi tuyệt đối phải tránh)
- **Không phá vỡ `firestore.rules`**:
  - Không cho `CHU_TRO` xóa hết khu trọ cuối cùng (`danhSachNhaTro.size() >= 1`).
  - Không cho `THO` bỏ chọn hết chuyên môn (`kyNang.size() >= 1`).
  - Không gửi nhầm trường bất biến (`uid`, `email`, `vaiTro`, `diemDanhGia`, `soDonHoanThanh`, `ngayTao`) khi tự sửa hồ sơ.
- **Không làm mất cache bảo hành offline**: Dùng `MIGRATION_1_2` (`ALTER TABLE bao_hanh_danh_gia ADD COLUMN soDienThoaiTho TEXT`) thay vì dựa vào destructive migration.
- **Không phát sinh thêm Firestore Composite Index mới**: Truy vấn lịch sử Thợ lọc theo `whereEqualTo("maTho", techId)` và sắp xếp theo `ngayHoanThanh` giảm dần trên client.
- **Không phá vỡ bộ kiểm thử hiện có**: Toàn bộ 21 bộ unit test (81 tests) và 5 bộ Espresso test phải tiếp tục pass sau thay đổi.

---

## 3. Ràng buộc hệ thống (Constraints)

- **Stack**: Android Native, Java 17, Gradle Kotlin DSL, ViewBinding, `androidx.lifecycle` ViewModel + LiveData, Room `2.6.1`, Glide `4.16.0`, Cloudinary Android SDK `2.8.0` (Unsigned preset), Firebase Auth + Firestore (BOM `33.5.1`).
- **UI/Theme**: Khóa Light Mode (`Theme.Fixnow`, M3 Expressive, Primary Navy `#0B3954`, Accent Coral `#FF6B35`, Success Teal `#00897B`), dùng `VectorDrawable`, không dùng emoji thô, đồng nhất phong cách FixBot.
- **Security Rules**:
  - `nguoi_dung/{userId}` đã mở sẵn self-update cho `['danhSachNhaTro', 'trangThaiTrucTuyen', 'viDo', 'kinhDo', 'geohash', 'hoTen', 'soDienThoai', 'anhDaiDien', 'gioiThieu', 'kyNang']`.
  - `bao_hanh_danh_gia/{warrantyId}` đã mở sẵn `read` cho `resource.data.maTho == request.auth.uid`, nhưng `isValidWarrantyRecord` đang dùng `hasOnlyAllowedFields(...)` chưa có `soDienThoaiTho` → **bắt buộc giao `firestore-rules-author`** bổ sung `soDienThoaiTho` (optional/nullable string `0..20`) để không gãy `completeJobAndReviewTransaction` và vẫn tương thích ngược bản ghi cũ.

---

## 4. Các phương án đã cân nhắc (Approaches)

### Phương án 1 (Đã chọn) — Tinh gọn, tận dụng luồng cốt lõi & tối thiểu đụng Firebase Console
- Quên mật khẩu dùng `FirebaseAuth.sendPasswordResetEmail` trên `LoginActivity`.
- Hồ sơ cá nhân dùng `ProfileActivity` mở từ Avatar Top Bar của Khách & Thợ; tái sử dụng `MediaCompressor` + `CloudinaryUploader` cho ảnh đại diện.
- Lịch sử & thu nhập Thợ đọc trực tiếp từ `bao_hanh_danh_gia` theo `maTho` + sort client-side (0 Composite Index mới).
- Sổ bảo hành lưu thêm `soDienThoaiTho` (`MIGRATION_1_2` + thêm 1 trường nullable trong `firestore.rules`); nút **Gọi thợ** dùng `ACTION_DIAL`, nút **Yêu cầu bảo hành lại** mở `CreateRequestActivity` điền sẵn `chuyenMon` & mô tả tham chiếu `#BH-...` + tên thợ cũ.
- **Lý do chọn**: Đáp ứng trọn vẹn nhu cầu thực tế (khách gọi thẳng thợ cũ hoặc phát sóng đơn bảo hành nhanh nếu thợ bận), không làm phình state machine của `YeuCauSuaChua`, không cần thêm Composite Index trên Firebase Console.

### Phương án 2 (Không chọn) — Đơn bảo hành chỉ định đích danh thợ cũ
- Bổ sung `maBaoHanhGoc` và cơ chế chỉ định đích danh thợ cũ trên `YeuCauSuaChua`, thêm nhánh Rules mới và mục đơn chỉ định trên màn Radar của Thợ.
- **Lý do loại**: Phức tạp hóa state machine `yeu_cau_sua_chua` & `firestore.rules`; rủi ro treo đơn nếu thợ cũ ngoại tuyến hoặc không còn nhận việc.

---

## 5. Thiết kế chi tiết 4 hạng mục

### 5.1. Quên mật khẩu (`LoginActivity` + `LoginViewModel` + `AuthRepository`)
- **Repository (`AuthRepository.java`)**:
  - Thêm `sendPasswordResetEmail(String email, Callback<Void> callback)` gọi `auth.sendPasswordResetEmail(email.trim())`, trả thành công hoặc `Exception`.
- **ViewModel (`LoginViewModel.java`)**:
  - Thêm LiveData `isResettingPassword` (`Boolean`), `resetEmailError` (`String`), `resetEmailSent` (`Boolean`).
  - Thêm `sendPasswordReset(String rawEmail)`: validate bằng `AuthRepository.isValidEmail`; nếu hợp lệ gọi `authRepository.sendPasswordResetEmail`, thành công phát `toastMessage = "Đã gửi email đặt lại mật khẩu. Vui lòng kiểm tra hộp thư!"` và `resetEmailSent = true`.
  - Hỗ trợ `clearResetState()` khi mở/đóng dialog.
- **UI (`activity_login.xml` + `LoginActivity.java`)**:
  - Thêm `TextView` `@+id/tvForgotPassword` (`"Quên mật khẩu?"`, căn phải, màu `primary`, bold, `paddingVertical="6dp"`) ngay giữa `tilPassword` và `btnLogin`.
  - Bấm `tvForgotPassword` mở `MaterialAlertDialogBuilder` chứa `TextInputLayout` + `TextInputEditText` (điền sẵn nội dung hiện có từ `binding.etEmail` nếu có), nút Positive `"Gửi liên kết"` và Negative `"Hủy"`. Giữ dialog mở nếu lỗi validate email, tự đóng khi `resetEmailSent == true`.

### 5.2. Quản lý Hồ sơ cá nhân & Ảnh đại diện (`ProfileActivity` + `ProfileViewModel` + `AuthRepository`)
- **Điểm vào & đồng bộ Avatar trên màn hình chính**:
  - `activity_customer_main.xml` (`cardUserAvatar`) & `activity_technician_main.xml` (`cardTechAvatar`):
    - Thêm `ImageView` (`ivUserAvatar` / `ivTechAvatar`, `match_parent`, `scaleType="centerCrop"`, `visibility="gone"`) bên trong card avatar cạnh `TextView` chữ viết tắt.
    - Khi `NguoiDung.anhDaiDien` là URL hợp lệ (`http://` hoặc `https://`), tải ảnh bằng `Glide` (`circleCrop()`) vào `ImageView` và ẩn `TextView` chữ viết tắt; ngược lại hiện chữ viết tắt.
    - Bấm `cardUserAvatar` / `cardTechAvatar` mở `ProfileActivity` thông qua `ActivityResultLauncher<Intent>` (hoặc `onResume()` tải lại `loadUserProfile()` khi nhận `RESULT_OK`) để tên, ảnh đại diện, danh sách nhà trọ và kỹ năng cập nhật ngay lập tức.
- **Repository (`AuthRepository.java`)**:
  - Thêm `updateUserProfile(String uid, String role, String hoTen, String soDienThoai, String gioiThieu, @Nullable String anhDaiDien, @Nullable List<String> kyNang, @Nullable List<NhaTro> danhSachNhaTro, Callback<Void> callback)`:
    - Chỉ put vào `Map<String, Object>` các trường hợp lệ theo `firestore.rules`:
      - Luôn cập nhật: `hoTen`, `soDienThoai`, `gioiThieu`, `anhDaiDien` (null/"" nếu chưa có ảnh, hoặc URL Cloudinary `https://...`).
      - Chỉ put `kyNang` khi `Constants.ROLE_THO.equals(role)` và `kyNang != null && !kyNang.isEmpty()`.
      - Chỉ put `danhSachNhaTro` khi `Constants.ROLE_CHU_TRO.equals(role)` và `danhSachNhaTro != null && !danhSachNhaTro.isEmpty()`.
    - Thực thi `firestore.collection(COLLECTION_NGUOI_DUNG).document(uid).update(updates)`.
  - Thêm các helper thuần có thể unit-test:
    - `replaceLandlordProperty(List<NhaTro> existing, int index, NhaTro updated)`
    - `removeLandlordProperty(List<NhaTro> existing, int index)` (trả `null` hoặc giữ nguyên kèm lỗi nếu `existing.size() <= 1`)
    - `normalizeSkillsForRole(List<String> skills)` (khử trùng lặp, chỉ giữ mã nằm trong 5 mã chuyên môn chuẩn).
- **ViewModel (`ProfileViewModel.java`)**:
  - Hỗ trợ constructor mặc định và constructor tiêm phụ thuộc (`AuthRepository`, `ImageFileCompressor`, `ImageUploader`, `Executor`) giống `CreateRequestViewModel` / `ActiveJobProgressViewModel` để dễ viết JVM unit test.
  - State: `userProfile`, `isLoading`, `isSaving`, `isUploadingAvatar`, `avatarUrl`, `landlordProperties`, `selectedSkills`, `nameError`, `phoneError`, `toastMessage`, `saveSuccess`.
  - Nghiệp vụ:
    - `loadProfile()`: tải hồ sơ hiện tại và khởi tạo `avatarUrl`, `landlordProperties`, `selectedSkills`.
    - `uploadAvatar(Context, Uri)`: nén ảnh bằng `MediaCompressor.compressToTempFile`, upload qua `CloudinaryUploader.uploadFile`, cập nhật `avatarUrl` khi thành công.
    - `addProperty(NhaTro)` / `editProperty(int, NhaTro)` / `deleteProperty(int)`: cập nhật danh sách trong `landlordProperties`; nếu `size <= 1` khi xóa, phát `toastMessage = "Chủ trọ cần giữ ít nhất 1 cơ sở nhà trọ"`.
    - `toggleSkill(String)` / `setSelectedSkills(List<String>)`: quản lý kỹ năng `THO`.
    - `saveProfile(hoTen, soDienThoai, gioiThieu)`: kiểm tra `hoTen` (1..100), `soDienThoai` (1..20), `gioiThieu` (<= 1000), `THO` có >= 1 kỹ năng, `CHU_TRO` có >= 1 nhà trọ; gọi `authRepository.updateUserProfile(...)`; thành công phát `saveSuccess = true`.
- **UI (`activity_profile.xml` + `ProfileActivity.java`)**:
  - `MaterialToolbar` có nút Back và tiêu đề `"Hồ sơ cá nhân"`.
  - Header Avatar tròn `88dp` (hiển thị ảnh hoặc chữ viết tắt), badge vai trò (`Khách hàng` / `Chủ nhà trọ` / `Thợ sửa chữa`), email chỉ đọc (`tvProfileEmail`), nút `"Đổi ảnh đại diện"` (`GetContent("image/*")`) kèm spinner khi đang upload.
  - Card thông tin cơ bản: `etProfileName`, `etProfilePhone`, `etProfileBio`.
  - Card riêng `CHU_TRO` (`cardProfileLandlord`, `visibility="gone"` với vai trò khác): danh sách `NhaTro` render gọn bằng `LinearLayout` container (mỗi mục có tên, địa chỉ, nút `Sửa`, nút `Xóa`) + nút `"Thêm cơ sở trọ"`. Dialog thêm/sửa dùng `MaterialAlertDialogBuilder` tương tự `CustomerMainActivity`.
  - Card riêng `THO` (`cardProfileTechSkills`, `visibility="gone"` với vai trò khác): `ChipGroup` 5 chip chuyên môn (`DIEN`, `NUOC`, `DIEU_HOA`, `MAY_TINH`, `GIA_DUNG`).
  - Nút chính `"Lưu thay đổi"` (`btnSaveProfile`) + `ProgressBar`. Khi lưu xong trả `setResult(RESULT_OK)` và `finish()`.
  - Khai báo `.ui.profile.ProfileActivity` trong `AndroidManifest.xml`.

### 5.3. Lịch sử đơn & Thống kê thu nhập Thợ (`TechnicianHistoryActivity` + `TechnicianHistoryViewModel` + `TechnicianHistoryAdapter`)
- **Điểm vào tại `TechnicianMainActivity`**:
  - Thêm `ImageButton` `@+id/btnTechHistory` (icon vector mới `ic_history`, `40dp`, đặt cạnh `btnLogout` trên top bar của `activity_technician_main.xml`) và gắn click mở `TechnicianHistoryActivity`.
  - Đồng thời bấm vào cụm `layoutTechInfo` (`tvTechStats`) cũng mở `TechnicianHistoryActivity`.
- **Repository (`ReviewWarrantyRepository.java`)**:
  - Thêm `fetchTechnicianCompletedJobs(String techId, Callback<List<BaoHanhDanhGia>> callback)`:
    - Truy vấn `firestore.collection(Constants.COLLECTION_BAO_HANH).whereEqualTo("maTho", techId).get()`.
    - Sắp xếp danh sách kết quả theo `ngayHoanThanh` giảm dần ngay trên client (`Long.compare(b.getNgayHoanThanh(), a.getNgayHoanThanh())`).
    - Không cần tạo thêm Composite Index trên Firebase Console; tương thích trực tiếp với `firestore.rules` dòng 597 (`resource.data.maTho == request.auth.uid`).
- **ViewModel (`TechnicianHistoryViewModel.java`)**:
  - Hằng số bộ lọc: `FILTER_ALL = "ALL"`, `FILTER_THIS_MONTH = "THIS_MONTH"`.
  - Lớp giá trị bất biến `EarningsSummary` gồm: `totalRevenue` (`long`), `monthlyRevenue` (`long`), `totalCompletedJobs` (`int`), `monthlyCompletedJobs` (`int`), `averageRating` (`double`), `displayedRecords` (`List<BaoHanhDanhGia>`).
  - Hàm thuần tĩnh `computeSummary(List<BaoHanhDanhGia> allRecords, String filter, long nowMillis)` (dùng `Calendar` theo múi giờ máy để xác định cùng tháng & năm với `nowMillis`).
  - LiveData: `isLoading`, `selectedFilter`, `summary`, `errorMessage`.
- **UI (`activity_technician_history.xml` + `item_technician_history.xml` + `TechnicianHistoryAdapter.java`)**:
  - `MaterialToolbar` có nút Back + tiêu đề `"Lịch sử & Thu nhập"`.
  - Hero Card thống kê thu nhập (nền gradient Navy `bg_hero_gradient` + linh vật FixBot `ic_mascot_fixbot_warranty`):
    - Hiển thị nổi bật doanh thu theo bộ lọc hiện tại (định dạng `RepairRepository.formatVnd(...)`), dòng phụ so sánh doanh thu tháng này / tổng tích lũy, 2 chỉ số phụ **Số đơn hoàn thành** và **Đánh giá trung bình (`★ X.X`)**.
  - `ChipGroup` đơn chọn: Chip `"Tất cả"` (`chipFilterAll`) và Chip `"Tháng này"` (`chipFilterThisMonth`).
  - `RecyclerView` (`rvTechHistory`) với `TechnicianHistoryAdapter`:
    - Mỗi card `item_technician_history.xml` hiển thị: badge chuyên môn (tái dùng `NearbyJobAdapter.bindCategoryBadge`), mã `#maHoSo`, tóm tắt sự cố (`tomTatSuCo`), ngày hoàn thành (`dd/MM/yyyy`), thu nhập (`+XXX.XXX ₫` màu xanh teal), điểm sao đánh giá, thời hạn bảo hành (nếu `> 0`), và hộp nhận xét của khách hàng (ẩn nếu `nhanXet` rỗng).
  - Trạng thái rỗng (`layoutEmptyTechHistory`) kèm FixBot khi chưa có đơn hoàn thành nào trong bộ lọc.
  - Khai báo `.ui.technician.TechnicianHistoryActivity` trong `AndroidManifest.xml`.

### 5.4. Sổ bảo hành mở rộng: Gọi thợ & Yêu cầu bảo hành lại
- **Model & Room DB**:
  - `BaoHanhDanhGia.java`:
    - Thêm trường `private String soDienThoaiTho;` cùng `getSoDienThoaiTho()` / `setSoDienThoaiTho(String)`.
    - Giữ nguyên constructor 15 tham số cũ (gọi sang constructor 16 tham số với `""`) để không phá vỡ bất kỳ unit test hoặc caller cũ nào; thêm constructor 16 tham số có `soDienThoaiTho`.
  - `FixNowDatabase.java`:
    - Nâng `version = 1` → `version = 2`.
    - Khai báo hằng `MIGRATION_1_2` chạy `ALTER TABLE bao_hanh_danh_gia ADD COLUMN soDienThoaiTho TEXT` và gắn `.addMigrations(MIGRATION_1_2)` vào `Room.databaseBuilder(...)`.
  - `ReviewWarrantyRepository.buildBaoHanhEntity(...)`:
    - Điền `soDienThoaiTho = request.getSoDienThoaiTho() != null ? request.getSoDienThoaiTho().trim() : ""`.
- **Firestore Security Rules (`firestore.rules`)**:
  - Giao subagent `firestore-rules-author` cập nhật duy nhất `isValidWarrantyRecord`: thêm `'soDienThoaiTho'` vào `hasOnlyAllowedFields(...)` và kiểm tra `isNullableString(data, 'soDienThoaiTho', 0, 20)` (không thêm vào `hasRequiredFields` để giữ tương thích ngược với dữ liệu cũ).
  - **Phạm vi triển khai Rules (Quyết định từ môi trường hiện tại)**: Kế hoạch chỉ cập nhật file `firestore.rules` trong repo (không tự chạy `firebase deploy` vì máy không cài `firebase` CLI và chưa có `.firebaserc`). **Cổng bắt buộc trước khi test nghiệm thu live**: người dùng cần copy lại nội dung `firestore.rules` mới dán vào `Firebase Console → Firestore → Rules → Publish` trước khi chạy luồng nghiệm thu (`completeJobAndReviewTransaction`) trên thiết bị thật để tránh lỗi `PERMISSION_DENIED`.
- **UI & Luồng thao tác (`item_bao_hanh.xml` + `WarrantyHistoryAdapter.java` + `WarrantyHistoryActivity.java` + `CreateRequestActivity.java`)**:
  - Trong `item_bao_hanh.xml`: Thêm hàng nút thao tác phía dưới `tvTermsPreview`:
    - `btnCallWarrantyTech` (Outlined button `"Gọi thợ"` với icon `ic_phone`): chỉ hiện (`VISIBLE`) khi `item.getSoDienThoaiTho()` không rỗng; ẩn (`GONE`) với bản ghi cũ chưa lưu SĐT.
    - `btnRequestWarranty` (MaterialButton): khi phiếu còn hạn (`isValid == true`) hiển thị nhãn `"Yêu cầu bảo hành lại"` (nền teal `#00897B`); khi hết hạn hiển thị nhãn `"Đặt sửa lại"` (kiểu outlined trung tính) để khách vẫn tạo lại đơn nhanh được.
  - `WarrantyHistoryAdapter`:
    - Thêm interface `OnWarrantyActionListener { void onCallTechnician(BaoHanhDanhGia item); void onRequestWarrantyAgain(BaoHanhDanhGia item); }` (giữ thêm constructor không tham số để không gãy code/test cũ).
    - Thêm hàm tĩnh thuần `buildWarrantyReRequestDescription(BaoHanhDanhGia item, boolean isWarrantyValid)` tạo chuỗi mô tả gợi ý gọn gàng (VD: `[Yêu cầu bảo hành #BH-xxx - Thợ: Nguyễn Văn A] Sự cố tái diễn: ...` hoặc `[Đặt sửa lại từ #BH-xxx] ...`).
  - `WarrantyHistoryActivity`:
    - Implement `OnWarrantyActionListener`:
      - `onCallTechnician`: mở `Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone))`, có `try/catch (ActivityNotFoundException)` giống `RequestTrackingActivity`.
      - `onRequestWarrantyAgain`: mở `CreateRequestActivity` kèm `EXTRA_CATEGORY = item.getChuyenMon()` và `EXTRA_PREFILL_DESCRIPTION = WarrantyHistoryAdapter.buildWarrantyReRequestDescription(item, isValid)`.
  - `CreateRequestActivity`:
    - Thêm hằng `public static final String EXTRA_PREFILL_DESCRIPTION = "extra_prefill_description";`.
    - Trong `readIntentExtras()`: nếu `EXTRA_PREFILL_DESCRIPTION` không rỗng và `etDescription` đang trống (chỉ điền lần đầu, tránh ghi đè khi xoay màn hình), đặt `binding.etDescription.setText(prefill.trim())`.

---

## 6. Kiểm thử & Xác minh (Testing & Verification)

- **JVM Unit Tests (`app/src/test/`)**:
  - Mở rộng `LoginViewModelTest` (quên mật khẩu: email rỗng/sai định dạng, gửi thành công, gửi lỗi).
  - Thêm `ProfileViewModelTest` (tải hồ sơ, chặn xóa nhà trọ cuối của `CHU_TRO`, chặn lưu `THO` rỗng kỹ năng, validate tên/SĐT, upload avatar mock, lưu thành công).
  - Thêm `TechnicianHistoryViewModelTest` (tính tổng thu nhập, thu nhập tháng hiện tại, điểm sao trung bình, lọc `ALL` vs `THIS_MONTH`, danh sách rỗng, xử lý lỗi).
  - Mở rộng `AuthRepositoryTest` (helpers sửa/xóa nhà trọ, chuẩn hóa kỹ năng) & `ReviewWarrantyRepositoryTest` (`soDienThoaiTho` trong `buildBaoHanhEntity` + `buildWarrantyReRequestDescription`).
- **Espresso UI Tests (`app/src/androidTest/`)**:
  - Mở rộng `LoginActivityTest` (hiển thị & bấm `tvForgotPassword` mở dialog Quên mật khẩu).
  - Thêm `ProfileActivityTest` và `TechnicianHistoryActivityTest` (offline-safe, kiểm tra hiển thị toolbar, các thẻ và nút tương tác chính).
  - Giữ pass toàn bộ 5 bộ Espresso cũ (`LoginActivityTest`, `RegisterRoleActivityTest`, `CreateRequestActivityTest`, `JobDetailQuoteActivityTest`, `WarrantyHistoryActivityTest`).
- **Build & Test Gate**:
  - `./gradlew testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain` phải `BUILD SUCCESSFUL` với `0 failures`, `0 errors`.
  - Xác nhận R8 giữ nguyên `BaoHanhDanhGia.soDienThoaiTho` (đã có `@Keep` trên class) trong bản Release.

---

## 7. Phần để Builder chủ động quyết định

- Khoảng cách chi tiết (`dp`), kích thước chữ phụ, icon vector `ic_history` / `ic_edit` / `ic_delete` miễn đồng nhất với bộ 24dp Material vector hiện có trong `app/src/main/res/drawable/`.
- Tên string resource mới trong `strings.xml` (theo quy ước snake_case hiện hành).
- Cách sắp xếp thứ tự task khi lập kế hoạch triển khai và song song hóa nếu dùng swarm.
