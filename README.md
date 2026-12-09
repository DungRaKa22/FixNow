# FixNow — Ứng Dụng Android Kết Nối Dịch Vụ Sửa Chữa Tại Chỗ Tích Hợp AI Chẩn Đoán Sự Cố

> **Gói bàn giao mã nguồn & bản cài đặt APK (Bài tập lớn — Ngành Công nghệ thông tin)**

| Thông tin | Chi tiết |
| :--- | :--- |
| **Đơn vị** | Khoa Công nghệ thông tin — Trường Đại học Sao Đỏ |
| **Đề tài** | Nghiên cứu, xây dựng ứng dụng di động Android kết nối dịch vụ sửa chữa tại chỗ tích hợp AI chẩn đoán sự cố (**FixNow**) |
| **Giảng viên hướng dẫn** | ThS. Phạm Thị Hường |
| **Sinh viên thực hiện** | Hà Tiến Dũng |
| **Mã sinh viên / Lớp** | `2300128` — `DK14-CNTT1` |
| **Mã gói ứng dụng (Package ID)** | `com.fixnow.app` |
| **Phiên bản đóng gói** | `v1.0` (`versionCode = 1`) — Năm 2026 |

---

## 1. Giới thiệu tổng quan

**FixNow** là ứng dụng di động Android native (Java 17) kết nối trực tiếp hộ gia đình, sinh viên thuê trọ và chủ nhà trọ với đội ngũ thợ sửa chữa dân dụng tại địa phương trên 5 chuyên môn: **Điện (`DIEN`)**, **Nước (`NUOC`)**, **Điều hòa (`DIEU_HOA`)**, **Máy tính (`MAY_TINH`)** và **Gia dụng (`GIA_DUNG`)**.

Ba giá trị cốt lõi của hệ thống:
1. **Minh bạch chi phí bằng Vision AI trước khi gọi thợ**: Người dùng chụp ảnh sự cố để AI chẩn đoán nguyên nhân, đánh giá mức độ nghiêm trọng, đưa ra lời khuyên an toàn khẩn cấp và **neo khung giá tham chiếu VNĐ** theo mặt bằng đô thị Việt Nam.
2. **Đấu thầu ngược bán kính 5 km (Broadcast Reverse-Auction)**: Yêu cầu được gắn mã `geohash` và phát sóng tới các thợ có chuyên môn phù hợp trong bán kính 5 km; khách hàng so sánh trực tiếp các báo giá thời gian thực (tự động gắn cảnh báo đỏ nếu giá thợ vượt `> 1.3x` trần AI) và chủ động chốt thợ bằng **Firestore Transaction** nguyên tử.
3. **Theo dõi vị trí trực tiếp & Sổ bảo hành điện tử Offline**: Định vị GPS thợ đang di chuyển trên bản đồ **OpenStreetMap (`osmdroid`)** thông qua `TrackingForegroundService`, nghiệm thu chấm sao bằng Transaction và đồng bộ chứng nhận bảo hành điện tử xuống **Room SQLite v2** để tra cứu ngay cả khi mất mạng.

---

## 2. Thành phần trong gói bàn giao

```text
FixNow_2300128_HaTienDung/
├── README.md                           # Tài liệu hướng dẫn này
├── apk/
│   └── FixNow-v1.0-release.apk         # Bản cài đặt Android Release đã ký số (~8.9 MB)
└── source/                             # Mã nguồn dự án Android Studio hoàn chỉnh (đã dọn sạch tệp tạm)
    ├── app/
    │   ├── build.gradle.kts            # Cấu hình module Android, dependencies, R8/ProGuard
    │   ├── google-services.json        # Cấu hình Firebase client (com.fixnow.app)
    │   ├── proguard-rules.pro          # Quy tắc tối ưu & bảo toàn model cho R8
    │   └── src/
    │       ├── main/                   # 70 tệp Java chính, 26 layout XML, 89 drawable, manifest
    │       ├── test/                   # 29 bộ kiểm thử đơn vị JUnit 4 (156 test cases)
    │       └── androidTest/            # 8 tệp kiểm thử giao diện Espresso (17 test cases)
    ├── gradle/                         # Version Catalog (libs.versions.toml) & Gradle Wrapper 9.5.0
    ├── build.gradle.kts                # Cấu hình Gradle gốc
    ├── settings.gradle.kts             # Khai báo repository & module :app
    ├── gradle.properties               # Cấu hình JVM & Configuration Cache
    ├── gradlew / gradlew.bat           # Gradle Wrapper (Linux/macOS & Windows)
    ├── firebase.json                   # Cấu hình triển khai Firestore
    ├── firestore.rules                 # Tập luật bảo mật Cloud Firestore
    ├── firestore.indexes.json          # Khai báo chỉ mục tổng hợp Firestore
    ├── local.properties.example        # Tệp mẫu biến môi trường cục bộ
    └── README.md                       # Bản sao tài liệu hướng dẫn trong thư mục mã nguồn
```

