# Tài Liệu Thiết Kế Kỹ Thuật Nhóm 3: MVVM ViewModels, Dọn Dẹp Template, R8 Release & Espresso UI Tests

**Ngày lập**: 2026-11-21  
**Dự án**: FixNow Vietnam (`com.fixnow.app`)  
**Trạng thái**: Đã được người dùng phê duyệt (`duyệt /swarm`)  
**Quy mô (Size)**: Tái cấu trúc kiến trúc & đóng gói kỹ thuật (Group 3 Tech Debt & Release Readiness)

---

## 1. Mục Đích & Bối Cảnh (Intent & The Why)

Ứng dụng FixNow đã hoàn thành phần chức năng 5 Phase và giao diện Material Design 3 Expressive kèm linh vật FixBot, nhưng vẫn còn 4 khoản nợ kỹ thuật ở Nhóm 3:
1. Toàn bộ 9 màn hình/dialog (`ui/`) đang gọi trực tiếp `AuthRepository`, `RepairRepository`, `GeoTechnicianRepository`, `ReviewWarrantyRepository`, thậm chí gọi trực tiếp `FirebaseFirestore.getInstance()` trong `CustomerMainActivity`, `TechnicianMainActivity` và `ActiveJobProgressActivity`. Trạng thái đang tải và kết quả bất đồng bộ gắn vào vòng đời `Activity`, dễ mất khi xoay màn hình và chưa kiểm thử đơn vị được tầng điều phối UI.
2. Còn sót template rỗng `MainActivity.java`, `activity_main.xml` và khai báo trong `AndroidManifest.xml` sau khi 3 vai trò đều đã có màn hình riêng.
3. Cấu hình `release` trong `app/build.gradle.kts` đang tắt minify (`isMinifyEnabled = false`) và trỏ tới `proguard-rules.pro` chưa tồn tại, tiềm ẩn rủi ro R8 làm gãy reflection của Firestore POJO / Gson khi phát hành APK Release.
4. Thư mục `app/src/androidTest/` mới chỉ có `ExampleInstrumentedTest.java` mặc định, chưa có bộ Espresso Instrumentation Tests cho các màn hình cốt lõi.

---

## 2. Mục Tiêu, Phi Mục Tiêu & Chống Mục Tiêu (Goals, Non-Goals, Anti-Goals)

### 2.1. Mục Tiêu (Goals)
- **Tách hoàn toàn tầng `ViewModel` chuẩn MVVM** (`androidx.lifecycle.ViewModel` + `LiveData`) cho toàn bộ 9 màn hình/dialog chính, loại bỏ 100% truy vấn `FirebaseFirestore` và gọi Repository trực tiếp ra khỏi `Activity`/`Dialog`.
- **Kiểm thử đơn vị tầng `ViewModel`** bằng JUnit4 + `InstantTaskExecutorRule` thông qua tiêm Repository (không phụ thuộc Firebase thật).
- **Dọn dẹp template dư**: Xóa `MainActivity.java`, `activity_main.xml` và thẻ `<activity android:name=".MainActivity" />` trong `AndroidManifest.xml`.
- **Sẵn sàng đóng gói Release với ProGuard/R8**: Tạo `app/proguard-rules.pro`, giữ nguyên trường POJO bằng `@Keep`, bật `isMinifyEnabled = true` + `isShrinkResources = true` cho `release` và chứng minh build thành công `./gradlew assembleRelease`.
- **Bộ Espresso Instrumentation Tests (`app/src/androidTest/`)**: Kiểm thử luồng UI ngoại tuyến/không cần mạng cho `LoginActivity`, `RegisterRoleActivity`, `CreateRequestActivity`, `JobDetailQuoteActivity`, và `WarrantyHistoryActivity`, biên dịch thành công `./gradlew assembleDebugAndroidTest`.

### 2.2. Phi Mục Tiêu (Non-Goals)
- Không thay đổi giao diện người dùng (XML layout, màu sắc, linh vật FixBot) đã hoàn thiện ở đợt nâng cấp trước.
- Không thay đổi cấu trúc schema Firestore hay Room Database.
- Không tích hợp DI framework nặng (Hilt/Dagger) cho bản 1.0 Java; dùng constructor injection thuần kết hợp `ViewModelProvider`.

### 2.3. Chống Mục Tiêu (Anti-Goals)
- Không giữ tham chiếu `Context`/`Activity`/`View` bên trong `ViewModel` để tránh rò rỉ bộ nhớ (khi cần dùng `MediaCompressor` hoặc Room chỉ nhận `ApplicationContext` tạm thời trong lời gọi hàm).
- Không để `ListenerRegistration` hay `ExecutorService` bị rò rỉ: mọi listener đăng ký qua `ViewModel` phải được gỡ ở `onStop()` và dọn dẹp chắc chắn trong `ViewModel.onCleared()`.
- Không làm gãy bất kỳ bài kiểm thử đơn vị nào trong 40 bài test hiện có.

