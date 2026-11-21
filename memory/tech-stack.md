# Công Nghệ & Kiến Trúc Kỹ Thuật (Tech Stack & Architecture)

## 1. Triết Lý Hạ Tầng: 100% Zero-Cost Serverless

Toàn bộ công nghệ trong FixNow được lựa chọn để vận hành hoàn toàn không máy chủ riêng (Serverless) và **không phát sinh chi phí hạ tầng (0đ / không yêu cầu thẻ tín dụng)**:
* Không dùng Firebase Storage (yêu cầu gói Blaze) $\rightarrow$ thay bằng **Cloudinary Unsigned Upload** (gói miễn phí 25 GB).
* Không dùng Google Maps SDK tính phí $\rightarrow$ thay bằng **OpenStreetMap (`osmdroid`)** mã nguồn mở kết hợp `FusedLocationProviderClient`.
* Không dùng Firebase Phone SMS OTP trả phí $\rightarrow$ dùng **Firebase Auth Email/Password** (50.000 MAUs miễn phí).
* Không dùng Cloud Functions đẩy thông báo $\rightarrow$ dùng **Firestore Realtime `SnapshotListener`** trong phiên hoạt động (quản lý chặt vòng đời `onStart()`/`onStop()` để bảo toàn hạn mức 50.000 reads/ngày của gói Spark).

---

## 2. Bảng Phiên Bản Công Nghệ & Thư Viện

| Thành phần | Công nghệ / Thư viện | Phiên bản / Cấu hình | Vai trò trong dự án |
| :--- | :--- | :--- | :--- |
| **Ngôn ngữ & SDK** | Java 17, Android SDK | `minSdk = 24`, `compileSdk = 34`, `targetSdk = 34` | Nền tảng biên dịch ứng dụng Android native |
| **Build System** | Gradle Kotlin DSL + Version Catalog | AGP via `libs.versions.toml`, `viewBinding = true`, `buildConfig = true` | Quản lý cấu hình build và đọc biến từ `local.properties` |
| **Giao diện (UI)** | Material Components 3, ConstraintLayout, CoordinatorLayout | `Theme.Material3.Light.NoActionBar`, `VectorDrawable` | Hệ thống UI M3 Expressive đồng bộ từ **Stitch MCP** |
| **Xác thực & CSDL** | Firebase Authentication & Cloud Firestore | Firebase BOM `33.5.1` | Xác thực người dùng & đồng bộ đơn hàng/báo giá thời gian thực |
| **Truy vấn Địa lý** | GeoFire Android Common & Play Services Location | `geofire-android-common:3.2.0`, `play-services-location:21.3.0` | Tính mã `geohash`, lọc `GeoQueryBounds` bán kính 5 km & lấy tọa độ GPS |
| **Bản đồ số** | osmdroid (OpenStreetMap) | `osmdroid-android:6.1.18` | Bản đồ khu vực khách, Radar thợ 5 km & Live-tracking vị trí thợ |
| **Động cơ Vision AI** | Google Gemini API + OpenAI Vision REST | `gemini-2.5-flash` (chính) $\rightarrow$ `gpt-4o-mini` (dự phòng) | Chẩn đoán hỏng hóc qua ảnh Base64 & neo khung giá VNĐ |
| **Mạng & JSON** | Square OkHttp3 + Google Gson | `okhttp:4.12.0`, `gson:2.11.0` | Gọi REST API tới Gemini / OpenAI và parse JSON an toàn |
| **Đa phương tiện** | Cloudinary Android SDK + Glide + Media3 | `cloudinary-android:2.8.0`, `glide:4.16.0`, `media3-exoplayer:1.4.1` | Nén JPEG/Base64, upload ảnh unsigned lên đám mây & hiển thị ảnh |
| **Lưu trữ Offline** | AndroidX Room Database | `room-runtime:2.6.1` + `room-compiler:2.6.1` | Lưu cache phiếu bảo hành điện tử tra cứu khi mất kết nối mạng |
| **Định vị ngầm** | Android Foreground Service | `foregroundServiceType="location"` | Cập nhật tọa độ thợ mỗi $\ge 15\text{ m}$ / $10\text{ giây}$ khi đang trên đường tới khách |
| **Kiến trúc & MVVM** | AndroidX Lifecycle `ViewModel` & `LiveData` | `lifecycle-viewmodel:2.8.7`, `lifecycle-livedata:2.8.7` | 10 `ViewModel` chuyên trách theo màn hình/dialog, tự dọn listener/executor trong `onCleared()` |
| **Đóng gói Release** | R8 / ProGuard (`isMinifyEnabled = true`) | `app/proguard-rules.pro` + `@Keep` | Thu gọn APK & tài nguyên (`isShrinkResources = true`), bảo toàn reflection Firestore/Gson/Room |
| **Kiểm thử** | JUnit 4 + Core Testing + Espresso | `junit:4.13.2`, `core-testing:2.2.0`, `espresso-core:3.6.1` | 21 bộ Unit Test (81 tests) + 5 bộ Espresso Instrumentation Tests (`androidTest`) |