---

## 3. Hướng dẫn cài đặt và chạy nhanh bản APK

> **Khuyến nghị cho giảng viên kiểm thử nhanh:** Tệp `apk/FixNow-v1.0-release.apk` đã được biên dịch tối ưu bằng R8, ký số Release (APK Signature Scheme v2, đã đăng ký chứng chỉ SHA-1 trên Firebase) và tích hợp sẵn đầy đủ cấu hình dịch vụ nên có thể cài và trải nghiệm ngay **không cần build lại**.

### Yêu cầu thiết bị
* Thiết bị Android thật hoặc máy ảo (Android Emulator) chạy **Android 7.0 (API 24) trở lên** (tối ưu cho Android 10–14).
* Có kết nối Internet (Wi-Fi/4G) để xác thực Firebase, đồng bộ Cloud Firestore, tải bản đồ OpenStreetMap và gọi AI.

### Cách 1: Cài trực tiếp trên điện thoại Android
1. Sao chép tệp `apk/FixNow-v1.0-release.apk` vào bộ nhớ điện thoại.
2. Mở tệp bằng trình quản lý tệp trên máy.
3. Nếu hệ thống hỏi quyền, bật **"Cho phép cài đặt ứng dụng từ nguồn này" (Install unknown apps)** rồi nhấn **Cài đặt (Install)**.
4. Mở ứng dụng **FixNow** và cấp quyền vị trí/camera/thông báo khi được yêu cầu.

### Cách 2: Cài qua ADB / Android Emulator
```bash
adb install -r apk/FixNow-v1.0-release.apk
```
*(Hoặc kéo thả trực tiếp tệp `FixNow-v1.0-release.apk` vào cửa sổ Android Emulator).*

### Gợi ý kịch bản trải nghiệm nhanh
1. **Tạo tài khoản hoặc Đăng nhập Google**: Chọn 1 trong 3 vai trò (**Khách hàng**, **Chủ trọ**, hoặc **Thợ sửa chữa**), thiết lập địa chỉ gốc bằng GPS hoặc chọn trực tiếp trên bản đồ (`MapPickerActivity`).
2. **Luồng Khách hàng / Chủ trọ**:
   * Tại màn chính, bấm tạo yêu cầu sửa chữa, chụp/chọn ảnh sự cố (có thể kèm video ≤ 25 MB) và bấm **Chẩn đoán AI** để nhận phân loại sự cố + khung giá tham chiếu VNĐ.
   * Gửi yêu cầu để phát sóng bán kính 5 km, theo dõi báo giá theo thời gian thực, chốt thợ, xem thợ di chuyển trên bản đồ OSM, nghiệm thu chấm sao và kiểm tra **Sổ bảo hành điện tử** (hoạt động cả khi tắt mạng).
   * Với vai trò **Chủ trọ**, có thêm thẻ quản lý nhiều cơ sở nhà trọ ngay trên màn chính để chọn nhanh địa chỉ/tọa độ khi tạo đơn.
3. **Luồng Thợ sửa chữa**:
   * Bật trạng thái **Trực tuyến**, quét các đơn `CHO_BAO_GIA` trong bán kính 5 km khớp chuyên môn đăng ký.
   * Xem chi tiết sự cố (ảnh, video, địa chỉ, khung giá AI), nhập báo giá (có trợ lý FixBot cảnh báo nếu giá vượt ngưỡng), nhận đơn, cập nhật trạng thái thi công, tải ảnh sau sửa và phát hành bảo hành điện tử; theo dõi doanh thu trong **Lịch sử & Thu nhập**.

---

## 4. Hướng dẫn mở và biên dịch mã nguồn

