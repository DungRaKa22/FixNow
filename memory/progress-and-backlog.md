# Tiến Độ Thực Hiện & Danh Mục Việc Còn Lại (Progress & Backlog)

**Cập nhật lần cuối**: `2026-11-21`  
**Trạng thái Build & Test hiện tại**:
* `./gradlew testDebugUnitTest --console=plain`: **PASS 100%** (`21 test suites`, `81 tests`, `0 failures`, `0 skipped`).
* `./gradlew assembleDebug --console=plain`: **BUILD SUCCESSFUL** (`app/build/outputs/apk/debug/app-debug.apk` — 19,074,999 bytes).
* `./gradlew assembleRelease --console=plain`: **BUILD SUCCESSFUL** qua R8 minify & shrinkResources (`app/build/outputs/apk/release/app-release-unsigned.apk` — 8,498,569 bytes).
* `./gradlew assembleDebugAndroidTest --console=plain`: **BUILD SUCCESSFUL** (`app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` — 629,767 bytes; chưa chạy trên thiết bị do chưa gắn emulator/máy thật).

---

## 1. Những Hạng Mục Đã Hoàn Thành

### Giai đoạn A — Nền tảng & Luồng Nghiệp Vụ Cốt Lõi (Tasks 1–10)
- [x] **Task 1**: Thiết lập Gradle Kotlin DSL, Java 17, ViewBinding, BuildConfig, `google-services.json` (`com.fixnow.app`) và quyền hệ thống trong `AndroidManifest.xml`.
- [x] **Task 2**: Xây dựng `Constants.java` và 6 POJO chuẩn schema Firestore Tiếng Việt (`NguoiDung`, `NhaTro`, `KetQuaChanDoanAi`, `YeuCauSuaChua`, `BaoGia`, `BaoHanhDanhGia`) kèm `ModelMappingTest`.
- [x] **Task 3**: Cài đặt Room Database (`FixNowDatabase`, `BaoHanhDao`, `Converters`), `FixNowApplication` (khởi tạo Firebase, osmdroid User-Agent, Cloudinary) và `FileProvider`.
- [x] **Task 4**: Xác thực Firebase Email/Password, đăng ký 3 vai trò (`KHACH_HANG`, `CHU_TRO`, `THO`) và kiểm tra điều kiện hồ sơ (`AuthRepositoryTest`).
- [x] **Task 5**: Nén ảnh JPEG/Base64 (`MediaCompressor` + `MediaCompressorTest`) và tải lên Cloudinary Unsigned (`CloudinaryUploader`).
- [x] **Task 6**: Động cơ Vision AI 3 tầng (`GeminiVisionClient` $\rightarrow$ `OpenAiVisionClient` $\rightarrow$ `AiResponseParser.createFallbackResult` + `AiResponseParserTest`).
- [x] **Task 7**: Tạo yêu cầu sửa chữa có gắn `geohash` và thẻ chẩn đoán AI (`RepairRepository` + `CreateRequestActivity`).
- [x] **Task 8**: Bản đồ OpenStreetMap (`OsmMapHelper`), định vị GPS (`LocationHelper`), quét đơn bán kính 5 km và gửi báo giá thợ (`GeoTechnicianRepository`, `TechnicianMainActivity`, `JobDetailQuoteActivity`).
- [x] **Task 9**: So sánh báo giá realtime, cảnh báo giá vượt $>1.3\times$ trần AI và chốt thợ (`BaoGiaAdapter`, `RequestTrackingActivity`, `CustomerMainActivity`).
- [x] **Task 10**: Dịch vụ theo dõi GPS ngầm (`TrackingForegroundService`), luồng tiến độ thợ (`ActiveJobProgressActivity`), Transaction nghiệm thu chấm sao & Sổ bảo hành điện tử offline (`ReviewWarrantyRepository`, `CompleteAndReviewDialog`, `WarrantyHistoryActivity`).