---

## 3. Các Cơ Chế Kỹ Thuật & Công Thức Trọng Tâm

### 3.1. Cơ chế Vision AI 3 tầng chịu lỗi (`AiProviderManager`)
1. **Tầng 1 (Ưu tiên miễn phí)**: Gọi `GeminiVisionClient` (`gemini-2.5-flash:generateContent` với `responseMimeType: "application/json"` và System Prompt mặt bằng giá sửa chữa đô thị Việt Nam).
2. **Tầng 2 (Dự phòng tự động)**: Nếu Gemini thiếu key, timeout hoặc trả mã lỗi HTTP, tự động chuyển tiếp sang `OpenAiVisionClient` (`gpt-4o-mini` với `json_object`).
3. **Tầng 3 (Fallback nội bộ không bao giờ đứt luồng)**: Nếu cả hai provider đều lỗi hoặc máy chưa cấu hình API key, `AiResponseParser.createFallbackResult(description)` tự động phân loại từ khóa tiếng Việt và cấp khung giá tham chiếu an toàn để người dùng vẫn đăng đơn bình thường.

### 3.2. Truy vấn bán kính 5 km không cần Composite Index (`GeoTechnicianRepository`)
* Sử dụng `GeoFireUtils.getGeoHashQueryBounds(center, 5000.0)` sinh các dải `startHash..endHash` và chạy song song `orderBy("geohash").startAt(...).endAt(...)` kết hợp `Tasks.whenAllComplete(...)`.
* Lọc hậu kỳ qua `filterAndDeduplicateNearbyRequests(...)`: khử trùng lặp theo `maYeuCau`, giữ trạng thái `CHO_BAO_GIA`, kiểm tra khoảng cách thực `GeoFireUtils.getDistanceBetween <= 5000m`, khớp chuyên môn `kyNang` của thợ và sắp xếp gần nhất trước.

### 3.3. Các công thức nghiệp vụ đã khóa bằng Unit Test
* **Điểm khớp lệnh thợ (`GeoTechnicianRepository.calculateMatchingScore`)**:
  $$S = 0.45 \times \left(1 - \frac{\min(d, 5)}{5}\right) + 0.35 \times \left(\frac{r}{5}\right) + 0.20 \times \min\left(1.0, \frac{\text{jobs}}{20}\right)$$
* **Ngưỡng cảnh báo đội giá (`BaoGiaAdapter.isPriceHighAlert` & `FixBotFeedbackHelper.evaluateQuotePrice`)**:
  * Chuẩn khung AI: `giaDeXuat <= aiMaxPrice`
  * Nhỉnh hơn trần AI: `aiMaxPrice < giaDeXuat <= 1.3 * aiMaxPrice`
  * Cảnh báo đỏ vượt trần: `giaDeXuat > (long)(aiMaxPrice * 1.3)`
* **Cập nhật điểm sao trung bình của thợ trong Transaction (`ReviewWarrantyRepository.computeNewAverageRating`)**:
  $$\text{newAvg} = \text{round}_{0.1}\left(\frac{\text{oldAvg} \times \text{completedJobs} + \text{newRating}}{\text{completedJobs} + 1}\right)$$

---

## 4. Cấu Hình Biến Môi Trường (`local.properties`)

Để kích hoạt đầy đủ AI thực tế và upload ảnh lên Cloudinary khi chạy máy thật, thêm các khóa sau vào file `local.properties` ở thư mục gốc (file này đã được `.gitignore` bảo vệ):

```properties
sdk.dir=C\:\\Users\\aovga\\AppData\\Local\\Android\\Sdk
GEMINI_API_KEY=your_google_ai_studio_key
OPENAI_API_KEY=your_optional_openai_key
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_UPLOAD_PRESET=your_unsigned_preset
```