### Yêu cầu môi trường phát triển
* **Android Studio**: phiên bản mới hỗ trợ AGP `9.3.3` & Gradle `9.5.0` (ví dụ Android Studio Otter / Panda trở lên).
* **JDK**: Java **17** (`sourceCompatibility = VERSION_17`, `targetCompatibility = VERSION_17`).
* **Android SDK**: SDK Platform API **34** (`compileSdk = 34`, `minSdk = 24`, `targetSdk = 34`).

### Các bước chạy từ mã nguồn
1. Giải nén gói nộp và mở **Android Studio** → chọn **File → Open** → trỏ tới thư mục **`source/`**.
2. Đợi Android Studio thực hiện **Gradle Sync** (IDE sẽ tự tạo tệp `local.properties` chứa `sdk.dir` trên máy bạn).
3. *(Tùy chọn)* Nếu muốn tự build lại kèm khóa API Gemini thực tế hoặc cấu hình Cloudinary riêng, mở tệp `local.properties` mới được tạo và bổ sung các khóa theo mẫu tại `source/local.properties.example`:
   ```properties
   GEMINI_API_KEY=your_google_ai_studio_key
   OPENAI_API_KEY=your_optional_openai_key
   CLOUDINARY_CLOUD_NAME=fixnow
   CLOUDINARY_UPLOAD_PRESET=fixnow_unsigned
   ```
   > **Lưu ý:** Kể cả khi **không điền** `GEMINI_API_KEY`/`OPENAI_API_KEY`, mã nguồn vẫn biên dịch và chạy hoàn chỉnh nhờ cơ chế **Vision AI 3 tầng chịu lỗi** (tự động chuyển sang bộ quy tắc chẩn đoán & neo giá nội bộ khi thiếu API key).
4. Chọn máy ảo hoặc điện thoại đã bật USB Debugging và nhấn **Run (`Shift + F10`)**.

### Các lệnh Gradle hữu ích (chạy trong thư mục `source/`)
```bash
# Biên dịch bản Debug APK
./gradlew assembleDebug

# Chạy toàn bộ 29 bộ kiểm thử đơn vị (156 Unit Tests)
./gradlew testDebugUnitTest

# Chạy bộ kiểm thử giao diện Espresso (cần kết nối máy ảo/thiết bị Android)
./gradlew connectedDebugAndroidTest
```
*(Trên Windows PowerShell/CMD, thay `./gradlew` bằng `.\gradlew.bat`).*

---

## 5. Kiến trúc hệ thống & Công nghệ sử dụng

### Kiến trúc phần mềm
* **Mô hình MVVM + Repository Pattern + Hybrid Cloud/Offline**:
  * **UI Layer (12 Activities + BottomSheets/Dialogs)**: Sử dụng `ViewBinding`, Material Design 3 Expressive, hỗ trợ **Sáng / Tối / Theo hệ thống** (`ThemePreferenceHelper`), linh vật FixBot (`VectorDrawable`), âm thanh & rung phản hồi (`AlertFeedbackHelper`) và Trung tâm thông báo nội bộ (`NotificationInboxStore`).
  * **ViewModel Layer (12 ViewModels)**: Quản lý trạng thái qua `LiveData`, tách biệt hoàn toàn logic khỏi Activity và tự động giải phóng Firestore listeners/executors trong `onCleared()`.
  * **Repository Layer (4 Repositories)**: `AuthRepository`, `RepairRepository`, `GeoTechnicianRepository`, `ReviewWarrantyRepository`.
  * **Data Layer**: Cloud Firestore thời gian thực + Room SQLite v2 (`FixNowDatabase`, `MIGRATION_1_2`) + REST API Vision AI (`AiProviderManager`) + Cloudinary OkHttp Multipart (`CloudinaryUploader`).

### Bảng công nghệ chính

