# Google Sign-In & Role Onboarding Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bổ sung tính năng Đăng nhập / Đăng ký bằng Google (`CredentialManager` kèm dự phòng tự động `OAuthProvider("google.com")`) và chế độ Hoàn tất hồ sơ 3 vai trò trên `RegisterRoleActivity`.

**Architecture:** `GoogleSignInHelper` phụ trách giao tiếp Android `CredentialManager` (nếu có Web Client ID & tài khoản trên máy) và tự động rơi về `FirebaseAuth.startActivityForSignInWithProvider(OAuthProvider("google.com"))` khi máy ảo chưa đăng nhập Gmail hoặc chưa có `default_web_client_id`. `AuthRepository` kiểm tra `nguoi_dung/{uid}` sau khi xác thực Firebase để trả về `GoogleAuthOutcome` (vào thẳng trang chủ nếu đã có hồ sơ, hoặc mở `RegisterRoleActivity` chế độ Google Onboarding ẩn Email/Mật khẩu để chọn vai trò + nhập SĐT).

**Tech Stack:** Java 17, Android SDK 24–34, `androidx.credentials:credentials:1.3.0`, `androidx.credentials:credentials-play-services-auth:1.3.0`, `com.google.android.libraries.identity.googleid:googleid:1.1.1`, Firebase Auth (`GoogleAuthProvider`, `OAuthProvider`), Cloud Firestore, MVVM (`LiveData`/`ViewModel`), JUnit 4 & Espresso `3.7.0`.

**Spec:** `docs/superpowers/specs/2026-12-04-fixnow-google-signin-design.md`

## Global Constraints

- `minSdk = 24`, `compileSdk = 34`, `targetSdk = 34`, Java 17, không sửa `firestore.rules` và không thêm Composite Index mới.
- Mọi hồ sơ tạo mới trong `nguoi_dung/{uid}` phải thỏa điều kiện `firestore.rules`: `uid == auth.uid`, `hoTen` `1..100` ký tự, `email` hợp lệ `5..254` ký tự, `soDienThoai` `1..20` ký tự, `anhDaiDien` rỗng hoặc URL `http(s)` `<= 1000` ký tự, `trangThaiTrucTuyen == false` nếu không phải `THO`, `kyNang >= 1` nếu `THO`, `danhSachNhaTro >= 1` nếu `CHU_TRO`.
- Chạy Gradle luôn kèm `--no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`.

## Review Focus

1. Người dùng Google có tên hiển thị rỗng/null hoặc dài `> 100` ký tự, hoặc `photoUrl` không phải `http(s)` / dài `> 1000` ký tự -> tự cắt gọn `hoTen` an toàn và chuẩn hóa `anhDaiDien = ""` thay vì bị Firestore Rules từ chối `PERMISSION_DENIED`.
2. Người dùng bấm nút Google rồi bấm Hủy / vuốt đóng hộp thoại chọn tài khoản -> dừng trạng thái loading êm ái, không bật trình duyệt dự phòng và không hiện toast lỗi đỏ.
3. Người dùng xác thực Google thành công nhưng thoát ứng dụng trước khi hoàn tất chọn vai trò -> lần mở app kế tiếp `LoginViewModel.checkExistingSession()` phát hiện đã có `FirebaseUser` nhưng chưa có document `nguoi_dung/{uid}` nên tự điều hướng sang `RegisterRoleActivity` chế độ Google Onboarding thay vì kẹt ở màn đăng nhập.
4. Người dùng chọn vai trò `KHACH_HANG` hoặc `CHU_TRO` khi hoàn tất hồ sơ Google -> `trangThaiTrucTuyen` bắt buộc là `false` (vì `firestore.rules` chỉ cho phép `THO` đặt `true`), trong khi `THO` được đặt `true` và chuẩn hóa `kyNang`.
5. Người dùng ở màn Hoàn tất hồ sơ Google bấm nút Back trên toolbar / hệ thống hoặc bấm "Đăng nhập" -> tự gọi `signOut()` xóa phiên xác thực dở dang trước khi đóng màn hình.

---