### Giai đoạn B — Nâng Cấp Toàn Diện UX/UI M3 Expressive & Linh Vật FixBot
- [x] **Stitch MCP Sync**: Cập nhật Design System `FixNow Vietnam` (`BE_VIETNAM_PRO`, `ROUND_TWELVE`, `EXPRESSIVE`) và nâng cấp cả 5 màn hình trên Stitch tích hợp linh vật **Thợ Nhí FixBot**, đồng bộ HTML + PNG về `docs/ui/stitch-screens/`.
- [x] **M3 Light Theme & Bộ 30+ Vector/Shape Drawables**: Khóa Light Mode trong `themes.xml` & `values-night/themes.xml`, tạo 5 biểu cảm `VectorDrawable` cho FixBot (`wave`, `scan`, `radar`, `alert`, `warranty`), 16 icon vector 24dp (loại bỏ hoàn toàn emoji thô) và 9 shape/gradient.
- [x] **Hoàn thiện luồng Chủ nhà trọ (`CHU_TRO`)**: Định tuyến `CHU_TRO` về `CustomerMainActivity`, bổ sung thẻ Quản lý khu trọ + dialog thêm cơ sở trọ mới lưu qua Firestore Transaction (`AuthRepository.addLandlordProperty`) và truyền địa chỉ/tọa độ sang màn tạo đơn.
- [x] **Hoàn thiện trải nghiệm thiết bị thật & điều hướng**:
  - Thêm `MaterialToolbar` có nút Back cho mọi màn con và `BottomNavigationView` 4 tab cho `CustomerMainActivity`.
  - Chụp ảnh thật bằng Camera (`TakePicture` + `FileProvider`), xin quyền Runtime (`CAMERA`, `ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`) và nạp tên/SĐT/GPS thật khi tạo đơn.
  - Bổ sung bản đồ `osmdroid` live-tracking thợ di chuyển + nút gọi điện `Intent.ACTION_DIAL` (có bắt `ActivityNotFoundException`) trên `RequestTrackingActivity` và `ActiveJobProgressActivity`.
  - Bổ sung cố vấn giá FixBot realtime (`FixBotFeedbackHelper` + `TextWatcher`) trên `JobDetailQuoteActivity`.
  - Chuyển `acceptQuotation` sang Firestore Transaction, chuyển `getNearbyRequests` sang `GeoQueryBounds` khử trùng lặp, quản lý `ListenerRegistration` trong `onStart()`/`onStop()`, và lưu state `Bundle` an toàn cho `CompleteAndReviewDialog` & Camera Uri.

### Giai đoạn C — Kiến Trúc MVVM, Dọn Dẹp, R8 Release & Espresso UI Tests (Nhóm 3)
- [x] **Tách 10 `ViewModel` chuẩn MVVM**: Đưa toàn bộ gọi Repository, `FirebaseFirestore` listener, `ExecutorService`, nén/upload ảnh & chẩn đoán AI vào 10 lớp trong `com.fixnow.app.ui.viewmodel.*` (`LoginViewModel`, `RegisterRoleViewModel`, `CustomerMainViewModel`, `CreateRequestViewModel`, `RequestTrackingViewModel`, `TechnicianMainViewModel`, `JobDetailQuoteViewModel`, `ActiveJobProgressViewModel`, `WarrantyHistoryViewModel`, `CompleteReviewViewModel`), kèm 10 bộ Unit Test (36 test mới) dùng `InstantTaskExecutorRule`.
- [x] **Dọn dẹp template thừa**: Đã xóa `MainActivity.java`, `activity_main.xml` và khai báo `.MainActivity` khỏi `AndroidManifest.xml`.
- [x] **ProGuard / R8 cho bản Release**: Đã gắn `@Keep` cho toàn bộ 6 POJO (`data/model/*`), tạo `app/proguard-rules.pro`, cập nhật `app/src/main/keepRules/rules.keep` và bật `isMinifyEnabled = true` + `isShrinkResources = true` trong `release` (kiểm chứng trực tiếp qua `./gradlew assembleRelease` và `mapping.txt`).
- [x] **Kiểm thử giao diện Espresso (`app/src/androidTest/`)**: Đã bổ sung 5 bộ Espresso Instrumentation Tests (`LoginActivityTest`, `RegisterRoleActivityTest`, `CreateRequestActivityTest`, `JobDetailQuoteActivityTest`, `WarrantyHistoryActivityTest`), biên dịch đóng gói thành công `./gradlew assembleDebugAndroidTest`.

---

## 2. Danh Sách Những Phần Chưa Làm Tới (Backlog)

