# FixNow Group 3 (MVVM ViewModels, Cleanup, R8 Release & Espresso) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans (or coordinated `/swarm`) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tách toàn bộ 9 màn hình/dialog của FixNow sang kiến trúc MVVM (`ViewModel` + `LiveData` có Unit Test), xóa template `MainActivity` dư, kích hoạt ProGuard/R8 Release hoàn chỉnh và bổ sung bộ Espresso Instrumentation Tests trong `app/src/androidTest/`.

**Architecture:** Triển khai qua 4 wave không chồng chéo file: Wave 1 chuẩn hóa Repository ports, `@Keep` POJOs, `proguard-rules.pro`, `build.gradle.kts`, và xóa `MainActivity`; Wave 2 xây dựng 10 `ViewModel` thuần `androidx.lifecycle.ViewModel` kèm Unit Test (`InstantTaskExecutorRule`); Wave 3 nối song song 3 cụm UI (`auth-mvvm`, `customer-mvvm`, `tech-mvvm`) vào `ViewModel` + viết bộ `espresso-tests`; Wave 4 kiểm chứng toàn bộ Unit Test, APK Debug, APK Release (R8 minify) và APK AndroidTest.

**Tech Stack:** Java 17, Android SDK 34, AGP 9.3.3, R8/ProGuard, Lifecycle `ViewModel` & `LiveData` 2.8.7, `androidx.arch.core:core-testing:2.2.0`, Espresso `3.6.1`, JUnit 4.