### Task 1: Dependencies, R8 Rules & `AuthRepository` Google Auth Domain Logic

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts`
- Modify: `app/proguard-rules.pro`
- Modify: `app/src/main/keepRules/rules.keep`
- Modify: `app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java`
- Modify: `app/src/test/java/com/fixnow/app/data/repository/AuthRepositoryTest.java`

**Interfaces:**
- Produces in `AuthRepository`:
  - `public static final class PendingGoogleUser implements java.io.Serializable` (`uid`, `email`, `displayName`, `photoUrl` getters)
  - `public static final class GoogleAuthOutcome` (`@Nullable NguoiDung existingUser`, `@Nullable PendingGoogleUser pendingGoogleUser`, `boolean isExistingUser()`)
  - `public static String sanitizeAvatarUrl(@Nullable String rawUrl)`
  - `public static String sanitizeDisplayName(@Nullable String rawName)`
  - `public static boolean isValidPhone(@Nullable String rawPhone)` (`trimmed length 1..20`)
  - `@Nullable public PendingGoogleUser getPendingGoogleUser()`
  - `public void signInWithGoogleIdToken(String idToken, Callback<GoogleAuthOutcome> callback)`
  - `public void resolveAuthenticatedGoogleUser(Callback<GoogleAuthOutcome> callback)`
  - `public void completeGoogleRegistration(NguoiDung profile, Callback<NguoiDung> callback)`

- [ ] **Step 1: Write failing unit tests in `AuthRepositoryTest.java`**

Thêm các test kiểm tra `sanitizeAvatarUrl` (nhận `https://...`, loại `content://` hoặc chuỗi `> 1000` ký tự về `""`), `sanitizeDisplayName` (cắt `<= 100` ký tự, null về `""`), `isValidPhone` (từ chối rỗng hoặc `> 20` ký tự), và kiểm tra `completeGoogleRegistration` từ chối hồ sơ thiếu `soDienThoai` hoặc chưa có phiên đăng nhập (`currentUser == null`).

- [ ] **Step 2: Run unit test to verify it fails**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.fixnow.app.data.repository.AuthRepositoryTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL (chưa có các phương thức/lớp mới trong `AuthRepository`).

- [ ] **Step 3: Add Credential Manager dependencies, R8 rules, and implement `AuthRepository` methods**

1. Trong `gradle/libs.versions.toml` & `app/build.gradle.kts`: thêm `androidx.credentials:credentials:1.3.0`, `androidx.credentials:credentials-play-services-auth:1.3.0`, `com.google.android.libraries.identity.googleid:googleid:1.1.1`, và `buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")` đọc tùy chọn từ `local.properties`.
2. Trong `app/proguard-rules.pro` & `app/src/main/keepRules/rules.keep`: thêm `-keep class androidx.credentials.** { *; }`, `-keep class com.google.android.libraries.identity.googleid.** { *; }`, `-dontwarn androidx.credentials.**`, `-dontwarn com.google.android.libraries.identity.googleid.**`.
3. Trong `AuthRepository.java`:
   - Cài đặt `PendingGoogleUser`, `GoogleAuthOutcome`, `sanitizeAvatarUrl`, `sanitizeDisplayName`, `isValidPhone`.
   - `signInWithGoogleIdToken(idToken, callback)`: kiểm tra `idToken` không rỗng, tạo `GoogleAuthProvider.getCredential(idToken, null)`, gọi `auth.signInWithCredential(credential)` rồi chuyển vào `resolveAuthenticatedGoogleUser(callback)`.
   - `resolveAuthenticatedGoogleUser(callback)`: lấy `FirebaseUser` hiện tại; truy vấn `nguoi_dung/{uid}` — nếu `documentSnapshot.exists()` trả `GoogleAuthOutcome.existing(user)`, nếu chỉ là document chưa tồn tại (`!documentSnapshot.exists()`) trả `GoogleAuthOutcome.needsOnboarding(buildPendingGoogleUser(firebaseUser))`, nếu lỗi mạng thật thì trả `callback.onError(e)`.
   - `completeGoogleRegistration(profile, callback)`: lấy `FirebaseUser` hiện tại (`uid`, `email`, `photoUrl`), kiểm tra `isValidEmail(email)`, `isValidPhone(profile.getSoDienThoai())`, `isValidProfileForRegistration(profile)`, chuẩn hóa `hoTen` (`1..100`), `anhDaiDien` (`sanitizeAvatarUrl`), ép `trangThaiTrucTuyen = Constants.ROLE_THO.equals(profile.getVaiTro())`, `diemDanhGia = 0.0`, `soDonHoanThanh = 0`, `ngayTao = System.currentTimeMillis()`, và ghi `.set(profile)` vào `nguoi_dung/{uid}`.

