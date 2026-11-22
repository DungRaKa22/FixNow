# FixNow Group 2 — Part 3 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the 4 independent Part 3 everyday workflows for FixNow Android: Forgot Password, Profile & Avatar Management across all 3 roles, Technician Completed Job History & Earnings Dashboard, and Warranty Card Call/Re-Request actions with `soDienThoaiTho` + Room `MIGRATION_1_2` + `firestore.rules` sync.

**Architecture:** All new screens follow FixNow's existing Java 17 MVVM (`ViewModel` + `LiveData` with constructor-injected repositories/executors for JVM testing), ViewBinding, Material 3 Expressive Light Theme (`Theme.Fixnow`), Cloudinary Unsigned upload (`MediaCompressor` + `CloudinaryUploader`), and Firebase Spark zero-cost constraints (client-side descending sort for technician warranty history so 0 new Firestore Composite Indexes are needed). Any edit to `firestore.rules` MUST be delegated to the `firestore-rules-author` subagent.

**Tech Stack:** Android SDK 24–34, Java 17, Gradle Kotlin DSL, ViewBinding, Lifecycle ViewModel/LiveData `2.8.7`, Room `2.6.1`, Glide `4.16.0`, Cloudinary Android `2.8.0`, Firebase Auth & Firestore (BOM `33.5.1`), JUnit 4 + `InstantTaskExecutorRule`, Espresso `3.6.1`.

