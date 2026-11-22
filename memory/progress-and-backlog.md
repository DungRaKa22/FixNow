# Tiến Độ Thực Hiện & Danh Mục Việc Còn Lại (Progress & Backlog)

**Cập nhật lần cuối**: `2026-11-22`  
**Trạng thái Build & Test hiện tại**:
* `./gradlew testDebugUnitTest --console=plain`: **PASS 100%** (`24 test suites`, `121 tests`, `0 failures`, `0 skipped`).
* `./gradlew assembleDebug --console=plain`: **BUILD SUCCESSFUL** (`app/build/outputs/apk/debug/app-debug.apk` — 19,095,536 bytes).
* `./gradlew assembleRelease --console=plain`: **BUILD SUCCESSFUL** qua R8 minify & shrinkResources (`app/build/outputs/apk/release/app-release-unsigned.apk` — 8,635,485 bytes; toàn bộ 7 `@Keep` POJOs giữ nguyên không bị obfuscate).
* `./gradlew assembleDebugAndroidTest --console=plain`: **BUILD SUCCESSFUL** (`app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` — 638,769 bytes; 7 bộ Espresso UI Tests, chưa chạy trên thiết bị do chưa gắn emulator/máy thật).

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
- [x] **Kiểm thử giao diện Espresso (`app/src/androidTest/`)**: Đã bổ sung 7 bộ Espresso Instrumentation Tests (`LoginActivityTest`, `RegisterRoleActivityTest`, `CreateRequestActivityTest`, `JobDetailQuoteActivityTest`, `WarrantyHistoryActivityTest`, `ProfileActivityTest`, `TechnicianHistoryActivityTest`), biên dịch đóng gói thành công `./gradlew assembleDebugAndroidTest`.

### Giai đoạn D — Cấu hình Local Nhóm 1 & Nhóm 2 Phần 3 (Tài khoản, Lịch sử Thợ & Bảo hành mở rộng)
- [x] **Nhóm 1 (Local Config & Rules/Indexes)**: Đã nạp `GEMINI_API_KEY`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_UPLOAD_PRESET` vào `local.properties` và tạo sẵn `firebase.json`, `firestore.indexes.json`, `firestore.rules` (do `firestore-rules-author` soạn & cập nhật).
- [x] **Quên mật khẩu (`LoginActivity` + `LoginViewModel` + `AuthRepository`)**: Thêm nút *"Quên mật khẩu?"*, hộp thoại nhập email điền sẵn và gọi `FirebaseAuth.sendPasswordResetEmail`.
- [x] **Quản lý Hồ sơ cá nhân & Ảnh đại diện (`ProfileActivity` + `ProfileViewModel`)**: Cho phép cả 3 vai trò sửa tên, SĐT, giới thiệu, đổi ảnh đại diện Cloudinary (hiển thị thật bằng `Glide` trên Avatar của `CustomerMainActivity` & `TechnicianMainActivity`), `CHU_TRO` thêm/sửa/xóa cơ sở nhà trọ (giữ tối thiểu 1 cơ sở), `THO` cập nhật chuyên môn `kyNang` (giữ tối thiểu 1 kỹ năng).
- [x] **Lịch sử đơn & Thống kê thu nhập Thợ (`TechnicianHistoryActivity` + `TechnicianHistoryViewModel`)**: Truy vấn `bao_hanh_danh_gia` theo `maTho` và sắp xếp trên client (không phát sinh Composite Index mới), hiển thị tổng thu nhập, thu nhập tháng hiện tại, số đơn hoàn thành, điểm sao trung bình và bộ lọc *Tất cả / Tháng này*.
- [x] **Sổ bảo hành mở rộng (`BaoHanhDanhGia.soDienThoaiTho`, Room `MIGRATION_1_2`)**: Lưu SĐT thợ vào phiếu bảo hành (kèm cập nhật 1 trường nullable trong `firestore.rules`), nâng `FixNowDatabase` v1 → v2 giữ nguyên cache offline, bổ sung nút **Gọi thợ** (`ACTION_DIAL`) và **Yêu cầu bảo hành lại / Đặt sửa lại** mở `CreateRequestActivity` điền sẵn chuyên môn & mô tả tham chiếu.

### Giai đoạn E — Hoàn Tất Toàn Bộ Nhóm 2 (Phần 1, 2 & 4 qua Swarm)
- [x] **Phần 1 — Âm báo & Rung nhẹ tùy chỉnh (`Sound & Haptic`)**: Tự tổng hợp 2 file `.wav` PCM 16-bit 44.1kHz (`res/raw/sfx_fixnow_quote.wav` & `sfx_fixnow_success.wav`), tạo `AlertTransitionDetector` (12 unit tests) + `AlertFeedbackHelper` (`SoundPool` + `Vibrator`/`VibratorManager` API 24–34 tôn trọng chế độ chuông/rung/im lặng) gắn vào `RequestTrackingActivity` & `TechnicianMainActivity`.
- [x] **Phần 2 — Quay, tải lên & phát Video sự cố (`videoUrl` + `ExoPlayer`)**: Thêm `CloudinaryUploader.uploadVideo` (`resource_type=video`, kiểm tra `<= 25MB`), dải đính kèm quay (tối đa 15s) / chọn video trên `CreateRequestActivity` + `CreateRequestViewModel`, và khung phát `PlayerView` (`ExoPlayer`, lifecycle `onStart`/`onStop`) trên `JobDetailQuoteActivity`.
- [x] **Phần 4 — Marker Thợ trực tuyến trên bản đồ Khách (`tho_truc_tuyen`)**: Thêm `@Keep OnlineTechnician` (9 trường công khai phi-PII, không email/SĐT), đồng bộ nguyên tử qua `WriteBatch` trong `GeoTechnicianRepository`, quét bán kính 5 km theo `geohash` *(0 Composite Index mới)* + lọc freshness 24h, vẽ marker `ic_marker_tech` + badge đếm số thợ trên `CustomerMainActivity`, và bổ sung `match /tho_truc_tuyen/{techId}` vào `firestore.rules` qua `firestore-rules-author`.

---

## 2. Danh Sách Những Phần Chưa Làm Tới (Backlog)

### Ưu tiên 1 — Hoàn tất xuất bản Firebase Console & Chạy Live trên thiết bị
- [ ] **Publish `firestore.rules` mới nhất lên Firebase Console (`fixnow-f5dd2`)**: Copy file `firestore.rules` (đã cập nhật cả `soDienThoaiTho` cho `bao_hanh_danh_gia` và collection phi-PII `tho_truc_tuyen`) dán vào `Firestore → Rules → Publish` trước khi test live trên máy thật.
- [ ] **Chạy thực thi `connectedDebugAndroidTest` trên thiết bị/Emulator**: Hiện `adb devices` chưa gắn máy thật/AVD; cần chạy kiểm thử Espresso & test end-to-end thực tế trên máy Android trước khi phát hành.

### Ưu tiên 2 — Mở Rộng Tùy Chọn (Ngoài MVP/Phase 2)
- [ ] **Mở rộng đăng nhập MXH (Google/Zalo)** *(tùy chọn sau khi cần vượt ngoài Email/Password)*.

### Ưu tiên 3 — Phát Hành APK Release Chính Thức (Signing)
- [ ] **Cấu hình `signingConfigs` cho bản Release**: Hiện `./gradlew assembleRelease` đóng gói R8 thành công ra `app-release-unsigned.apk`; khi xuất bản Play Store hoặc cài bản Release chính thức cần thêm keystore ký APK.