- [ ] **Step 4: Run `AuthRepositoryTest` to verify it passes**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.fixnow.app.data.repository.AuthRepositoryTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS (`0 failures`).

- [ ] **Step 5: Commit Task 1**

```powershell
git add gradle/libs.versions.toml app/build.gradle.kts app/proguard-rules.pro app/src/main/keepRules/rules.keep app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java app/src/test/java/com/fixnow/app/data/repository/AuthRepositoryTest.java
git commit -m "feat(auth): add Credential Manager deps and AuthRepository Google auth methods"
```

---

### Task 2: `LoginViewModel` & `RegisterRoleViewModel` Google Sign-In & Onboarding State

**Files:**
- Modify: `app/src/main/java/com/fixnow/app/ui/viewmodel/LoginViewModel.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/viewmodel/RegisterRoleViewModel.java`
- Modify: `app/src/test/java/com/fixnow/app/ui/viewmodel/LoginViewModelTest.java`
- Modify: `app/src/test/java/com/fixnow/app/ui/viewmodel/RegisterRoleViewModelTest.java`

**Interfaces:**
- Consumes from Task 1: `AuthRepository.PendingGoogleUser`, `AuthRepository.GoogleAuthOutcome`, `signInWithGoogleIdToken`, `resolveAuthenticatedGoogleUser`, `completeGoogleRegistration`, `getPendingGoogleUser`, `signOut`.
- Produces in `LoginViewModel`:
  - `public LiveData<AuthRepository.PendingGoogleUser> getGoogleOnboardingEvent()`
  - `public void setExternalAuthLoading(boolean loading)`
  - `public void onGoogleSignInCancelled()`
  - `public void onGoogleSignInFailed(@Nullable String errorMessage)`
  - `public void loginWithGoogleIdToken(String idToken)`
  - `public void onGoogleProviderSignInCompleted()`
- Produces in `RegisterRoleViewModel`:
  - `public LiveData<Boolean> getIsGoogleOnboardingMode()`
  - `public void enableGoogleOnboardingMode(@Nullable String prefillName, @Nullable String prefillAvatarUrl)`
  - `public String getPrefillAvatarUrl()`
  - `public void cancelGoogleOnboarding()` (gọi `authRepository.signOut()`)
  - Cập nhật `register(...)`: khi `isGoogleOnboardingMode == true`, bỏ qua kiểm tra `email` & `password`, gán `anhDaiDien = prefillAvatarUrl`, `trangThaiTrucTuyen` chỉ bật `true` cho `ROLE_THO`, và gọi `authRepository.completeGoogleRegistration(profile, ...)`.

- [ ] **Step 1: Write failing ViewModel tests in `LoginViewModelTest.java` and `RegisterRoleViewModelTest.java`**

