# FixNow — Google Sign-In & Role Onboarding Design

**Date:** `2026-12-04`  
**Status:** Approved (Option 1 — Role Onboarding Completion Flow)

## 1. Intent & Why
Cho phép người dùng đăng nhập và đăng ký tài khoản FixNow chỉ bằng 1 chạm qua tài khoản Google (`Google Sign-In`), đồng thời bảo toàn nguyên vẹn mô hình 3 vai trò (`KHACH_HANG`, `CHU_TRO`, `THO`) và Số điện thoại bắt buộc để liên lạc & tuân thủ `firestore.rules` hiện hữu.

## 2. Goals, Non-Goals & Anti-Goals
- **Goals:**
  - Nút **"Tiếp tục với Google"** (kèm dải phân cách *"Hoặc"* và biểu tượng chuẩn Google `G`) trên `LoginActivity`.
  - Người dùng cũ (đã có `nguoi_dung/{uid}` hợp lệ trên Firestore) vào thẳng màn hình chính (`CustomerMainActivity` / `TechnicianMainActivity`).
  - Người dùng mới lần đầu (hoặc phiên Google dở dang chưa có `nguoi_dung/{uid}`) chuyển sang `RegisterRoleActivity` ở chế độ **"Hoàn tất hồ sơ Google"**: tự điền Họ tên + giữ ảnh đại diện Google, ẩn ô Email & Mật khẩu, cho phép chọn vai trò (`Khách` / `Chủ trọ` / `Thợ`) + nhập SĐT (+ kỹ năng/nhà trọ) rồi ghi thẳng `nguoi_dung/{uid}`.
- **Non-Goals:**
  - Không thay đổi `firestore.rules` hay thêm Composite Index mới.
  - Không thêm đăng nhập mạng xã hội khác (Facebook/Zalo/Apple) trong phạm vi này.
- **Anti-Goals:**
  - Không kẹt phiên đăng nhập dở dang (nếu user hủy/bấm Back ở màn Hoàn tất hồ sơ Google thì gọi `signOut()` sạch sẽ; nếu tắt app mở lại thì `checkExistingSession()` tự điều hướng về lại màn Hoàn tất hồ sơ Google).
  - Không báo lỗi cứng trên máy ảo sạch chưa đăng nhập Gmail hệ thống hoặc khi `google-services.json` chưa kịp chứa `default_web_client_id`.

## 3. Constraints
- Android `minSdk = 24`, `compileSdk = 34`, `targetSdk = 34`, Java 17, MVVM (`ViewModel` + `LiveData`), ViewBinding, R8 `isMinifyEnabled = true`.
- `nguoi_dung/{uid}` bắt buộc thỏa `firestore.rules`: `uid == request.auth.uid`, `hoTen` `1..100` ký tự, `email` hợp lệ `5..254` ký tự, `soDienThoai` `1..20` ký tự, `anhDaiDien` rỗng hoặc URL `http(s)` `<= 1000` ký tự, `vaiTro` thuộc `['KHACH_HANG', 'CHU_TRO', 'THO']`, `trangThaiTrucTuyen == false` khi không phải `THO`, `kyNang` `>= 1` nếu `THO`, `danhSachNhaTro` `>= 1` nếu `CHU_TRO`, `diemDanhGia == 0`, `soDonHoanThanh == 0`, `ngayTao >= 0`.

## 4. Approaches Considered
1. **Chosen — Android `CredentialManager` (`androidx.credentials:1.3.0` + `googleid:1.1.1`) + Tự động dự phòng `FirebaseAuth.startActivityForSignInWithProvider(OAuthProvider("google.com"))`:**
   - Khi có `default_web_client_id` (từ `google-services.json` hoặc `GOOGLE_WEB_CLIENT_ID` trong `local.properties`) và thiết bị có tài khoản Google, bật BottomSheet 1 chạm gốc của Android.
   - Nếu `default_web_client_id` trống hoặc `CredentialManager` trả về `NoCredentialException` (điển hình trên máy ảo sạch chưa gắn tài khoản Google hệ thống), tự động chuyển mượt sang luồng trình duyệt OAuth của Firebase (`OAuthProvider.newBuilder("google.com")`). Nếu người dùng chủ động đóng/hủy hộp thoại (`GetCredentialCancellationException`), dừng êm không bật trình duyệt và không báo lỗi đỏ.
2. **Rejected — `play-services-auth` (`GoogleSignInClient`):** Đã bị Google đánh dấu `Deprecated`.
3. **Rejected — `CredentialManager` đơn lẻ không có dự phòng OAuth:** Sẽ văng lỗi `NoCredentialException` trên máy ảo test chưa đăng nhập Gmail trong Cài đặt hệ thống.

## 5. User-Approved Decisions & Builder Calls
- **User-approved:** Phương án 1 — tái sử dụng `RegisterRoleActivity` ở chế độ hoàn tất hồ sơ cho người dùng Google mới để hỗ trợ đủ cả 3 vai trò (`KHACH_HANG`, `CHU_TRO`, `THO`).
- **Builder calls:**
  - Tách lớp điều phối Android UI SDK sang `com.fixnow.app.utils.GoogleSignInHelper` để `LoginViewModel` và `AuthRepository` giữ nguyên tính thuần JUnit testable.
  - Chuẩn hóa độ dài trường từ Google (`hoTen <= 100`, `soDienThoai <= 20`, `anhDaiDien <= 1000` chỉ nhận `http://` hoặc `https://`) trước khi ghi Firestore để không bao giờ vi phạm `firestore.rules`.
  - Khi đăng xuất ở `ProfileActivity` hoặc bấm Back ở chế độ hoàn tất hồ sơ Google, xóa cả trạng thái phiên Credential Manager (`clearCredentialStateAsync`) lẫn `FirebaseAuth.signOut()`.