---

## 3. Ràng Buộc Kỹ Thuật (Constraints)

1. Ngôn ngữ Java 17, `minSdk = 24`, `targetSdk = 34`, AGP `9.3.3` (Gradle Kotlin DSL).
2. Toàn bộ lớp POJO trong `com.fixnow.app.data.model.*` phải giữ nguyên constructor rỗng, getter/setter và tên trường `camelCase` tiếng Việt khi R8 obfuscate (`@Keep` + keep rules).
3. Môi trường hiện tại không có thiết bị/emulator Android gắn sẵn (`adb devices` trống), nên Espresso test cần được viết độc lập mạng/Firebase để không phụ thuộc backend và được xác minh biên dịch qua `./gradlew assembleDebugAndroidTest`.

---

## 4. Phương Án Kiến Trúc Đã Chọn (Approaches)

### Phương án A: `ViewModel` chuyên trách theo từng màn hình/dialog + Tiêm Repository — ĐƯỢC CHỌN
- **Mô tả**: Tạo 10 `ViewModel` gọn, đơn nhiệm tại `com.fixnow.app.ui.viewmodel/`:
  - `LoginViewModel`, `RegisterRoleViewModel`
  - `CustomerMainViewModel`, `CreateRequestViewModel`, `RequestTrackingViewModel`
  - `TechnicianMainViewModel`, `JobDetailQuoteViewModel`, `ActiveJobProgressViewModel`
  - `WarrantyHistoryViewModel`, `CompleteReviewViewModel`
  Mỗi `ViewModel` mở rộng `androidx.lifecycle.ViewModel` (có constructor rỗng cho `ViewModelProvider` mặc định và constructor có tham số để tiêm fake/test Repository trong Unit Test).
- **Ưu điểm**: Tách bạch state giữa các màn hình, giữ state sống qua xoay màn hình, dọn dẹp `ListenerRegistration` & `ExecutorService` tập trung trong `onCleared()`, test thuần JVM không cần Robolectric.

### Phương án B: Gộp 3-4 `ViewModel` lớn theo vai trò (`AuthViewModel`, `CustomerViewModel`, `TechnicianViewModel`) — Loại
- **Lý do loại**: Dễ trộn lẫn state giữa màn tạo đơn, màn theo dõi và màn trang chủ; tăng nguy cơ kích hoạt observer nhầm hoặc rò rỉ dữ liệu đơn cũ.

---

## 5. Thiết Kế Chi Tiết (Specifications)

1. **Bổ sung Repository Methods (`data/repository/`)**:
   - `RepairRepository`: `listenToCustomerActiveRequest(...)`, `markRepairInProgress(...)`, `submitRepairForReview(...)`.
   - `GeoTechnicianRepository`: `listenToTechnicianActiveJob(...)`.
   - `ReviewWarrantyRepository`: thêm `protected ReviewWarrantyRepository(FirebaseFirestore firestore)` phục vụ test double.
   - `AuthRepository` / `RepairRepository` / `GeoTechnicianRepository`: đảm bảo các phương thức được gọi bởi `ViewModel` đều không `final` và các constructor `(null, ...)` an toàn khi subclass giả lập trong Unit Test.
2. **Tầng `ViewModel` (`ui/viewmodel/`)**:
   - Đẩy toàn bộ gọi Repository, nén/upload ảnh đa luồng, gọi AI chẩn đoán, listener đơn hàng/báo giá, đánh giá giá FixBot và Transaction nghiệm thu vào `ViewModel`.
   - Giao diện `Activity` và `CompleteAndReviewDialog` chỉ làm nhiệm vụ: khởi tạo ViewBinding, xử lý quyền Runtime / Camera / `MapView` / `Intent`, chuyển sự kiện người dùng sang `ViewModel` và `observe` `LiveData`.
3. **Dọn dẹp & R8 (`app/proguard-rules.pro`, `app/build.gradle.kts`, `AndroidManifest.xml`)**:
   - Xóa `MainActivity.java`, `activity_main.xml` và khai báo manifest.
   - Giữ `@Keep` + `-keep class com.fixnow.app.data.model.** { *; }` và rule chuẩn cho Firestore, Gson, Room, OkHttp, Cloudinary, GeoFire, osmdroid, ViewBinding.
   - Bật `isMinifyEnabled = true` & `isShrinkResources = true` ở `buildTypes.release`.
4. **Espresso Tests (`app/src/androidTest/java/com/fixnow/app/ui/`)**:
   - `LoginUiTest`, `RegisterRoleUiTest`, `CreateRequestUiTest`, `JobDetailQuoteUiTest`, `WarrantyHistoryUiTest` dùng `ActivityScenario` + Espresso matchers trên `strings.xml`/View IDs, chạy độc lập không cần kết nối Firebase hay mạng.