1. Trong `LoginViewModelTest`:
   - `loginWithGoogleIdToken` trả user đã tồn tại -> phát `loginSuccessUser` và toast `"Đăng nhập thành công!"`.
   - `loginWithGoogleIdToken` trả `needsOnboarding(pendingUser)` -> phát `googleOnboardingEvent` (không phát `loginSuccessUser`).
   - `checkExistingSession` khi `getCurrentUserProfile` báo chưa có hồ sơ nhưng `getPendingGoogleUser()` khác null -> tự phát `googleOnboardingEvent` (Review Focus #3).
   - `onGoogleSignInCancelled()` -> tắt `isLoading` và `toastMessage == null` (Review Focus #2).
2. Trong `RegisterRoleViewModelTest`:
   - Khi `enableGoogleOnboardingMode("Trần Minh", "https://lh3.googleusercontent.com/a/avatar")` bật lên, gọi `register("Trần Minh", "0909111222", "", "", ...)` thành công cho cả 3 vai trò mà không bắt lỗi thiếu email/password, giữ đúng `anhDaiDien` và `trangThaiTrucTuyen == false` cho `KHACH_HANG` / `CHU_TRO` (Review Focus #4).
   - `cancelGoogleOnboarding()` gọi `authRepository.signOut()` (Review Focus #5).

- [ ] **Step 2: Run ViewModel unit tests to verify they fail**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.fixnow.app.ui.viewmodel.LoginViewModelTest" --tests "com.fixnow.app.ui.viewmodel.RegisterRoleViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL.

- [ ] **Step 3: Implement `LoginViewModel` and `RegisterRoleViewModel` updates**

Cài đặt các phương thức và `LiveData` theo đúng mục Interfaces ở trên; đảm bảo `clearNavigationEvents()` trong `LoginViewModel` xóa cả `loginSuccessUser` lẫn `googleOnboardingEvent`.

- [ ] **Step 4: Run ViewModel unit tests to verify they pass**

Run: `.\gradlew.bat testDebugUnitTest --tests "com.fixnow.app.ui.viewmodel.LoginViewModelTest" --tests "com.fixnow.app.ui.viewmodel.RegisterRoleViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS (`0 failures`).

- [ ] **Step 5: Commit Task 2**

```powershell
git add app/src/main/java/com/fixnow/app/ui/viewmodel/LoginViewModel.java app/src/main/java/com/fixnow/app/ui/viewmodel/RegisterRoleViewModel.java app/src/test/java/com/fixnow/app/ui/viewmodel/LoginViewModelTest.java app/src/test/java/com/fixnow/app/ui/viewmodel/RegisterRoleViewModelTest.java
git commit -m "feat(viewmodel): support Google sign-in and 3-role Google onboarding flow"
```

---

### Task 3: `GoogleSignInHelper`, Auth UI Layouts, Activities & Espresso UI Tests

**Files:**
- Create: `app/src/main/java/com/fixnow/app/utils/GoogleSignInHelper.java`
- Create: `app/src/main/res/drawable/ic_google_logo.xml`
- Modify: `app/src/main/res/values/strings_tech_auth_ui.xml`
- Modify: `app/src/main/res/layout/activity_login.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/LoginActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/RegisterRoleActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/profile/ProfileActivity.java`
- Modify: `app/src/androidTest/java/com/fixnow/app/ui/LoginActivityTest.java`
- Modify: `app/src/androidTest/java/com/fixnow/app/ui/RegisterRoleActivityTest.java`

**Interfaces:**
- Consumes from Tasks 1 & 2: `AuthRepository.PendingGoogleUser`, `LoginViewModel` Google methods, `RegisterRoleViewModel` Google onboarding methods.
- Produces:
  - `RegisterRoleActivity.EXTRA_GOOGLE_ONBOARDING = "extra_google_onboarding"`, `EXTRA_GOOGLE_NAME = "extra_google_name"`, `EXTRA_GOOGLE_EMAIL = "extra_google_email"`, `EXTRA_GOOGLE_PHOTO_URL = "extra_google_photo_url"`.
  - `GoogleSignInHelper.launchGoogleSignIn(Activity activity, Listener listener)` & `GoogleSignInHelper.clearCredentialState(Context context)`:
    - Tự tra `default_web_client_id` qua `activity.getResources().getIdentifier("default_web_client_id", "string", activity.getPackageName())` (hoặc `BuildConfig.GOOGLE_WEB_CLIENT_ID`).
    - Nếu có Web Client ID: gọi `CredentialManager.getCredentialAsync(...)` với `GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(false).setServerClientId(webClientId).setAutoSelectEnabled(false).build()`.
    - Nếu nhận `GetCredentialCancellationException` -> gọi `listener.onCancelled()`.
    - Nếu chưa có Web Client ID hoặc nhận `NoCredentialException` / `GetCredentialProviderConfigurationException` -> tự động gọi `FirebaseAuth.getInstance().startActivityForSignInWithProvider(activity, OAuthProvider.newBuilder("google.com").addCustomParameter("prompt", "select_account").build())` -> thành công gọi `listener.onProviderAuthenticated()`, hủy bởi người dùng gọi `listener.onCancelled()`, lỗi khác gọi `listener.onError(...)`.

- [ ] **Step 1: Write failing Espresso tests in `LoginActivityTest.java` and `RegisterRoleActivityTest.java`**

1. Trong `LoginActivityTest`: thêm kiểm tra `R.id.btnGoogleSignIn` hiển thị với nhãn `R.string.btn_google_sign_in`.
2. Trong `RegisterRoleActivityTest`: thêm test `googleOnboardingExtra_hidesEmailPasswordAndPrefillsFullName`: khởi chạy `RegisterRoleActivity` với `EXTRA_GOOGLE_ONBOARDING = true` và `EXTRA_GOOGLE_NAME = "Minh Google"`, xác minh `tilEmail` & `tilPassword` đều `Visibility.GONE`, `etFullName` có sẵn chuỗi `"Minh Google"`, và `btnRegister` hiển thị nhãn `R.string.btn_complete_google_profile`.

- [ ] **Step 2: Run `compileDebugAndroidTestJavaWithJavac` to verify it fails before UI changes**

Run: `.\gradlew.bat compileDebugAndroidTestJavaWithJavac --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL (chưa có `R.id.btnGoogleSignIn`, `EXTRA_GOOGLE_ONBOARDING`, `R.string.btn_complete_google_profile`).

- [ ] **Step 3: Implement `GoogleSignInHelper`, vector logo, layouts, and Activity wiring**

1. Tạo `ic_google_logo.xml` (VectorDrawable 4 màu chuẩn thương hiệu Google `G` 24dp).
2. Thêm chuỗi Tiếng Việt trong `strings_tech_auth_ui.xml`: `auth_or_divider` (`"Hoặc"`), `btn_google_sign_in` (`"Tiếp tục với Google"`), `toolbar_google_onboarding_title` (`"Hoàn tất hồ sơ"`), `btn_complete_google_profile` (`"Hoàn tất & Bắt đầu"`), `google_onboarding_subtitle` (`"Chọn vai trò và nhập số điện thoại để hoàn tất tài khoản Google của bạn"`).
3. Trong `activity_login.xml`: thêm dải phân cách `"Hoặc"` và `MaterialButton` Outlined `android:id="@+id/btnGoogleSignIn"` có `app:icon="@drawable/ic_google_logo"` và `app:iconTint="@null"` ngay dưới khung `btnLogin`.
4. Trong `LoginActivity.java`: nối `btnGoogleSignIn` vào `GoogleSignInHelper.launchGoogleSignIn(...)`, khóa cả `btnLogin` và `btnGoogleSignIn` khi `isLoading`, lắng nghe `googleOnboardingEvent` mở `RegisterRoleActivity` kèm các extra Google.
5. Trong `RegisterRoleActivity.java`: đọc `EXTRA_GOOGLE_ONBOARDING`; nếu `true` thì bật `viewModel.enableGoogleOnboardingMode(...)`, đổi tiêu đề toolbar & phụ đề & nhãn nút `btnRegister`, ẩn `tilEmail`, `tilPassword`, `layoutLoginLink`, điền sẵn `etFullName`, và đăng ký `OnBackPressedCallback` + nút Back toolbar gọi `viewModel.cancelGoogleOnboarding()` trước khi quay lại `LoginActivity`.
6. Trong `ProfileActivity.java`: khi người dùng bấm xác nhận Đăng xuất, gọi thêm `GoogleSignInHelper.clearCredentialState(this)` cùng với `AuthRepository.getInstance().signOut()`.

- [ ] **Step 4: Run full Unit Tests, Release R8 Build, and Connected Espresso UI Tests**

Run: `.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease connectedDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: `BUILD SUCCESSFUL`, 100% unit tests PASS, `18/18` Espresso tests PASS trên `Pixel_4a(AVD) - 17`, `app-release.apk` đóng gói thành công.

- [ ] **Step 5: Update `memory/progress-and-backlog.md`, install fresh APK on emulator, and commit Task 3**

```powershell
git add -A
git commit -m "feat(auth): add Google Sign-In button, CredentialManager + OAuth fallback, and role onboarding"
```
