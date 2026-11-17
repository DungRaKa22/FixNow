# FixNow Android App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Xây dựng ứng dụng Android native (Java, MVVM, Zero-Cost Serverless) kết nối người dân với đội ngũ thợ sửa chữa địa phương, tích hợp AI chẩn đoán & neo giá tham chiếu, định vị GeoFire và quản lý bảo hành điện tử.

**Architecture:** Kiến trúc MVVM (Model - View - ViewModel) kết hợp Repository Pattern trên Android SDK (Java 17). Toàn bộ hệ thống vận hành hoàn toàn không máy chủ (Serverless) trên gói Firebase Spark miễn phí, lưu trữ đa phương tiện Cloudinary Unsigned, bản đồ mã nguồn mở OpenStreetMap (osmdroid) và động cơ AI đa phương thức Dual-Provider (Google Gemini API làm chính, OpenAI làm dự phòng).

**Tech Stack:** Java 17, Android SDK 34, Gradle Kotlin DSL, Firebase Authentication & Cloud Firestore (Spark Free Tier), geofire-android-common, osmdroid 6.1.18, Cloudinary Android SDK 2.8.0, OkHttp3 4.12.0 + Gson 2.11.0, Room Database 2.6.1, Material Design 3.

**Spec:** [docs/superpowers/specs/2026-11-17-fixnow-design.md](file:///c:/Documents/adr/Fixnow/docs/superpowers/specs/2026-11-17-fixnow-design.md)

---

## Global Constraints

- Package Name: `com.fixnow.app` (phải khớp 100% với file `google-services.json`).
- Ngôn ngữ & Compiler: Java 17, `sourceCompatibility = JavaVersion.VERSION_17`, `targetCompatibility = JavaVersion.VERSION_17`.
- Build Script: Giữ nguyên Gradle Kotlin DSL (`build.gradle.kts`, `settings.gradle.kts`).
- Cơ sở dữ liệu: Cloud Firestore với tên collection tiếng Việt không dấu (`nguoi_dung`, `yeu_cau_sua_chua`, subcollection `bao_gia`, `bao_hanh_danh_gia`) và các trường dữ liệu `camelCase`.
- Giới hạn hạ tầng: 100% Free Tier (Firebase Spark, Cloudinary Unsigned, Google AI Studio Free, OpenStreetMap); tuyệt đối không dùng dịch vụ trả phí.
- Quản lý vòng đời Listener: Mọi `ListenerRegistration` của Firestore phải đăng ký trong `onStart()` và hủy (`remove()`) trong `onStop()`.

---

## Review Focus

1. **Không có ảnh hoặc ảnh mờ/lỗi mạng khi gọi AI chẩn đoán**: Nếu người dùng chụp ảnh bị lỗi hoặc kết nối mạng gián đoạn, `AiProviderManager` phải bắt lỗi, thử Fallback sang OpenAI hoặc hiển thị thông báo thân thiện mà không làm sập ứng dụng.
   * *Test tương ứng*: `AiDiagnosticServiceTest.testFallbackWhenGeminiFails()` tại Task 6.
2. **Quyền truy cập vị trí GPS bị từ chối**: Người dùng từ chối quyền `ACCESS_FINE_LOCATION`; ứng dụng phải hiển thị dialog giải thích và cho phép nhập địa chỉ thủ công thay vì crash.
   * *Test tương ứng*: `LocationHelperTest.testLocationPermissionHandling()` tại Task 8.
3. **Quản lý giới hạn đọc Firestore (50.000 quota/ngày)**: Kiểm tra đảm bảo không có listener nào bị rò rỉ khi người dùng chuyển Activity/Fragment.
   * *Test tương ứng*: `RepairRepositoryLifecycleTest.testListenerRemovedOnStop()` tại Task 7.
4. **Xung đột trạng thái đơn khi chốt thợ hoặc nghiệm thu**: Hai thao tác cùng lúc được xử lý bằng `Firestore.runTransaction()`, đảm bảo tính toàn vẹn dữ liệu.
   * *Test tương ứng*: `TransactionConcurrencyTest.testAcceptQuoteTransaction()` tại Task 9.
5. **Tra cứu bảo hành khi mất kết nối mạng (Offline Mode)**: Mở màn hình Lịch sử bảo hành khi không có kết nối Internet; Room Database phải nạp được dữ liệu cache đã lưu.
   * *Test tương ứng*: `BaoHanhDaoTest.testOfflineCacheRetrieval()` tại Task 3.

---

## Task Decomposition

### Task 1: Cấu hình Gradle Kotlin DSL, Package Name & Firebase Configuration
**Files:**
- Modify: `build.gradle.kts` (root)
- Modify: `app/build.gradle.kts`
- Modify: `settings.gradle.kts`
- Add: `app/google-services.json` (sao chép từ `c:\Users\aovga\Downloads\google-services.json`)
- Modify: `app/src/main/AndroidManifest.xml`

**Interfaces:**
- Consumes: `google-services.json`
- Produces: Môi trường build hoàn chỉnh cho package `com.fixnow.app` với đầy đủ dependencies: Firebase Auth/Firestore, GeoFire, osmdroid, Cloudinary, OkHttp, Gson, Room, Material 3.

- [x] **Step 1: Sao chép file `google-services.json` vào thư mục `app/`**
- [x] **Step 2: Cập nhật `build.gradle.kts` gốc**: Bổ sung classpath cho Google Services (`com.google.gms:google-services:4.4.2`).
- [x] **Step 3: Cập nhật `app/build.gradle.kts`**:
  - Đổi `namespace` và `applicationId` thành `com.fixnow.app`.
  - Cấu hình Java 17 cho `compileOptions`.
  - Thêm `buildFeatures { viewBinding = true; buildConfig = true }`.
  - Bổ sung `buildConfigField` cho `GEMINI_API_KEY`, `OPENAI_API_KEY`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_UPLOAD_PRESET`.
  - Khai báo đầy đủ các dependencies: Firebase BOM, Auth, Firestore, GeoFire, osmdroid, Glide, ExoPlayer, Cloudinary, OkHttp, Gson, Room.
- [x] **Step 4: Khai báo permissions trong `AndroidManifest.xml`**:
  `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `CAMERA`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`.
- [x] **Step 5: Chạy lệnh build kiểm tra cấu hình**:
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL`

---

### Task 2: Xây Dựng Tầng Data Models & Constants (Tiếng Việt `camelCase`)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/utils/Constants.java`
- Create: `app/src/main/java/com/fixnow/app/data/model/NhaTro.java`
- Create: `app/src/main/java/com/fixnow/app/data/model/KetQuaChanDoanAi.java`
- Create: `app/src/main/java/com/fixnow/app/data/model/NguoiDung.java`
- Create: `app/src/main/java/com/fixnow/app/data/model/YeuCauSuaChua.java`
- Create: `app/src/main/java/com/fixnow/app/data/model/BaoGia.java`
- Create: `app/src/main/java/com/fixnow/app/data/model/BaoHanhDanhGia.java`
- Test: `app/src/test/java/com/fixnow/app/data/model/ModelMappingTest.java`

**Interfaces:**
- Consumes: None
- Produces: Các POJO Java có no-arg constructor và đầy đủ getters/setters để Firestore deserialize tự động; hằng số mã chuyên môn và trạng thái đơn.

- [ ] **Step 1: Viết Unit Test `ModelMappingTest.java` kiểm tra khởi tạo POJO và chuyển đổi JSON**:
  - Test serialization/deserialization cho `NguoiDung`, `YeuCauSuaChua`, `BaoGia`, `BaoHanhDanhGia`.
- [ ] **Step 2: Chạy test để xác nhận fail**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.model.ModelMappingTest"`
  Expected: FAIL (class not found)
- [ ] **Step 3: Cài đặt `Constants.java`**:
  - Tên Collection: `COLLECTION_NGUOI_DUNG = "nguoi_dung"`, `COLLECTION_YEU_CAU = "yeu_cau_sua_chua"`, `SUB_COLLECTION_BAO_GIA = "bao_gia"`, `COLLECTION_BAO_HANH = "bao_hanh_danh_gia"`.
  - Vai trò: `ROLE_KHACH_HANG = "KHACH_HANG"`, `ROLE_CHU_TRO = "CHU_TRO"`, `ROLE_THO = "THO"`.
  - Chuyên môn: `CAT_DIEN = "DIEN"`, `CAT_NUOC = "NUOC"`, `CAT_DIEU_HOA = "DIEU_HOA"`, `CAT_MAY_TINH = "MAY_TINH"`, `CAT_GIA_DUNG = "GIA_DUNG"`.
  - Trạng thái: `STATUS_CHO_BAO_GIA = "CHO_BAO_GIA"`, `STATUS_DA_CHOT = "DA_CHOT"`, `STATUS_DANG_SUA = "DANG_SUA"`, `STATUS_CHO_NGHIEM_THU = "CHO_NGHIEM_THU"`, `STATUS_HOAN_THANH = "HOAN_THANH"`, `STATUS_DA_HUY = "DA_HUY"`.
- [ ] **Step 4: Cài đặt các file Model POJO theo đúng schema thiết kế**:
  - `NhaTro.java` (`tenNhaTro`, `diaChi`, `viDo`, `kinhDo`, `geohash`)
  - `KetQuaChanDoanAi.java` (`isValidIssue`, `categoryCode`, `detectedIssue`, `severity`, `estimatedMinPrice`, `estimatedMaxPrice`, `priceExplanation`, `recommendedSkills`, `safetyAdvice`)
  - `NguoiDung.java` (chứa đầy đủ các trường hồ sơ và danh sách `danhSachNhaTro`)
  - `YeuCauSuaChua.java` (chứa thông tin sự cố, `chanDoanAi`, trạng thái và các trường nghiệm thu)
  - `BaoGia.java` (chứa báo giá thợ)
  - `BaoHanhDanhGia.java` (chứa thông tin nghiệm thu, số tháng bảo hành, ngày hết hạn và đánh giá sao)
- [ ] **Step 5: Chạy lại test xác nhận pass**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.model.ModelMappingTest"`
  Expected: PASS

---

### Task 3: Cấu Hình Room Database, Application Class & FileProvider
**Files:**
- Create: `app/src/main/java/com/fixnow/app/data/local/BaoHanhDao.java`
- Create: `app/src/main/java/com/fixnow/app/data/local/FixNowDatabase.java`
- Create: `app/src/main/java/com/fixnow/app/FixNowApplication.java`
- Create: `app/src/main/res/xml/file_paths.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/fixnow/app/data/local/BaoHanhDaoTest.java`

**Interfaces:**
- Consumes: `BaoHanhDanhGia.java`
- Produces: `FixNowDatabase` instance dùng cho lưu cache offline; `FixNowApplication` khởi tạo Firebase, Cloudinary, osmdroid User-Agent.

- [ ] **Step 1: Viết test cho `BaoHanhDao`**: Thêm mới và truy vấn danh sách bảo hành theo `maKhachHang`.
- [ ] **Step 2: Chạy test xác nhận fail**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.local.BaoHanhDaoTest"`
  Expected: FAIL
- [ ] **Step 3: Cài đặt Entity và DAO**:
  - Gắn annotation `@Entity(tableName = "bao_hanh_danh_gia")` và `@PrimaryKey` cho `BaoHanhDanhGia`.
  - Cài đặt `BaoHanhDao` (`insert`, `getAllByKhachHang`, `getById`).
  - Cài đặt `FixNowDatabase extends RoomDatabase`.
- [ ] **Step 4: Cài đặt `FixNowApplication.java`**:
  - Khởi tạo `FirebaseApp.initializeApp(this)`.
  - Cấu hình `Configuration.getInstance().setUserAgentValue(getPackageName())` cho osmdroid.
  - Khởi tạo cấu hình Cloudinary qua `MediaManager.init()`.
- [ ] **Step 5: Tạo `file_paths.xml` và đăng ký Application trong `AndroidManifest.xml`**.
- [ ] **Step 6: Chạy test và biên dịch kiểm tra**:
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL`

---

### Task 4: Phân Hệ Xác Thực & Điều Hướng Đa Vai Trò (Auth & Multi-Role Routing)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java`
- Create: `app/src/main/java/com/fixnow/app/ui/auth/LoginActivity.java`
- Create: `app/src/main/java/com/fixnow/app/ui/auth/RegisterRoleActivity.java`
- Create: `app/src/main/res/layout/activity_login.xml`
- Create: `app/src/main/res/layout/activity_register_role.xml`
- Test: `app/src/test/java/com/fixnow/app/data/repository/AuthRepositoryTest.java`

**Interfaces:**
- Consumes: Firebase Auth, `COLLECTION_NGUOI_DUNG`, `NguoiDung.java`
- Produces: Luồng đăng ký tài khoản (chọn vai trò `KHACH_HANG`, `CHU_TRO`, `THO`), đăng nhập bằng Email/Password, lưu thông tin vào Firestore và điều hướng tới màn hình chính tương ứng.

- [ ] **Step 1: Viết test cho logic phân luồng Role**: Kiểm tra hàm xác định màn hình đích dựa trên chuỗi vai trò (`KHACH_HANG` $\rightarrow$ `CustomerMainActivity`, `THO` $\rightarrow$ `TechnicianMainActivity`).
- [ ] **Step 2: Cài đặt `AuthRepository.java`**:
  - `loginWithEmail(email, password, callback)`
  - `registerUser(email, password, NguoiDung profile, callback)`
  - `getCurrentUserProfile(callback)`
- [ ] **Step 3: Thiết kế layout `activity_login.xml` và `activity_register_role.xml`** theo Material Design 3.
- [ ] **Step 4: Cài đặt `LoginActivity.java` và `RegisterRoleActivity.java`**:
  - Giao diện đăng ký cho phép chọn vai trò qua `RadioGroup` hoặc `MaterialButtonToggleGroup`. Nếu là Thợ, hiển thị thêm các Chip chọn kỹ năng (`DIEN`, `NUOC`, `DIEU_HOA`,...). Nếu là Chủ trọ, cho phép thêm tên khu trọ.
- [ ] **Step 5: Chạy unit test và kiểm tra biên dịch**:
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL`

---

### Task 5: Nén Đa Phương Tiện & Tải Lên Cloudinary Unsigned (Media Service)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/data/remote/media/MediaCompressor.java`
- Create: `app/src/main/java/com/fixnow/app/data/remote/media/CloudinaryUploader.java`
- Test: `app/src/test/java/com/fixnow/app/data/remote/media/MediaCompressorTest.java`

**Interfaces:**
- Consumes: File ảnh/video từ URI máy
- Produces: Ảnh nén (<150KB dạng Base64 hoặc File JPEG) và URL ảnh/video bảo mật (`secure_url`) sau khi tải lên Cloudinary.

- [ ] **Step 1: Viết test cho `MediaCompressorTest.java`**: Kiểm tra tính toán tỉ lệ scale nén ảnh sao cho dung lượng đầu ra không vượt quá ngưỡng cho phép.
- [ ] **Step 2: Chạy test xác nhận fail**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.remote.media.MediaCompressorTest"`
  Expected: FAIL
- [ ] **Step 3: Cài đặt `MediaCompressor.java`**:
  - `compressImageToBase64(Context, Uri, maxWidth, maxHeight, quality)`
  - `compressImageToFile(Context, Uri, outputFile)`
- [ ] **Step 4: Cài đặt `CloudinaryUploader.java`**:
  - Gọi `MediaManager.get().upload(uri)` sử dụng `unsigned` upload preset từ `BuildConfig.CLOUDINARY_UPLOAD_PRESET`.
- [ ] **Step 5: Chạy test xác nhận pass**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.remote.media.MediaCompressorTest"`
  Expected: PASS

---

### Task 6: Động Cơ AI Đa Phương Thức (Gemini 2.5 Flash + OpenAI Fallback)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/data/remote/ai/AiDiagnosticService.java`
- Create: `app/src/main/java/com/fixnow/app/data/remote/ai/GeminiVisionClient.java`
- Create: `app/src/main/java/com/fixnow/app/data/remote/ai/OpenAiVisionClient.java`
- Create: `app/src/main/java/com/fixnow/app/data/remote/ai/AiProviderManager.java`
- Test: `app/src/test/java/com/fixnow/app/data/remote/ai/AiResponseParserTest.java`

**Interfaces:**
- Consumes: Base64 image data + mô tả triệu chứng của người dùng
- Produces: `KetQuaChanDoanAi` (chuẩn JSON: `categoryCode`, `detectedIssue`, `estimatedMinPrice`, `estimatedMaxPrice`, `safetyAdvice`...).

- [ ] **Step 1: Viết test `AiResponseParserTest.java`**: Kiểm tra việc parse chuỗi JSON trả về từ AI thành `KetQuaChanDoanAi` và xử lý trường hợp JSON có chứa định dạng markdown fence.
- [ ] **Step 2: Chạy test xác nhận fail**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.remote.ai.AiResponseParserTest"`
  Expected: FAIL
- [ ] **Step 3: Cài đặt Interface `AiDiagnosticService.java`**:
  - `void diagnoseIssue(String base64Image, String description, AiCallback callback);`
- [ ] **Step 4: Cài đặt `GeminiVisionClient.java`**:
  - Sử dụng `OkHttp` gọi endpoint `gemini-2.5-flash:generateContent?key=GEMINI_API_KEY`.
  - Thiết lập System Prompt neo giá tham chiếu địa phương và ép kiểu `application/json`.
- [ ] **Step 5: Cài đặt `OpenAiVisionClient.java`**:
  - Sử dụng `OkHttp` gọi endpoint `v1/chat/completions` với model `gpt-4o-mini` và `response_format: {type: "json_object"}`.
- [ ] **Step 6: Cài đặt `AiProviderManager.java`**:
  - Điều phối: Gọi ưu tiên `GeminiVisionClient` (miễn phí hoàn toàn). Nếu gặp mã lỗi (4xx, 5xx, timeout), tự động chuyển tiếp sang `OpenAiVisionClient`.
- [ ] **Step 7: Chạy test xác nhận pass**:
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.data.remote.ai.AiResponseParserTest"`
  Expected: PASS

---

### Task 7: Màn Hình Tạo Yêu Cầu & Thẻ Chẩn Đoán AI (Customer Flow)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/data/repository/RepairRepository.java`
- Create: `app/src/main/java/com/fixnow/app/ui/customer/CreateRequestActivity.java`
- Create: `app/src/main/res/layout/activity_create_request.xml`
- Test: `app/src/test/java/com/fixnow/app/data/repository/RepairRepositoryTest.java`

**Interfaces:**
- Consumes: `AiProviderManager`, `CloudinaryUploader`, `YeuCauSuaChua`
- Produces: Tạo document yêu cầu sửa chữa trong `yeu_cau_sua_chua` với trạng thái `CHO_BAO_GIA` và mã `geohash`.

- [ ] **Step 1: Viết test cho `RepairRepositoryTest.java`**: Kiểm tra hàm sinh mã GeoHash và đóng gói `YeuCauSuaChua`.
- [ ] **Step 2: Cài đặt `RepairRepository.java`**:
  - `createRepairRequest(YeuCauSuaChua request, Callback callback)`
  - `listenToRequest(String requestId, EventListener listener)`
- [ ] **Step 3: Thiết kế layout `activity_create_request.xml`**:
  - Khung chọn/chụp ảnh, ô nhập mô tả, nút "Phân tích bằng AI".
  - Thẻ `MaterialCardView` hiển thị kết quả chẩn đoán: tên sự cố, khoảng giá VNĐ tham chiếu, lời khuyên an toàn.
  - Nút "Đăng yêu cầu tìm thợ".
- [ ] **Step 4: Cài đặt `CreateRequestActivity.java`**:
  - Tích hợp gọi AI chẩn đoán khi người dùng chọn ảnh.
  - Bấm gửi đơn: Nén ảnh $\rightarrow$ Upload Cloudinary $\rightarrow$ Lấy tọa độ GPS $\rightarrow$ Sinh GeoHash $\rightarrow$ Ghi vào Firestore.
- [ ] **Step 5: Kiểm tra biên dịch**:
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL`

---

### Task 8: Tích Hợp Bản Đồ OpenStreetMap, GeoFire Radar & Báo Giá Thợ (Technician Flow)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/utils/LocationHelper.java`
- Create: `app/src/main/java/com/fixnow/app/utils/OsmMapHelper.java`
- Create: `app/src/main/java/com/fixnow/app/data/repository/GeoTechnicianRepository.java`
- Create: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java`
- Create: `app/src/main/java/com/fixnow/app/ui/technician/JobDetailQuoteActivity.java`
- Create: `app/src/main/res/layout/activity_technician_main.xml`
- Create: `app/src/main/res/layout/activity_job_detail_quote.xml`
- Test: `app/src/test/java/com/fixnow/app/utils/GeoFireQueryTest.java`

**Interfaces:**
- Consumes: `geofire-android-common`, `osmdroid`, `yeu_cau_sua_chua`
- Produces: Radar quét đơn hàng trong bán kính 5 km theo chuyên môn thợ; gửi báo giá vào subcollection `yeu_cau_sua_chua/{maYeuCau}/bao_gia`.

- [ ] **Step 1: Viết test cho thuật toán lọc bán kính và tính điểm matching score $S$**:
  $$S = 0.45 \times (1 - d/5) + 0.35 \times (\text{rating}/5) + 0.20 \times \min(1.0, \text{jobs}/20)$$
- [ ] **Step 2: Cài đặt `LocationHelper.java` và `OsmMapHelper.java`**:
  - Quản lý runtime permissions và `FusedLocationProviderClient`.
  - Cấu hình bản đồ osmdroid, vẽ marker thợ và bán kính quét.
- [ ] **Step 3: Cài đặt `GeoTechnicianRepository.java`**:
  - Truy vấn `GeoQueryBounds` trên Firestore với `center` và bán kính 5000m.
  - Lọc thợ có kỹ năng khớp với danh mục đơn.
- [ ] **Step 4: Cài đặt `TechnicianMainActivity.java`**:
  - Switch bật/tắt `trangThaiTrucTuyen`.
  - Radar hiển thị danh sách đơn `CHO_BAO_GIA` xung quanh.
- [ ] **Step 5: Cài đặt `JobDetailQuoteActivity.java`**:
  - Xem chi tiết sự cố, xem ảnh/video và khoảng giá tham chiếu AI.
  - Biểu mẫu nhập giá báo (VNĐ), chi tiết vật tư, thời gian đến (phút) và bấm gửi báo giá.
- [ ] **Step 6: Kiểm tra biên dịch**:
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL`

---

### Task 9: Khách Hàng So Sánh Báo Giá Realtime & Chốt Thợ (Phase 4 UI)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/ui/adapter/BaoGiaAdapter.java`
- Create: `app/src/main/java/com/fixnow/app/ui/customer/RequestTrackingActivity.java`
- Create: `app/src/main/java/com/fixnow/app/ui/customer/CustomerMainActivity.java`
- Create: `app/src/main/res/layout/activity_customer_main.xml`
- Create: `app/src/main/res/layout/activity_request_tracking.xml`
- Create: `app/src/main/res/layout/item_bao_gia.xml`
- Test: `app/src/test/java/com/fixnow/app/ui/adapter/BaoGiaPriceAlertTest.java`

**Interfaces:**
- Consumes: Subcollection `bao_gia`, `RepairRepository`
- Produces: Cập nhật đơn sang `DA_CHOT`, gán `maThoDuocChon`, `giaThoaThuan`.

- [ ] **Step 1: Viết test cho cảnh báo giá `BaoGiaPriceAlertTest`**: Báo giá cao hơn 1.3 lần mức trần AI đưa ra phải hiển thị cảnh báo đỏ.
- [ ] **Step 2: Cài đặt `BaoGiaAdapter.java`**:
  - Hiển thị thông tin thợ, điểm đánh giá sao, khoảng cách, ETA, giá đề xuất.
  - Nút "Chốt thợ này".
- [ ] **Step 3: Cài đặt `RequestTrackingActivity.java`**:
  - Thanh tiến trình 4 bước (`CHO_BAO_GIA` $\rightarrow$ `DA_CHOT` $\rightarrow$ `DANG_SUA` $\rightarrow$ `HOAN_THANH`).
  - Lắng nghe subcollection `bao_gia` thời gian thực.
  - Khách bấm "Chốt thợ": Chạy update Firestore đổi trạng thái sang `DA_CHOT`.
- [ ] **Step 4: Cài đặt `CustomerMainActivity.java`**:
  - Hiển thị bản đồ tổng quan, các nút chọn nhanh danh mục sửa chữa, nút nổi "Báo hỏng & Chẩn đoán AI".
- [ ] **Step 5: Kiểm tra biên dịch**:
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL`

---

### Task 10: Dịch Vụ Theo Dõi Vị Trí Ngầm, Nghiệm Thu & Phiếu Bảo Hành Điện Tử (Phase 5)
**Files:**
- Create: `app/src/main/java/com/fixnow/app/service/TrackingForegroundService.java`
- Create: `app/src/main/java/com/fixnow/app/ui/technician/ActiveJobProgressActivity.java`
- Create: `app/src/main/java/com/fixnow/app/data/repository/ReviewWarrantyRepository.java`
- Create: `app/src/main/java/com/fixnow/app/ui/customer/CompleteAndReviewDialog.java`
- Create: `app/src/main/java/com/fixnow/app/ui/customer/WarrantyHistoryActivity.java`
- Create: `app/src/main/res/layout/activity_active_job_progress.xml`
- Create: `app/src/main/res/layout/dialog_complete_and_review.xml`
- Create: `app/src/main/res/layout/activity_warranty_history.xml`
- Create: `app/src/main/res/layout/item_bao_hanh.xml`
- Test: `app/src/test/java/com/fixnow/app/data/repository/ReviewWarrantyTransactionTest.java`

**Interfaces:**
- Consumes: `YeuCauSuaChua`, `BaoHanhDanhGia`, `BaoHanhDao`
- Produces: `TrackingForegroundService` phát tọa độ thợ khi di chuyển; Transaction nghiệm thu cập nhật số sao của thợ; lưu phiếu bảo hành vào Room và hiển thị đếm ngược ngày bảo hành.

- [ ] **Step 1: Viết test cho Transaction tính toán điểm sao**: Kiểm tra công thức tính lại `diemDanhGia` mới của thợ:
  $$\text{newAvg} = \frac{\text{oldAvg} \times \text{completedJobs} + \text{newRating}}{\text{completedJobs} + 1}$$
- [ ] **Step 2: Cài đặt `TrackingForegroundService.java`**:
  - Chạy `startForeground()` với Notification kênh vị trí.
  - Đẩy tọa độ lên `yeu_cau_sua_chua` mỗi khi di chuyển > 15m hoặc sau mỗi 10 giây.
- [ ] **Step 3: Cài đặt `ActiveJobProgressActivity.java` (Thợ)**:
  - Nút chuyển trạng thái sang `DANG_SUA`.
  - Khi sửa xong: Chụp ảnh kết quả sau sửa, nhập số tháng bảo hành, bấm "Hoàn tất" chuyển trạng thái sang `CHO_NGHIEM_THU`.
- [ ] **Step 4: Cài đặt `ReviewWarrantyRepository.java` & `CompleteAndReviewDialog.java` (Khách)**:
  - Khi đơn sang `CHO_NGHIEM_THU`, máy khách tự động mở dialog.
  - Khách chấm sao và xác nhận: Chạy `Firestore.runTransaction()` chuyển `HOAN_THANH`, tạo `bao_hanh_danh_gia` và lưu cache vào Room Database.
- [ ] **Step 5: Cài đặt `WarrantyHistoryActivity.java`**:
  - Hiển thị danh sách phiếu bảo hành kèm huy hiệu "Còn hạn bảo hành X ngày" (màu xanh lá) hoặc "Hết hạn" (màu xám).
  - Tra cứu offline từ Room Database khi không có Internet.
- [ ] **Step 6: Chạy kiểm thử toàn bộ hệ thống**:
  Run: `powershell -Command "./gradlew test"`
  Run: `powershell -Command "./gradlew assembleDebug"`
  Expected: `BUILD SUCCESSFUL` với 100% test pass.