| Thành phần | Công nghệ / Thư viện | Phiên bản / Ghi chú |
| :--- | :--- | :--- |
| **Ngôn ngữ & Nền tảng** | Java 17, Android SDK | `minSdk = 24`, `compileSdk = 34`, `targetSdk = 34` |
| **Build System** | Gradle Kotlin DSL + Version Catalog | Gradle `9.5.0`, AGP `9.3.3` |
| **Giao diện (UI/UX)** | Material Components 3, ConstraintLayout, SplashScreen | `material:1.12.0`, `core-splashscreen:1.0.1` |
| **Kiến trúc MVVM** | AndroidX Lifecycle (`ViewModel`, `LiveData`) | `2.8.7` |
| **Xác thực & CSDL Cloud** | Firebase Auth (Email + Google Sign-In) & Cloud Firestore | Firebase BOM `33.5.1`, Credential Manager `1.3.0` |
| **Định vị & Bản đồ** | OpenStreetMap (`osmdroid`), GeoFire, Play Services Location | `osmdroid:6.1.18`, `geofire:3.2.0`, `location:21.3.0` |
| **Vision AI 3 tầng** | Google Gemini (`gemini-3.5-flash-lite`) → OpenAI (`gpt-4o-mini`) → Fallback nội bộ | OkHttp `4.12.0`, Gson `2.11.0` |
| **Đa phương tiện** | Cloudinary Upload (OkHttp Multipart), Glide, Media3 ExoPlayer | `glide:4.16.0`, `media3-exoplayer:1.4.1` |
| **Lưu trữ Offline** | AndroidX Room SQLite (`version = 2`) | `room-runtime:2.6.1` |
| **Tối ưu & Đóng gói** | R8 Minify + Shrink Resources + ProGuard Rules | APK ký số Scheme v2 (~8.9 MB) |

### Cấu trúc dữ liệu Cloud Firestore
* `nguoi_dung/{uid}` — Hồ sơ người dùng 3 vai trò (`KHACH_HANG`, `CHU_TRO`, `THO`), danh sách `danhSachNhaTro`, `kyNang`, tọa độ gốc & thống kê uy tín.
* `tho_truc_tuyen/{uid}` — Bản ghi công khai phi-PII (không chứa email/SĐT) phục vụ hiển thị marker thợ đang trực tuyến quanh khách hàng bán kính 5 km.
* `yeu_cau_sua_chua/{maYeuCau}` — Đơn sửa chữa kèm kết quả `chanDoanAi`, `geohash`, vòng đời 6 trạng thái (`CHO_BAO_GIA` → `DA_CHOT` → `DANG_SUA` → `CHO_NGHIEM_THU` → `HOAN_THANH` / `DA_HUY`) và subcollection `bao_gia/{maBaoGia}`.
* `bao_hanh_danh_gia/{maHoSo}` — Phiếu bảo hành điện tử & đánh giá sao (đồng bộ trực tiếp xuống bảng Room SQLite cục bộ).

---

## 6. Kết quả kiểm thử tự động

| Hạng mục kiểm thử | Lệnh thực thi | Kết quả xác minh |
| :--- | :--- | :--- |
| **Unit Tests (JUnit 4 + Arch Core Testing)** | `.\gradlew.bat testDebugUnitTest` | **PASS 100%** — 29 bộ kiểm thử, **156/156** test cases đạt (0 lỗi, 0 bỏ qua) |
| **UI Instrumentation Tests (Espresso 3.7.0)** | `.\gradlew.bat connectedDebugAndroidTest` | **PASS 100%** — 8 tệp kiểm thử giao diện, **17/17** test cases đạt trên máy ảo `Pixel_4a(AVD)` |
| **Release Build & Signature Verification** | `.\gradlew.bat assembleRelease` + `apksigner verify` | **BUILD SUCCESSFUL** — R8 minify/shrink, chữ ký APK Scheme v2 hợp lệ |

---

## 7. Lưu ý bảo mật trong gói mã nguồn

Vì lý do bảo mật thông tin cá nhân và khóa dịch vụ, các tệp sau **đã được chủ động loại trừ** khỏi thư mục `source/`:
* `local.properties` (chứa đường dẫn máy cục bộ, khóa API Gemini/Cloudinary và mật khẩu keystore).
* `keystore/fixnow-release.jks` (chứng chỉ ký số phát hành riêng tư).
* Các thư mục tạm sinh ra trong quá trình phát triển (`.git/`, `.gradle/`, `.idea/`, `build/`, `app/build/`).

Giảng viên vẫn có thể:
* **Cài trực tiếp** `apk/FixNow-v1.0-release.apk` để trải nghiệm đầy đủ mọi tính năng thực tế ngay lập tức.
* **Mở và biên dịch** thư mục `source/` trực tiếp bằng Android Studio (tham khảo `local.properties.example` nếu muốn cấu hình thêm API key riêng).