**Spec:** [docs/superpowers/specs/2026-11-21-fixnow-group3-mvvm-release-design.md](file:///c:/Documents/adr/Fixnow/docs/superpowers/specs/2026-11-21-fixnow-group3-mvvm-release-design.md)

---

## Global Constraints

- Package Name: `com.fixnow.app`, Java 17, không sửa `res/layout/*.xml` (trừ xóa `activity_main.xml`), không sửa `res/values/*`, không làm hỏng ViewBinding.
- Toàn bộ 6 POJO trong `com.fixnow.app.data.model.*` giữ nguyên constructor rỗng, getters/setters và được gắn `@androidx.annotation.Keep`.
- Không `Activity` hay `Dialog` nào được giữ lời gọi trực tiếp `FirebaseFirestore.getInstance()` hay gọi trực tiếp Repository khi đã chuyển sang `ViewModel`.
- `ViewModel` không giữ tham chiếu `Activity`, `View`, hoặc `Context` (chỉ nhận `Context` tạm thời qua tham số phương thức và gọi `getApplicationContext()` khi cần `MediaCompressor` hoặc Room).
- `buildTypes.release` bật `isMinifyEnabled = true` và `isShrinkResources = true` kèm `proguard-rules.pro` build thành công `./gradlew assembleRelease`.

## Review Focus

1. **Tải dữ liệu khi xoay màn hình (`onCreate` gọi lặp lại)**: Các `Activity` chỉ nên kích hoạt lệnh load ban đầu (profile, warranty list, tracking listener) nếu `ViewModel` chưa có dữ liệu / thông qua `savedInstanceState == null` hoặc guard trong `ViewModel`, không xóa mất kết quả AI/ảnh đã chọn khi xoay màn hình.
   * *Kiểm chứng*: Unit test idempotent/state preservation tại Task 2 và code audit ở Task 3–5.
2. **Dọn dẹp `ListenerRegistration` & `ExecutorService` khi đóng màn hình hoặc `onStop()`**: `CustomerMainViewModel`, `RequestTrackingViewModel`, `TechnicianMainViewModel` phải gỡ listener ở `onStop()` VÀ trong `onCleared()`; `CreateRequestViewModel` và `ActiveJobProgressViewModel` phải tắt `ExecutorService` an toàn trong `onCleared()`.
   * *Test tương ứng*: Unit test `onCleared` / `stopListening` trong Task 2.
3. **Nén ảnh / Upload Cloudinary hoặc gọi AI khi thiếu key / lỗi mạng trong `ViewModel`**: Không được crash trên background thread hay bỏ quên tắt trạng thái loading (`isLoading = false`).
   * *Test tương ứng*: `CreateRequestViewModelTest` & `ActiveJobProgressViewModelTest` tại Task 2.
4. **R8 / ProGuard strip nhầm POJO reflection của Firestore, Gson, Room hoặc osmdroid**: Tất cả 6 POJO, Room DAO/Database, Retrofit/OkHttp/Gson, Cloudinary và osmdroid phải có keep rules trong `app/proguard-rules.pro` và vượt qua `./gradlew assembleRelease`.
   * *Kiểm chứng*: `./gradlew assembleRelease --console=plain` tại Task 1 và Task 7.
5. **Espresso Instrumentation Test chạy ổn định khi máy không có mạng / chưa đăng nhập Firebase**: Các test trong `app/src/androidTest/` phải tránh khởi tạo phụ thuộc mạng thực hoặc bị kẹt bởi dialog hệ thống/Firebase Auth network call.
   * *Kiểm chứng*: `./gradlew assembleDebugAndroidTest --console=plain` và audit nội dung test tại Task 6 & Task 7.

---

## Task Decomposition

### Task 1: Repository Ports, POJO `@Keep`, Xóa `MainActivity` & Cấu Hình ProGuard/R8 Release
**Owner (Swarm):** `repo-cleanup` (Wave 1)  
**Files:**
- Delete: `app/src/main/java/com/fixnow/app/MainActivity.java`
- Delete: `app/src/main/res/layout/activity_main.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/build.gradle.kts`
- Create: `app/proguard-rules.pro`
- Modify: `app/src/main/keepRules/rules.keep`
- Modify: `app/src/main/java/com/fixnow/app/data/model/NguoiDung.java`, `NhaTro.java`, `KetQuaChanDoanAi.java`, `YeuCauSuaChua.java`, `BaoGia.java`, `BaoHanhDanhGia.java`
- Modify: `app/src/main/java/com/fixnow/app/data/repository/RepairRepository.java`, `GeoTechnicianRepository.java`, `ReviewWarrantyRepository.java`
- Modify: `app/src/test/java/com/fixnow/app/data/repository/RepairRepositoryTest.java`

**Interfaces:**
- Consumes: `Constants`, `YeuCauSuaChua`, `BaoGia`, `BaoHanhDanhGia`, `FixNowDatabase`.
- Produces:
  - `RepairRepository`:
    - `public ListenerRegistration listenToCustomerActiveRequest(String maKhachHang, RequestListener listener)` (calling `listener.onUpdate(null)` when no active request exists)
    - `public void markRepairInProgress(String maYeuCau, Callback<Void> callback)`
    - `public void submitRepairForReview(String maYeuCau, long finalPrice, int warrantyMonths, String warrantyTerms, String photoUrl, Callback<Void> callback)`
  - `GeoTechnicianRepository`:
    - `public interface ActiveJobListener { void onUpdate(@Nullable YeuCauSuaChua job); void onError(Exception error); }`
    - `public ListenerRegistration listenToTechnicianActiveJob(String maTho, ActiveJobListener listener)`
  - `ReviewWarrantyRepository`:
    - `protected ReviewWarrantyRepository(FirebaseFirestore firestore)` (allows test subclasses `(null)`)
  - Test dependency `androidx.arch.core:core-testing:2.2.0` & Espresso test dependencies in `app/build.gradle.kts`.
  - Release R8 enabled with `app/proguard-rules.pro` + `@Keep` on all 6 POJOs.

- [ ] **Step 1: Viết/cập nhật test trong `RepairRepositoryTest.java`** kiểm tra validation đầu vào của `markRepairInProgress` / `submitRepairForReview` (null/empty `maYeuCau`, invalid `finalPrice <= 0`). Chạy test xác nhận fail.
- [ ] **Step 2: Xóa `MainActivity.java`, `activity_main.xml` và xóa thẻ `<activity android:name=".MainActivity" ... />` khỏi `AndroidManifest.xml`**.
- [ ] **Step 3: Gắn `@androidx.annotation.Keep`** lên tất cả 6 POJO trong `com.fixnow.app.data.model.*`.
- [ ] **Step 4: Cập nhật `app/build.gradle.kts`, tạo `app/proguard-rules.pro`, cập nhật `app/src/main/keepRules/rules.keep`**:
  - `release`: `isMinifyEnabled = true`, `isShrinkResources = true`.
  - `dependencies`: thêm `testImplementation("androidx.arch.core:core-testing:2.2.0")`, `androidTestImplementation("androidx.test:rules:1.6.1")`, `androidTestImplementation("androidx.test.espresso:espresso-intents:3.6.1")`.
  - Keep rules cho `com.fixnow.app.data.model.**`, `@Keep`, Firestore/Firebase, Gson, Room, OkHttp, Cloudinary, GeoFire, osmdroid, ViewBinding (`databinding.*Binding`).
- [ ] **Step 5: Bổ sung các method mới vào `RepairRepository`, `GeoTechnicianRepository` và constructor `protected ReviewWarrantyRepository(FirebaseFirestore)`**.
- [ ] **Step 6: Chạy kiểm thử & Build Release**
  Run: `powershell -Command "$env:ANDROID_HOME='C:\Users\aovga\AppData\Local\Android\Sdk'; ./gradlew testDebugUnitTest assembleRelease --console=plain"`
  Expected: `BUILD SUCCESSFUL` (100% unit test pass + `app-release-unsigned.apk` generated cleanly).
- [ ] **Step 7: Commit** trên branch worker.

---

### Task 2: Xây Dựng 10 `ViewModel` Chuẩn MVVM & Unit Test Thuần JVM (TDD)
**Owner (Swarm):** `vm-core` (Wave 2 — chạy sau khi Task 1 merge vào `master`)  
**Files:**
- Create under `app/src/main/java/com/fixnow/app/ui/viewmodel/`:
  - `LoginViewModel.java`
  - `RegisterRoleViewModel.java`
  - `CustomerMainViewModel.java`
  - `CreateRequestViewModel.java`
  - `RequestTrackingViewModel.java`
  - `TechnicianMainViewModel.java`
  - `JobDetailQuoteViewModel.java`
  - `ActiveJobProgressViewModel.java`
  - `WarrantyHistoryViewModel.java`
  - `CompleteReviewViewModel.java`
- Create Unit Tests under `app/src/test/java/com/fixnow/app/ui/viewmodel/`:
  - `LoginViewModelTest.java`
  - `RegisterRoleViewModelTest.java`
  - `CustomerMainViewModelTest.java`
  - `CreateRequestViewModelTest.java`
  - `RequestTrackingViewModelTest.java`
  - `TechnicianMainViewModelTest.java`
  - `JobDetailQuoteViewModelTest.java`
  - `ActiveJobProgressViewModelTest.java`
  - `WarrantyHistoryViewModelTest.java`
  - `CompleteReviewViewModelTest.java`

**Interfaces:**
- Consumes: `AuthRepository`, `RepairRepository`, `GeoTechnicianRepository`, `ReviewWarrantyRepository`, `AiDiagnosticService` / `AiProviderManager`, `MediaCompressor`, `CloudinaryUploader`, `FixBotFeedbackHelper`, POJOs.
- Produces (exact `ViewModel` class names & public API consumed by Tasks 3, 4, 5):
  - **`LoginViewModel`**: `getIsLoading()`, `getLoginSuccessUser()`, `getEmailError()`, `getPasswordError()`, `getToastMessage()`, `isUserLoggedIn()`, `checkExistingSession()`, `login(email, password)`, `clearErrors()`.
  - **`RegisterRoleViewModel`**: `getSelectedRole()`, `getMascotSpeech()`, `getIsLoading()`, `getRegisteredUser()`, `getToastMessage()`, `getFullNameError()`, `getPhoneError()`, `getEmailError()`, `getPasswordError()`, `getPropertyNameError()`, `selectRole(role)`, `register(fullName, phone, email, password, skills, propName, propAddress)`.
  - **`CustomerMainViewModel`**: `getUserProfile()`, `getLandlordProperties()`, `getSelectedProperty()`, `getActiveRequest()`, `getIsSavingProperty()`, `getPropertyAddedEvent()`, `getToastMessage()`, `loadUserProfile()`, `selectProperty(NhaTro)`, `addLandlordProperty(name, address, lat, lng)`, `startListeningActiveRequest()`, `stopListeningActiveRequest()`, `getCurrentUserId()`, `logout()`.
  - **`CreateRequestViewModel`**: `getUserProfile()`, `getBase64Image()`, `getIsAiScanning()`, `getAiResult()`, `getIsSubmitting()`, `getCreatedRequestId()`, `getToastMessage()`, `getDescriptionError()`, `getAddressError()`, `preloadUserProfile()`, `processSelectedImage(Context, Uri)`, `diagnoseIssue(Context, Uri, String description)`, `submitRequest(Context, Uri, String description, String address, double lat, double lng, String preselectedCategory)`.
    * Inject media compression/upload interfaces (`ImageEncoder`, `ImageUploader`) in test constructor so `CreateRequestViewModelTest` runs cleanly on pure JVM without Android `BitmapFactory`/Cloudinary!
  - **`RequestTrackingViewModel`**: `getRequest()`, `getQuotations()`, `getIsProcessing()`, `getToastMessage()`, `getCancelSuccess()`, `getAcceptSuccess()`, `startListening(requestId)`, `stopListening()`, `acceptQuotation(requestId, BaoGia)`, `cancelRequest(requestId)`.
  - **`TechnicianMainViewModel`**: `getTechnicianProfile()`, `getNearbyJobs()`, `getIsScanningRadar()`, `getRadarError()`, `getActiveAssignedJob()`, `getOnlineStatusResult()`, `getToastMessage()`, `loadTechnicianProfile()`, `scanNearbyJobs(lat, lng)`, `updateOnlineStatus(isOnline, lat, lng)`, `startListeningActiveAssignedJob()`, `stopListeningActiveAssignedJob()`, `logout()`.
  - **`JobDetailQuoteViewModel`**: `getTechnicianProfile()`, `getPriceFeedback()`, `getIsSubmitting()`, `getSubmitSuccessQuoteId()`, `getQuotedPriceError()`, `getToastMessage()`, `loadTechnicianProfile()`, `evaluatePriceInput(rawPrice, aiMin, aiMax)`, `submitQuotation(job, distanceKm, rawPrice, costDetails, rawEta)`.
  - **`ActiveJobProgressViewModel`**: `getJobStatus()`, `getIsStartingRepair()`, `getIsCompleting()`, `getCompletionSuccess()`, `getToastMessage()`, `getFinalPriceError()`, `initJobStatus(status)`, `startRepair(requestId)`, `completeRepair(Context, requestId, rawFinalPrice, warrantyMonths, warrantyTerms, afterPhotoUri)`. (Inject `ImageUploader` / file compressor interface for pure JVM testing!)
  - **`WarrantyHistoryViewModel`**: `getWarranties()`, `getIsLoading()`, `getOfflineNotice()`, `loadWarrantyHistory(Context)`.
  - **`CompleteReviewViewModel`**: `getIsSubmitting()`, `getCompletedWarranty()`, `getErrorMessage()`, `submitReview(Context, YeuCauSuaChua, float rating, String comment)`.

- [ ] **Step 1: Viết 10 bộ Unit Test trong `app/src/test/java/com/fixnow/app/ui/viewmodel/`** sử dụng `InstantTaskExecutorRule` và fake repository subclasses (không khởi tạo Firebase).
- [ ] **Step 2: Chạy test xác nhận fail** (`./gradlew testDebugUnitTest`).
- [ ] **Step 3: Cài đặt 10 lớp `ViewModel`** trong `app/src/main/java/com/fixnow/app/ui/viewmodel/`, đảm bảo dọn dẹp `ListenerRegistration` và `ExecutorService` trong `onCleared()`, không giữ `Context`/`View`.
- [ ] **Step 4: Chạy lại toàn bộ Unit Tests** (`./gradlew testDebugUnitTest --console=plain`) — 100% PASS.
- [ ] **Step 5: Commit** trên branch worker.

---

### Task 3: Nối `LoginActivity` & `RegisterRoleActivity` Với MVVM ViewModels
**Owner (Swarm):** `auth-mvvm` (Wave 3 — chạy sau khi Task 2 merge vào `master`)  
**Files:**
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/LoginActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/RegisterRoleActivity.java`

**Interfaces:**
- Consumes: `LoginViewModel`, `RegisterRoleViewModel` từ Task 2.
- Produces: Zero direct `AuthRepository` instance calls for auth ops inside `LoginActivity` / `RegisterRoleActivity` (`AuthRepository.resolveDestinationClass` static helper vẫn dùng được cho navigation).

- [ ] **Step 1: Nối `LoginActivity.java` qua `new ViewModelProvider(this).get(LoginViewModel.class)`**, observe `LiveData` trạng thái loading, lỗi validation, toast và điều hướng.
- [ ] **Step 2: Nối `RegisterRoleActivity.java` qua `new ViewModelProvider(this).get(RegisterRoleViewModel.class)`**, observe `selectedRole`, `mascotSpeech`, field errors, loading và `registeredUser` (giữ nguyên highlight card & toggle skills/landlord).
- [ ] **Step 3: Biên dịch kiểm tra `./gradlew compileDebugJavaWithJavac --console=plain`** và commit.

---

### Task 4: Nối Cụm Khách Hàng & Bảo Hành Với MVVM ViewModels
**Owner (Swarm):** `customer-mvvm` (Wave 3 — chạy song song với Task 3, 5, 6 sau khi Task 2 merge vào `master`)  
**Files:**
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CustomerMainActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CreateRequestActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/RequestTrackingActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/WarrantyHistoryActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CompleteAndReviewDialog.java`

**Interfaces:**
- Consumes: `CustomerMainViewModel`, `CreateRequestViewModel`, `RequestTrackingViewModel`, `WarrantyHistoryViewModel`, `CompleteReviewViewModel`.
- Produces: Zero direct `FirebaseFirestore` / `ExecutorService` / non-static Repository calls in Customer & Warranty UI classes.

- [ ] **Step 1: Refactor `CustomerMainActivity.java`** dùng `CustomerMainViewModel` (bỏ `FirebaseFirestore`, listener/logout/addProperty đều qua ViewModel).
- [ ] **Step 2: Refactor `CreateRequestActivity.java`** dùng `CreateRequestViewModel` (giữ Camera `TakePicture`, `FileProvider`, permissions, pulse animator trên UI; bỏ `executor`, `aiProviderManager`, `repairRepository`, `authRepository`).
- [ ] **Step 3: Refactor `RequestTrackingActivity.java`** dùng `RequestTrackingViewModel` (start/stop listening trong `onStart()`/`onStop()`, observe `request` & `quotations`, `acceptQuotation`, `cancelRequest`).
- [ ] **Step 4: Refactor `WarrantyHistoryActivity.java` & `CompleteAndReviewDialog.java`** dùng `WarrantyHistoryViewModel` & `CompleteReviewViewModel` (giữ nguyên `CompleteAndReviewDialog.newInstance(YeuCauSuaChua, OnReviewCompletedListener)`).
- [ ] **Step 5: Biên dịch kiểm tra `./gradlew compileDebugJavaWithJavac --console=plain`** và commit.

---

### Task 5: Nối Cụm Thợ Sửa Chữa Với MVVM ViewModels
**Owner (Swarm):** `tech-mvvm` (Wave 3 — chạy song song với Task 3, 4, 6 sau khi Task 2 merge vào `master`)  
**Files:**
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/JobDetailQuoteActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/ActiveJobProgressActivity.java`

**Interfaces:**
- Consumes: `TechnicianMainViewModel`, `JobDetailQuoteViewModel`, `ActiveJobProgressViewModel`.
- Produces: Zero direct `FirebaseFirestore` / `ExecutorService` / non-static Repository calls in Technician UI classes.

- [ ] **Step 1: Refactor `TechnicianMainActivity.java`** dùng `TechnicianMainViewModel` (bỏ `FirebaseFirestore.getInstance()`, `geoRepo`, `authRepo`; giữ `OsmMapHelper`, `LocationHelper`, permissions, pulse animator).
- [ ] **Step 2: Refactor `JobDetailQuoteActivity.java`** dùng `JobDetailQuoteViewModel` (TextWatcher gọi `viewModel.evaluatePriceInput(...)`, observe `priceFeedback` & `submitSuccessQuoteId`).
- [ ] **Step 3: Refactor `ActiveJobProgressActivity.java`** dùng `ActiveJobProgressViewModel` (bỏ `firestore` & `executor`; giữ `TakePicture` + `FileProvider`, `ACTION_DIAL`, `TrackingForegroundService`).
- [ ] **Step 4: Biên dịch kiểm tra `./gradlew compileDebugJavaWithJavac --console=plain`** và commit.

---

### Task 6: Bộ Espresso Instrumentation Tests (`app/src/androidTest/`)
**Owner (Swarm):** `espresso-tests` (Wave 3 — chạy song song với Task 3, 4, 5)  
**Files:**
- Create under `app/src/androidTest/java/com/fixnow/app/ui/`:
  - `LoginActivityTest.java`
  - `RegisterRoleActivityTest.java`
  - `CreateRequestActivityTest.java`
  - `JobDetailQuoteActivityTest.java`
  - `WarrantyHistoryActivityTest.java`

**Interfaces:**
- Consumes: Existing layout IDs (`etEmail`, `etPassword`, `btnLogin`, `cardRoleKhachHang`, `cardRoleChuTro`, `cardRoleTho`, `tvMascotSpeech`, `layoutTechnicianSkills`, `layoutLandlord`, `tvSelectedCategoryBadge`, `etAddress`, `btnSubmitRequest`, `etQuotedPrice`, `tvFixBotAdvice`, `rvWarrantyHistory`, `layoutEmptyWarranties`, etc.) and Intent keys (`CreateRequestActivity.EXTRA_*`, `"job"`, `"distanceKm"`).
- Produces: 5 Espresso test suites compiling cleanly without requiring live network/Firebase auth calls.

- [ ] **Step 1: Viết `LoginActivityTest.java`**: Kiểm tra hiển thị logo/FixBot/form đăng nhập và thông báo lỗi validation khi bấm Đăng nhập với email rỗng/sai định dạng (offline, không gọi Firebase network).
- [ ] **Step 2: Viết `RegisterRoleActivityTest.java`**: Kiểm tra bấm lần lượt 3 thẻ vai trò (`cardRoleKhachHang`, `cardRoleChuTro`, `cardRoleTho`) cập nhật đúng `tvMascotSpeech` (khớp `FixBotFeedbackHelper.getRoleWelcomeSpeech(...)`) và ẩn/hiện `layoutTechnicianSkills` / `layoutLandlord`.
- [ ] **Step 3: Viết `CreateRequestActivityTest.java`**: Khởi chạy bằng Intent có `EXTRA_CATEGORY = CAT_DIEN`, `EXTRA_ADDRESS = "Nhà trọ A"`; kiểm tra hiển thị `tvSelectedCategoryBadge`, tự điền `etAddress` và báo lỗi validation khi submit mô tả trống (tránh trigger permission dialog bằng cách cấp/không trigger camera).
- [ ] **Step 4: Viết `JobDetailQuoteActivityTest.java`**: Khởi chạy bằng Intent kèm `YeuCauSuaChua` có `KetQuaChanDoanAi(180_000..300_000)`; gõ `220000` kiểm tra `tvFixBotAdvice` báo giá chuẩn khung AI, gõ `450000` kiểm tra `tvFixBotAdvice` đổi sang cảnh báo vượt >1.3x.
- [ ] **Step 5: Viết `WarrantyHistoryActivityTest.java`**: Kiểm tra hiển thị Toolbar tiêu đề Sổ bảo hành, banner offline và layout hợp lệ.
- [ ] **Step 6: Chạy kiểm tra biên dịch `./gradlew assembleDebugAndroidTest --console=plain`** và commit.

---

### Task 7: Kiểm Chứng Toàn Nhánh (Unit Tests + Debug APK + Release R8 APK + AndroidTest APK + Audit)
**Owner (Swarm):** `verifier` (Wave 4 — chạy sau khi Wave 1–3 đã merge vào `master`)  
**Files:** Read-only verification + `memory/progress-and-backlog.md` sync (sau verify).

- [ ] **Step 1: Chạy toàn bộ JVM Unit Tests**: `./gradlew testDebugUnitTest --console=plain` (tất cả suite cũ + 10 suite `ViewModel` mới phải 100% PASS).
- [ ] **Step 2: Chạy Build Debug APK**: `./gradlew assembleDebug --console=plain`.
- [ ] **Step 3: Chạy Build Release APK (R8 Minify + Shrink Resources)**: `./gradlew assembleRelease --console=plain` (xác nhận `app-release-unsigned.apk` được đóng gói thành công qua R8).
- [ ] **Step 4: Chạy Build Espresso Test APK**: `./gradlew assembleDebugAndroidTest --console=plain`.
- [ ] **Step 5: Code Audit**:
  - Không còn `MainActivity.java`, `activity_main.xml`, hay tham chiếu trong `AndroidManifest.xml`.
  - Không còn `FirebaseFirestore.getInstance()` hay `ExecutorService` trong bất kỳ lớp nào thuộc `com.fixnow.app.ui.{auth,customer,technician}`.
  - Không có lỗi R8 warning thiếu class quan trọng.
- [ ] **Step 6: Cập nhật `memory/progress-and-backlog.md`** đánh dấu hoàn tất Nhóm 3 và báo cáo kết quả cho người dùng.

---

## Self-Review Checklist
- **Spec coverage:** Đủ 100% 4 hạng mục của `2026-11-21-fixnow-group3-mvvm-release-design.md`: Repository ports + `@Keep` + `proguard-rules.pro` + xóa `MainActivity` (Task 1), 10 `ViewModel` + Unit Test (Task 2), Refactor Auth/Customer/Tech UI (Tasks 3–5), Espresso tests (Task 6), Verify R8 & full suites (Task 7).
- **Ownership safety:** Mỗi wave tách biệt hoàn toàn file giữa các worker; Wave 1 -> Wave 2 -> Wave 3 được merge tuần tự vào `master` trước khi wave sau phân nhánh.
- **Type consistency:** Tên 10 lớp `ViewModel`, phương thức public (`LiveData` getters & action methods), và các phương thức mới trong `RepairRepository`/`GeoTechnicianRepository`/`ReviewWarrantyRepository` thống nhất xuyên suốt các Task.