**Spec:** [2026-11-22-fixnow-group2-part3-account-history-warranty-design.md](file:///c:/Documents/adr/Fixnow/docs/superpowers/specs/2026-11-22-fixnow-group2-part3-account-history-warranty-design.md)

## Global Constraints

- Gradle command on this Windows workstation MUST pin Android Studio JBR: `./gradlew <tasks> --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain` (the shell's default RedHat JRE lacks `jlink.exe`).
- Light Mode M3 Expressive (`Theme.Fixnow`) only; use 24dp `VectorDrawable` icons (`ic_phone_call`, `bg_hero_ai_gradient`, `ic_mascot_fixbot_warranty`, etc.) — no raw emoji in UI labels.
- `firestore.rules` self-update rules on `nguoi_dung/{uid}` require `hoTen` (1..100), `soDienThoai` (1..20), `gioiThieu` (<= 1000), `kyNang.size() >= 1` for `THO`, `danhSachNhaTro.size() >= 1` for `CHU_TRO`, and strictly forbid modifying immutable keys (`uid`, `email`, `vaiTro`, `diemDanhGia`, `soDonHoanThanh`, `ngayTao`).
- `firestore.rules` edits MUST be authored via the `firestore-rules-author` subagent, repo-only (no `firebase deploy` CLI command; manual Firebase Console Publish gate noted for the user).
- Zero new Firestore Composite Indexes; `FixNowDatabase` upgrades `version = 1` → `version = 2` with `MIGRATION_1_2` (`ALTER TABLE bao_hanh_danh_gia ADD COLUMN soDienThoaiTho TEXT`).
- All 21 existing unit test suites (81 tests) and 5 existing Espresso test suites MUST keep compiling and passing.

## Review Focus

1. **Malformed/blank email or rapid double-click on Forgot Password (`LoginViewModel`)** — sets `resetEmailError`, sends 0 Firebase reset calls, and ignores concurrent clicks while `isResettingPassword == true`. *(Pinned in Task 1)*
2. **Role-minimum guardrails in Profile Edit (`ProfileViewModel` / `AuthRepository`)** — `CHU_TRO` cannot delete the last `NhaTro`; `THO` cannot save with 0 skills; `updateUserProfile` never includes `kyNang` for non-`THO` or `danhSachNhaTro` for non-`CHU_TRO` or immutable fields. *(Pinned in Task 2)*
3. **Cross-year same-month records & empty history (`TechnicianHistoryViewModel.computeSummary`)** — a record from November of the *previous* year is excluded from `FILTER_THIS_MONTH`; an empty list returns `0` revenue, `0` jobs, `0.0` average rating (no `NaN`). *(Pinned in Task 3)*
4. **Legacy `BaoHanhDanhGia` with null/empty `soDienThoaiTho`, `tenTho`, or `tomTatSuCo`** — `btnCallWarrantyTech` is hidden, `buildWarrantyReRequestDescription` produces clean Vietnamese text without `"null"`, and `MIGRATION_1_2` keeps existing Room rows intact. *(Pinned in Task 4)*
5. **Screen rotation on `CreateRequestActivity` after launching with `EXTRA_PREFILL_DESCRIPTION`** — `EXTRA_PREFILL_DESCRIPTION` populates `etDescription` only on initial launch (`savedInstanceState == null`), never clobbering user edits on recreation. *(Pinned in Task 4)*

---

## File Structure

- **Task 1 (Forgot Password)**: `AuthRepository.java`, `LoginViewModel.java`, `LoginActivity.java`, `activity_login.xml`, `strings.xml`, `LoginViewModelTest.java`, `LoginActivityTest.java`.
- **Task 2 (Profile & Avatar)**: `AuthRepository.java`, `ProfileViewModel.java` (new), `ProfileActivity.java` (new), `activity_profile.xml` (new), `ic_edit.xml` (new), `ic_delete.xml` (new), `activity_customer_main.xml`, `CustomerMainActivity.java`, `activity_technician_main.xml`, `TechnicianMainActivity.java`, `AndroidManifest.xml`, `strings.xml`, `AuthRepositoryTest.java`, `ProfileViewModelTest.java` (new), `ProfileActivityTest.java` (new).
- **Task 3 (Technician History & Earnings)**: `ReviewWarrantyRepository.java`, `TechnicianHistoryViewModel.java` (new), `TechnicianHistoryAdapter.java` (new), `TechnicianHistoryActivity.java` (new), `activity_technician_history.xml` (new), `item_technician_history.xml` (new), `ic_history.xml` (new), `activity_technician_main.xml`, `TechnicianMainActivity.java`, `AndroidManifest.xml`, `strings.xml`, `TechnicianHistoryViewModelTest.java` (new), `TechnicianHistoryActivityTest.java` (new).
- **Task 4 (Warranty Actions, Room v2 & Rules)**: `BaoHanhDanhGia.java`, `FixNowDatabase.java`, `ReviewWarrantyRepository.java`, `item_bao_hanh.xml`, `WarrantyHistoryAdapter.java`, `WarrantyHistoryActivity.java`, `CreateRequestActivity.java`, `strings.xml`, `firestore.rules` (via `firestore-rules-author`), `ReviewWarrantyTransactionTest.java`, `WarrantyHistoryActivityTest.java`.
- **Task 5 (Full Verification & Memory Sync)**: `memory/progress-and-backlog.md`.

---

### Task 1: Quên Mật Khẩu (`sendPasswordResetEmail`)

**Files:**
- Modify: `app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/viewmodel/LoginViewModel.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/LoginActivity.java`
- Modify: `app/src/main/res/layout/activity_login.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fixnow/app/ui/viewmodel/LoginViewModelTest.java`
- Test: `app/src/androidTest/java/com/fixnow/app/ui/LoginActivityTest.java`

**Interfaces:**
- Consumes: `AuthRepository.isValidEmail(String)` (existing).
- Produces:
  - `AuthRepository.sendPasswordResetEmail(String email, Callback<Void> callback)`
  - `LoginViewModel.sendPasswordReset(String rawEmail)`, `getIsResettingPassword()`, `getResetEmailError()`, `getResetEmailSent()`, `clearResetState()`.

- [ ] **Step 1: Write failing unit tests in `LoginViewModelTest.java`**

Extend `FakeAuthRepository` with `sendPasswordResetEmail(String email, Callback<Void> callback)` tracking `resetCalls`, `lastResetEmail`, `resetError`, `deferResetCallback`, and add 4 tests:
```java
@Test
public void sendPasswordReset_invalidOrBlankEmail_setsErrorAndDoesNotCallRepo() {
    FakeAuthRepository repo = new FakeAuthRepository();
    LoginViewModel vm = new LoginViewModel(repo);
    vm.sendPasswordReset("   ");
    assertEquals("Vui lòng nhập email hợp lệ", vm.getResetEmailError().getValue());
    assertEquals(0, repo.resetCalls);

    vm.sendPasswordReset("khong-hop-le");
    assertEquals("Vui lòng nhập email hợp lệ", vm.getResetEmailError().getValue());
    assertEquals(0, repo.resetCalls);
}

@Test
public void sendPasswordReset_validEmail_trimsAndEmitsSuccessAndPreventsDoubleSubmit() {
    FakeAuthRepository repo = new FakeAuthRepository();
    repo.deferResetCallback = true;
    LoginViewModel vm = new LoginViewModel(repo);

    vm.sendPasswordReset("  khach@fixnow.vn  ");
    vm.sendPasswordReset("khach@fixnow.vn");
    assertEquals(1, repo.resetCalls);
    assertEquals("khach@fixnow.vn", repo.lastResetEmail);
    assertEquals(Boolean.TRUE, vm.getIsResettingPassword().getValue());

    repo.pendingResetCallback.onSuccess(null);
    assertEquals(Boolean.FALSE, vm.getIsResettingPassword().getValue());
    assertEquals(Boolean.TRUE, vm.getResetEmailSent().getValue());
    assertEquals("Đã gửi email đặt lại mật khẩu. Vui lòng kiểm tra hộp thư!", vm.getToastMessage().getValue());
}

@Test
public void sendPasswordReset_repoError_clearsLoadingAndEmitsErrorToast() {
    FakeAuthRepository repo = new FakeAuthRepository();
    repo.resetError = new Exception("Email không tồn tại");
    LoginViewModel vm = new LoginViewModel(repo);

    vm.sendPasswordReset("unknown@fixnow.vn");
    assertEquals(Boolean.FALSE, vm.getIsResettingPassword().getValue());
    assertFalse(Boolean.TRUE.equals(vm.getResetEmailSent().getValue()));
    assertEquals("Email không tồn tại", vm.getToastMessage().getValue());
}
```

- [ ] **Step 2: Run unit test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.ui.viewmodel.LoginViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL to compile (`sendPasswordReset` / `sendPasswordResetEmail` not found).

- [ ] **Step 3: Implement `AuthRepository.sendPasswordResetEmail` and `LoginViewModel` reset flow**

- In `AuthRepository.java`: implement `public void sendPasswordResetEmail(String email, Callback<Void> callback)` validating `isValidEmail(trimmed)` (invoking `callback.onError(new IllegalArgumentException("Vui lòng nhập email hợp lệ"))` if invalid), then calling `auth.sendPasswordResetEmail(trimmed)` with success/failure listeners.
- In `LoginViewModel.java`: add `isResettingPassword` (`Boolean`, default `false`), `resetEmailError` (`String`), `resetEmailSent` (`Boolean`, default `false`), `sendPasswordReset(String rawEmail)`, and `clearResetState()`. Guard concurrent calls with `Boolean.TRUE.equals(isResettingPassword.getValue())`.

- [ ] **Step 4: Wire Forgot Password UI in `activity_login.xml`, `strings.xml`, `LoginActivity.java`, and update `LoginActivityTest.java`**

- In `strings.xml`: add `forgot_password_prompt`, `forgot_password_title`, `forgot_password_message`, `forgot_password_submit`, `forgot_password_cancel`.
- In `activity_login.xml`: add `TextView` `@+id/tvForgotPassword` (`layout_gravity="end"`, right below `tilPassword` and above the `btnLogin` `FrameLayout`).
- In `LoginActivity.java`: clicking `tvForgotPassword` calls `viewModel.clearResetState()` and opens a `MaterialAlertDialogBuilder` with an outlined `TextInputLayout` + `TextInputEditText` prefilled from `binding.etEmail`. Override the positive button click listener after `dialog.show()` so invalid email shows `resetEmailError` inline without dismissing the dialog; dismiss dialog when `resetEmailSent` becomes `true`, and dismiss in `onDestroy()` to prevent window leaks.
- In `LoginActivityTest.java`: add an Espresso test clicking `R.id.tvForgotPassword` and asserting the dialog title (`R.string.forgot_password_title`) is displayed.

- [ ] **Step 5: Run unit tests + compile AndroidTest**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.ui.viewmodel.LoginViewModelTest" assembleDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 6: Commit Task 1**

```bash
git add app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java app/src/main/java/com/fixnow/app/ui/viewmodel/LoginViewModel.java app/src/main/java/com/fixnow/app/ui/auth/LoginActivity.java app/src/main/res/layout/activity_login.xml app/src/main/res/values/strings.xml app/src/test/java/com/fixnow/app/ui/viewmodel/LoginViewModelTest.java app/src/androidTest/java/com/fixnow/app/ui/LoginActivityTest.java
git commit -m "feat(auth): add forgot password flow via Firebase reset email"
```

---

### Task 2: Quản Lý Hồ Sơ Cá Nhân & Ảnh Đại Diện (`ProfileActivity` + `ProfileViewModel`)

**Files:**
- Modify: `app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java`
- Create: `app/src/main/java/com/fixnow/app/ui/viewmodel/ProfileViewModel.java`
- Create: `app/src/main/java/com/fixnow/app/ui/profile/ProfileActivity.java`
- Create: `app/src/main/res/layout/activity_profile.xml`
- Create: `app/src/main/res/drawable/ic_edit.xml`
- Create: `app/src/main/res/drawable/ic_delete.xml`
- Modify: `app/src/main/res/layout/activity_customer_main.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CustomerMainActivity.java`
- Modify: `app/src/main/res/layout/activity_technician_main.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fixnow/app/data/repository/AuthRepositoryTest.java`
- Create Test: `app/src/test/java/com/fixnow/app/ui/viewmodel/ProfileViewModelTest.java`
- Create Test: `app/src/androidTest/java/com/fixnow/app/ui/ProfileActivityTest.java`

**Interfaces:**
- Consumes: `MediaCompressor.compressToTempFile(Context, Uri)`, `CloudinaryUploader.uploadFile(File, Callback)`, `AuthRepository.normalizeLandlordProperty(NhaTro)`, `AuthRepository.mergeLandlordProperty(List<NhaTro>, NhaTro)`.
- Produces:
  - `AuthRepository.buildProfileUpdateMap(String role, String hoTen, String soDienThoai, String gioiThieu, @Nullable String anhDaiDien, @Nullable List<String> kyNang, @Nullable List<NhaTro> danhSachNhaTro)` → `Map<String, Object>`
  - `AuthRepository.updateUserProfile(String uid, String role, String hoTen, String soDienThoai, String gioiThieu, @Nullable String anhDaiDien, @Nullable List<String> kyNang, @Nullable List<NhaTro> danhSachNhaTro, Callback<Void> callback)`
  - `AuthRepository.replaceLandlordProperty(List<NhaTro> existing, int index, NhaTro updated)` → `List<NhaTro>`
  - `AuthRepository.removeLandlordProperty(List<NhaTro> existing, int index)` → `@Nullable List<NhaTro>` (returns `null` when `existing.size() <= 1`)
  - `AuthRepository.normalizeSkillsForRole(List<String> skills)` → `List<String>`
  - `ProfileActivity` registered in `AndroidManifest.xml` (`RESULT_OK` on successful save).

- [ ] **Step 1: Write failing unit tests in `AuthRepositoryTest.java` and `ProfileViewModelTest.java`**

In `AuthRepositoryTest.java`, test `replaceLandlordProperty`, `removeLandlordProperty` (blocks removing last item by returning `null`), `normalizeSkillsForRole` (deduplicates and drops unknown codes), and `buildProfileUpdateMap` (verifies `KHACH_HANG` excludes `kyNang`/`danhSachNhaTro`, `THO` includes `kyNang` and excludes `danhSachNhaTro`, `CHU_TRO` includes `danhSachNhaTro` and excludes `kyNang`, and NO role ever includes `uid`/`email`/`vaiTro`/`diemDanhGia`/`soDonHoanThanh`/`ngayTao`).

In `ProfileViewModelTest.java`, use `InstantTaskExecutorRule` + `FakeAuthRepository` + fake `ImageFileCompressor` + fake `ImageUploader` + direct `Executor` to test:
1. `loadProfile_populatesAvatarPropertiesAndSkills`
2. `deleteProperty_whenOnlyOneLeft_emitsGuardMessageAndKeepsProperty` (`"Chủ trọ cần giữ ít nhất 1 cơ sở nhà trọ"`)
3. `saveProfile_technicianWithNoSkills_blocksSaveAndShowsMessage` (`"Thợ sửa chữa cần chọn ít nhất 1 chuyên môn"`)
4. `saveProfile_blankNameOrPhone_setsFieldErrorsAndSkipsRepo`
5. `uploadAvatar_compressesAndUploadsAndUpdatesAvatarUrl`
6. `saveProfile_validLandlordEdit_callsUpdateUserProfileAndEmitsSaveSuccess`

- [ ] **Step 2: Run unit tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.data.repository.AuthRepositoryTest" --tests "com.fixnow.app.ui.viewmodel.ProfileViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL to compile (`ProfileViewModel` and new `AuthRepository` methods do not exist).

- [ ] **Step 3: Implement `AuthRepository` profile helpers & update method, plus `ProfileViewModel`**

- In `AuthRepository.java`: implement `normalizeSkillsForRole`, `replaceLandlordProperty`, `removeLandlordProperty`, `buildProfileUpdateMap`, and `updateUserProfile(...)` calling `firestore.collection(Constants.COLLECTION_NGUOI_DUNG).document(uid).update(updates)`.
- Create `ProfileViewModel.java` with nested functional interfaces `ImageFileCompressor` and `ImageUploader` (defaulting to `MediaCompressor::compressToTempFile` and `CloudinaryUploader::uploadFile`, matching `ActiveJobProgressViewModel`), `Executor` defaulting to `Executors.newSingleThreadExecutor()`, `loadProfile()`, `uploadAvatar(Context, Uri)`, `addProperty(NhaTro)`, `editProperty(int, NhaTro)`, `deleteProperty(int)`, `setSelectedSkills(List<String>)`, `saveProfile(String hoTen, String soDienThoai, String gioiThieu)`, and clear-event methods.

- [ ] **Step 4: Run unit tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.data.repository.AuthRepositoryTest" --tests "com.fixnow.app.ui.viewmodel.ProfileViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS.

- [ ] **Step 5: Build `ProfileActivity`, `activity_profile.xml`, drawables, Home screen avatar wiring, and `ProfileActivityTest`**

- Create 24dp vector drawables `ic_edit.xml` and `ic_delete.xml` in `app/src/main/res/drawable/`.
- Create `activity_profile.xml` with `MaterialToolbar` (`toolbarProfile`), circular avatar card (`ivProfileAvatar` + `tvProfileAvatarInitial`), role pill (`tvProfileRoleBadge`), read-only email (`tvProfileEmail`), button `btnChangeAvatar` + `progressAvatarUpload`, fields `tilProfileName`/`etProfileName`, `tilProfilePhone`/`etProfilePhone`, `tilProfileBio`/`etProfileBio`, role-gated `cardProfileLandlord` (`layoutProfilePropertiesList` + `btnProfileAddProperty`), role-gated `cardProfileTechSkills` (`chipGroupProfileSkills` with 5 category chips), and `btnSaveProfile` + `progressSaveProfile`.
- Create `ProfileActivity.java` under `com.fixnow.app.ui.profile`, register in `AndroidManifest.xml`, handle `GetContent("image/*")` avatar picking, Landlord add/edit/delete dialogs, Technician skill chips, and return `setResult(RESULT_OK)` + `finish()` on `saveSuccess`.
- In `activity_customer_main.xml` (`cardUserAvatar`) and `activity_technician_main.xml` (`cardTechAvatar`): add `ImageView` (`ivUserAvatar` / `ivTechAvatar`, `visibility="gone"`). In `CustomerMainActivity.java` and `TechnicianMainActivity.java`: load `anhDaiDien` with `Glide.with(this).load(url).circleCrop().into(...)` when valid `http(s)` URL (else fallback to initials), and wire avatar click via `ActivityResultLauncher<Intent>` launching `ProfileActivity` that reloads `viewModel.loadUserProfile()` / `viewModel.loadTechnicianProfile()` on `RESULT_OK`.
- Create offline-safe `ProfileActivityTest.java` verifying toolbar title, basic form fields (`etProfileName`, `etProfilePhone`, `etProfileBio`), and `btnSaveProfile` are displayed without crashing when signed out.

- [ ] **Step 6: Verify unit tests + Espresso compilation**

Run: `./gradlew testDebugUnitTest assembleDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 7: Commit Task 2**

```bash
git add app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java app/src/main/java/com/fixnow/app/ui/viewmodel/ProfileViewModel.java app/src/main/java/com/fixnow/app/ui/profile/ProfileActivity.java app/src/main/res/layout/activity_profile.xml app/src/main/res/drawable/ic_edit.xml app/src/main/res/drawable/ic_delete.xml app/src/main/res/layout/activity_customer_main.xml app/src/main/java/com/fixnow/app/ui/customer/CustomerMainActivity.java app/src/main/res/layout/activity_technician_main.xml app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java app/src/main/AndroidManifest.xml app/src/main/res/values/strings.xml app/src/test/java/com/fixnow/app/data/repository/AuthRepositoryTest.java app/src/test/java/com/fixnow/app/ui/viewmodel/ProfileViewModelTest.java app/src/androidTest/java/com/fixnow/app/ui/ProfileActivityTest.java
git commit -m "feat(profile): add ProfileActivity with avatar upload, landlord properties, and technician skills"
```

---

### Task 3: Lịch Sử Đơn & Thống Kê Thu Nhập Thợ (`TechnicianHistoryActivity`)

**Files:**
- Modify: `app/src/main/java/com/fixnow/app/data/repository/ReviewWarrantyRepository.java`
- Create: `app/src/main/java/com/fixnow/app/ui/viewmodel/TechnicianHistoryViewModel.java`
- Create: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianHistoryAdapter.java`
- Create: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianHistoryActivity.java`
- Create: `app/src/main/res/layout/activity_technician_history.xml`
- Create: `app/src/main/res/layout/item_technician_history.xml`
- Create: `app/src/main/res/drawable/ic_history.xml`
- Modify: `app/src/main/res/layout/activity_technician_main.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Create Test: `app/src/test/java/com/fixnow/app/ui/viewmodel/TechnicianHistoryViewModelTest.java`
- Create Test: `app/src/androidTest/java/com/fixnow/app/ui/TechnicianHistoryActivityTest.java`

**Interfaces:**
- Consumes: `AuthRepository.getCurrentUserId()`, `RepairRepository.formatVnd(long)`, `NearbyJobAdapter.bindCategoryBadge(...)`.
- Produces:
  - `ReviewWarrantyRepository.fetchTechnicianCompletedJobs(String techId, Callback<List<BaoHanhDanhGia>> callback)` (queries `bao_hanh_danh_gia` with `.whereEqualTo("maTho", techId).get()`, sorts descending by `ngayHoanThanh` client-side).
  - `TechnicianHistoryViewModel.EarningsSummary` (`totalRevenue`, `monthlyRevenue`, `totalCompletedJobs`, `monthlyCompletedJobs`, `averageRating`, `displayedRecords`) and static `computeSummary(List<BaoHanhDanhGia> allRecords, String filter, long nowMillis)`.
  - `TechnicianHistoryActivity` registered in `AndroidManifest.xml`.

- [ ] **Step 1: Write failing unit tests in `TechnicianHistoryViewModelTest.java`**

Use `InstantTaskExecutorRule` + `FakeAuthRepository` + `FakeReviewWarrantyRepository` to test:
1. `computeSummary_emptyList_returnsZerosAndNoNaN` (`0L`, `0L`, `0`, `0`, `0.0`, empty list)
2. `computeSummary_allAndThisMonthFilters_excludesPreviousYearSameMonth` (construct timestamps in Nov 2026, Oct 2026, and Nov 2025; verify `FILTER_ALL` sums all 3 and `FILTER_THIS_MONTH` includes only Nov 2026)
3. `loadHistory_andSwitchFilter_recomputesSummaryWithoutExtraRepoCall`
4. `loadHistory_whenNotSignedInOrError_emitsErrorMessageAndEmptySummary`

- [ ] **Step 2: Run unit test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.ui.viewmodel.TechnicianHistoryViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL to compile (`TechnicianHistoryViewModel` / `fetchTechnicianCompletedJobs` not found).

- [ ] **Step 3: Implement `ReviewWarrantyRepository.fetchTechnicianCompletedJobs` and `TechnicianHistoryViewModel`**

- In `ReviewWarrantyRepository.java`: add `public void fetchTechnicianCompletedJobs(String techId, Callback<List<BaoHanhDanhGia>> callback)` querying `Constants.COLLECTION_BAO_HANH` where `maTho == techId`, sorting descending by `ngayHoanThanh` on the client, and posting results via `postToMain(...)`.
- Create `TechnicianHistoryViewModel.java` with `FILTER_ALL`, `FILTER_THIS_MONTH`, `EarningsSummary`, `computeSummary(...)` (using `Calendar` for same `YEAR` and `MONTH` comparison and rounding average rating to 1 decimal place), `loadHistory()`, `setFilter(String)`, and `LiveData` getters.

- [ ] **Step 4: Run unit tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.ui.viewmodel.TechnicianHistoryViewModelTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS.

- [ ] **Step 5: Build `TechnicianHistoryActivity`, `TechnicianHistoryAdapter`, layouts, `ic_history.xml`, `TechnicianMainActivity` entry point, and `TechnicianHistoryActivityTest`**

- Create `ic_history.xml` (24dp vector drawable).
- Create `activity_technician_history.xml` (`toolbarTechHistory`, hero earnings card using `@drawable/bg_hero_ai_gradient` + `@drawable/ic_mascot_fixbot_warranty` showing active revenue, secondary comparison figure, completed count, avg star rating; `ChipGroup` with `chipFilterAll` / `chipFilterThisMonth`; `ProgressBar`; `RecyclerView rvTechHistory`; `layoutEmptyTechHistory`).
- Create `item_technician_history.xml` and `TechnicianHistoryAdapter.java` displaying category badge, `#maHoSo`, `tomTatSuCo`, formatted `ngayHoanThanh`, `+giaCuoiCung`, star pill, warranty duration pill, and customer `nhanXet` (hidden when blank).
- Create `TechnicianHistoryActivity.java` and register it in `AndroidManifest.xml`.
- In `activity_technician_main.xml`: add `ImageButton` `@+id/btnTechHistory` (`ic_history`) next to `btnLogout` on the top bar; in `TechnicianMainActivity.java`: wire both `btnTechHistory` and `layoutTechInfo` to open `TechnicianHistoryActivity`.
- Create offline-safe `TechnicianHistoryActivityTest.java` verifying toolbar, summary hero card, filter chips (`chipFilterAll`, `chipFilterThisMonth`), and chip switching work without crashing when signed out.

- [ ] **Step 6: Verify unit tests + Espresso compilation**

Run: `./gradlew testDebugUnitTest assembleDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 7: Commit Task 3**

```bash
git add app/src/main/java/com/fixnow/app/data/repository/ReviewWarrantyRepository.java app/src/main/java/com/fixnow/app/ui/viewmodel/TechnicianHistoryViewModel.java app/src/main/java/com/fixnow/app/ui/technician/TechnicianHistoryAdapter.java app/src/main/java/com/fixnow/app/ui/technician/TechnicianHistoryActivity.java app/src/main/res/layout/activity_technician_history.xml app/src/main/res/layout/item_technician_history.xml app/src/main/res/drawable/ic_history.xml app/src/main/res/layout/activity_technician_main.xml app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java app/src/main/AndroidManifest.xml app/src/main/res/values/strings.xml app/src/test/java/com/fixnow/app/ui/viewmodel/TechnicianHistoryViewModelTest.java app/src/androidTest/java/com/fixnow/app/ui/TechnicianHistoryActivityTest.java
git commit -m "feat(technician): add TechnicianHistoryActivity with earnings stats and monthly filter"
```

---

### Task 4: Sổ Bảo Hành Mở Rộng (`soDienThoaiTho`, Room `MIGRATION_1_2`, Gọi Thợ, Bảo Hành Lại & `firestore.rules`)

**Files:**
- Modify: `app/src/main/java/com/fixnow/app/data/model/BaoHanhDanhGia.java`
- Modify: `app/src/main/java/com/fixnow/app/data/local/FixNowDatabase.java`
- Modify: `app/src/main/java/com/fixnow/app/data/repository/ReviewWarrantyRepository.java`
- Modify: `app/src/main/res/layout/item_bao_hanh.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/adapter/WarrantyHistoryAdapter.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/WarrantyHistoryActivity.java`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CreateRequestActivity.java`
- Modify: `app/src/main/res/values/strings.xml`
- Modify (via `firestore-rules-author` subagent ONLY): `firestore.rules`
- Test: `app/src/test/java/com/fixnow/app/data/repository/ReviewWarrantyTransactionTest.java`
- Test: `app/src/androidTest/java/com/fixnow/app/ui/CreateRequestActivityTest.java`
- Test: `app/src/androidTest/java/com/fixnow/app/ui/WarrantyHistoryActivityTest.java`

**Interfaces:**
- Consumes: `CreateRequestActivity.EXTRA_CATEGORY` (existing), `ReviewWarrantyRepository.isWarrantyValid(long, long)`.
- Produces:
  - `BaoHanhDanhGia.getSoDienThoaiTho()` / `setSoDienThoaiTho(String)` + backward-compatible 15-arg and 16-arg constructors.
  - `FixNowDatabase.MIGRATION_1_2` (Room `version = 2`).
  - `WarrantyHistoryAdapter.OnWarrantyActionListener` (`onCallTechnician`, `onRequestWarrantyAgain`) and static `buildWarrantyReRequestDescription(BaoHanhDanhGia item, boolean isWarrantyValid)`.
  - `CreateRequestActivity.EXTRA_PREFILL_DESCRIPTION = "extra_prefill_description"`.
  - Updated `firestore.rules` allowing optional nullable `soDienThoaiTho` (`0..20` chars) on `bao_hanh_danh_gia`.

- [ ] **Step 1: Write failing unit tests in `ReviewWarrantyTransactionTest.java`**

1. Extend `testBuildBaoHanhEntity` to assert `assertEquals("0908889999", baoHanh.getSoDienThoaiTho());` and test null phone defaults to `""`.
2. Add `testBuildWarrantyReRequestDescription_activeExpiredAndNullFields` asserting:
   - Active warranty includes `[Yêu cầu bảo hành #BH-REQ-1`, tech name, and issue summary.
   - Expired warranty includes `[Đặt sửa lại từ #BH-REQ-1` and issue summary.
   - Null `tenTho` / `tomTatSuCo` / `maHoSo` never produces `"null"` or throws NPE.
3. Add `testFixNowDatabaseMigration1To2Exists` asserting `FixNowDatabase.MIGRATION_1_2.startVersion == 1` and `endVersion == 2`.

- [ ] **Step 2: Run unit test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.data.repository.ReviewWarrantyTransactionTest" --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: FAIL to compile (`getSoDienThoaiTho`, `buildWarrantyReRequestDescription`, `MIGRATION_1_2` not found).

- [ ] **Step 3: Implement `BaoHanhDanhGia.soDienThoaiTho`, `FixNowDatabase.MIGRATION_1_2`, and `ReviewWarrantyRepository.buildBaoHanhEntity`**

- In `BaoHanhDanhGia.java`: add `private String soDienThoaiTho;` with getter/setter; keep 15-arg constructor chaining to a new 16-arg `@androidx.room.Ignore` constructor.
- In `FixNowDatabase.java`: bump `version = 2`, declare `public static final Migration MIGRATION_1_2` executing `ALTER TABLE bao_hanh_danh_gia ADD COLUMN soDienThoaiTho TEXT`, and chain `.addMigrations(MIGRATION_1_2)` before `.fallbackToDestructiveMigration()`.
- In `ReviewWarrantyRepository.buildBaoHanhEntity(...)`: pass `request.getSoDienThoaiTho() != null ? request.getSoDienThoaiTho().trim() : ""` into the 16-arg `BaoHanhDanhGia` constructor.

- [ ] **Step 4: Implement Warranty Card actions & `CreateRequestActivity.EXTRA_PREFILL_DESCRIPTION`**

- In `item_bao_hanh.xml`: add a horizontal action row at the bottom with `MaterialButton` `@+id/btnCallWarrantyTech` (icon `@drawable/ic_phone_call`, `"Gọi thợ"`) and `MaterialButton` `@+id/btnRequestWarranty` (`"Yêu cầu bảo hành lại"` / `"Đặt sửa lại"`).
- In `WarrantyHistoryAdapter.java`: add `OnWarrantyActionListener`, no-arg + listener constructors, static `buildWarrantyReRequestDescription(BaoHanhDanhGia, boolean)`, show `btnCallWarrantyTech` only when `soDienThoaiTho` is non-empty, style `btnRequestWarranty` for active vs expired state, and dispatch clicks.
- In `WarrantyHistoryActivity.java`: attach `OnWarrantyActionListener` opening `Intent.ACTION_DIAL` (with `ActivityNotFoundException` catch) for call and `CreateRequestActivity` with `EXTRA_CATEGORY` + `EXTRA_PREFILL_DESCRIPTION` for warranty re-request.
- In `CreateRequestActivity.java`: add `public static final String EXTRA_PREFILL_DESCRIPTION = "extra_prefill_description";`; in `readIntentExtras(boolean isFirstCreation)` apply `EXTRA_PREFILL_DESCRIPTION` to `binding.etDescription` ONLY when `savedInstanceState == null` so rotation never overwrites user edits.
- In `CreateRequestActivityTest.java`: add an Espresso test launching `CreateRequestActivity` with `EXTRA_PREFILL_DESCRIPTION` and verifying `etDescription` displays the prefilled text.

- [ ] **Step 5: Delegate `firestore.rules` update to `firestore-rules-author` subagent**

Invoke `firestore-rules-author` (NEVER edit `firestore.rules` directly in the main agent) to add optional nullable `'soDienThoaiTho'` (`isNullableString(data, 'soDienThoaiTho', 0, 20)`) to `isValidWarrantyRecord`'s `hasOnlyAllowedFields` in `firestore.rules` (leaving `hasRequiredFields` unchanged for backward compatibility with existing records). Verify `firestore.rules` diff afterward.

- [ ] **Step 6: Run unit tests + compile AndroidTest**

Run: `./gradlew testDebugUnitTest --tests "com.fixnow.app.data.repository.ReviewWarrantyTransactionTest" assembleDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: PASS (`BUILD SUCCESSFUL`).

- [ ] **Step 7: Commit Task 4**

```bash
git add app/src/main/java/com/fixnow/app/data/model/BaoHanhDanhGia.java app/src/main/java/com/fixnow/app/data/local/FixNowDatabase.java app/src/main/java/com/fixnow/app/data/repository/ReviewWarrantyRepository.java app/src/main/res/layout/item_bao_hanh.xml app/src/main/java/com/fixnow/app/ui/adapter/WarrantyHistoryAdapter.java app/src/main/java/com/fixnow/app/ui/customer/WarrantyHistoryActivity.java app/src/main/java/com/fixnow/app/ui/customer/CreateRequestActivity.java app/src/main/res/values/strings.xml firestore.rules app/src/test/java/com/fixnow/app/data/repository/ReviewWarrantyTransactionTest.java app/src/androidTest/java/com/fixnow/app/ui/CreateRequestActivityTest.java app/src/androidTest/java/com/fixnow/app/ui/WarrantyHistoryActivityTest.java
git commit -m "feat(warranty): add tech phone, Room v2 migration, call/re-request actions, and rules update"
```

---

### Task 5: Full Build, R8 Release Verification & Memory Docs Update

**Files:**
- Modify: `memory/progress-and-backlog.md`

- [ ] **Step 1: Run full verification suite**

Run: `./gradlew testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest --no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" --console=plain`
Expected: `BUILD SUCCESSFUL`; all unit test suites pass with `0 failures`, `0 errors`, `0 skipped`.

- [ ] **Step 2: Verify R8 mapping & artifacts**

Check `app/build/outputs/mapping/release/mapping.txt` to confirm `BaoHanhDanhGia` (including `soDienThoaiTho`) and all 6 `@Keep` POJOs are preserved un-obfuscated, and confirm `app-debug.apk`, `app-release-unsigned.apk`, and `app-debug-androidTest.apk` exist.

- [ ] **Step 3: Update `memory/progress-and-backlog.md` & commit**

Record completion of Group 1 local setup (`local.properties`, `firestore.rules`, `firestore.indexes.json`, `firebase.json`) and Group 2 — Part 3 (Forgot Password, Profile & Avatar, Technician History & Earnings, Warranty Call/Re-Request + Room v2), leaving Group 2 Parts 1/2/4 (Haptic/Sound, Video `ExoPlayer`, Live Tech Map Markers) clearly listed in Backlog along with the reminder to publish updated `firestore.rules` on Firebase Console before live testing.

```bash
git add memory/progress-and-backlog.md
git commit -m "docs(memory): record Group 2 Part 3 completion and latest verification results"
```