### Ưu tiên 1 — Cấu hình Môi trường & Firebase Cloud (Bắt buộc khi chạy Live)
- [ ] **Điền API Keys vào `local.properties`**: Thêm `GEMINI_API_KEY`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_UPLOAD_PRESET` (và `OPENAI_API_KEY` nếu muốn bật tầng fallback thứ 2).
- [ ] **Cấu hình Firebase Console & File Rules/Indexes**:
  - Bật Sign-in provider **Email/Password** trên Firebase Authentication (`fixnow-f5dd2`).
  - Tạo 2 **Firestore Composite Indexes** (hoặc thêm file `firestore.indexes.json` để deploy qua Firebase CLI):
    1. Collection `yeu_cau_sua_chua`: `maKhachHang` (ASC) + `trangThai` (ASC) + `ngayTao` (DESC) — phục vụ banner đơn đang xử lý tại `CustomerMainActivity` / `RepairRepository.listenToCustomerActiveRequest`.
    2. Collection `bao_hanh_danh_gia`: `maKhachHang` (ASC) + `ngayHoanThanh` (DESC) — phục vụ đồng bộ bảo hành tại `ReviewWarrantyRepository.syncWarrantyRecords`.
  - Viết và deploy **`firestore.rules`** phân quyền chặt theo `request.auth.uid` (chỉ chủ đơn được chốt/nghiệm thu đơn của mình, thợ chỉ gửi báo giá & cập nhật tọa độ trên đơn được giao).
- [ ] **Chạy thực thi `connectedDebugAndroidTest` trên thiết bị/Emulator**: Hiện `adb devices` chưa gắn máy thật/AVD; cần chạy kiểm thử Espresso thực tế trên máy Android trước khi phát hành.

### Ưu tiên 2 — Tính năng phụ & Trải nghiệm mở rộng (Phase 2 / Nice-to-have)
- [ ] **Quay, tải lên & phát Video sự cố (`videoUrl` + `ExoPlayer`)**: Thư viện `media3-exoplayer` và trường `videoUrl` trong `YeuCauSuaChua` đã khai báo sẵn, nhưng UI tạo đơn và xem chi tiết đơn của thợ hiện mới nối luồng ảnh tĩnh (`JPEG`), chưa gắn nút quay/chọn video ngắn và khung phát `PlayerView`.
- [ ] **Hiển thị Marker các Thợ đang trực tuyến trên bản đồ Trang chủ Khách**: `CustomerMainActivity` hiện vẽ vị trí khách/khu trọ và vòng bán kính 5 km, chưa truy vấn `nguoi_dung` (`vaiTro == "THO"` & `trangThaiTrucTuyen == true`) để hiển thị mật độ thợ thực tế trên bản đồ.
- [ ] **Âm báo / Rung nhẹ (Sound & Haptic) trong phiên trực tuyến**: Bổ sung rung nhẹ hoặc chuông thông báo ngắn khi có báo giá mới đổ về `RequestTrackingActivity` hoặc khi đơn chuyển sang `CHO_NGHIEM_THU`.
- [ ] **Quản lý Hồ sơ cá nhân, Lịch sử đơn của Thợ & Nút "Yêu cầu bảo hành lại"**:
  - Màn hình chỉnh sửa thông tin cá nhân (đổi SĐT, cập nhật ảnh đại diện `anhDaiDien`, sửa/xóa khu trọ của `CHU_TRO`, cập nhật chuyên môn `kyNang` của `THO`).
  - Màn hình lịch sử các đơn đã hoàn thành & thống kê thu nhập dành riêng cho vai trò `THO`.
  - Luồng bấm *"Yêu cầu bảo hành lại"* trực tiếp từ thẻ bảo hành trong `WarrantyHistoryActivity` để tạo nhanh yêu cầu bảo hành gửi tới thợ cũ, và lưu `soDienThoaiTho` vào `BaoHanhDanhGia` để gọi trực tiếp từ sổ bảo hành.
  - Tính năng *Quên mật khẩu* (`FirebaseAuth.sendPasswordResetEmail`) và đăng nhập MXH (Google/Zalo) nếu mở rộng ngoài Email/Password.

### Ưu tiên 3 — Phát Hành APK Release Chính Thức (Signing)
- [ ] **Cấu hình `signingConfigs` cho bản Release**: Hiện `./gradlew assembleRelease` đóng gói R8 thành công ra `app-release-unsigned.apk`; khi xuất bản Play Store hoặc cài bản Release chính thức cần thêm keystore ký APK.
