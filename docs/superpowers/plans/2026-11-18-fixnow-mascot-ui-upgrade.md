# FixNow Full UX/UI & FixBot Mascot Upgrade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans (or coordinated `/swarm`) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Nâng cấp toàn diện UX/UI cho toàn bộ ứng dụng Android FixNow theo chuẩn Material Design 3 Expressive và tích hợp linh vật thương hiệu **FixBot** xuyên suốt từ Stitch MCP xuống toàn bộ 10 màn hình/dialog Android, đồng thời hoàn thiện các luồng còn thiếu (`CHU_TRO`, Camera/GPS thật, Live Map theo dõi thợ, Bottom Navigation & Top Bar).

**Architecture:** Chia thành 2 wave thực thi độc lập, không chồng chéo file: Wave 1 xây dựng đồng thời bộ thiết kế Stitch MCP (`docs/ui/`), hệ thống Theme/Drawables/FixBot Vectors (`res/values/`, `res/drawable/`, `res/menu/`), và nâng cấp tầng Data/Helper + Unit Tests (`AuthRepository`, `GeoTechnicianRepository`, `RepairRepository`, `FixBotFeedbackHelper`). Wave 2 nâng cấp đồng thời 3 cụm giao diện độc lập (`auth-ui`, `customer-ui`, `tech-warranty-ui`) bám sát các token và interface đã khóa ở Wave 1.

**Tech Stack:** Java 17, Android SDK 34 (minSdk 24), ViewBinding, Material Components 3 (`Theme.Material3.Light.NoActionBar`), `VectorDrawable`, `ObjectAnimator`, `ActivityResultContracts.TakePicture` + `FileProvider`, `osmdroid` 6.1.18, `geofire-android-common`, Firebase Auth & Cloud Firestore, Room Database, Stitch MCP, JUnit 4.

**Spec:** [docs/superpowers/specs/2026-11-18-fixnow-mascot-ui-upgrade-design.md](file:///c:/Documents/adr/Fixnow/docs/superpowers/specs/2026-11-18-fixnow-mascot-ui-upgrade-design.md)

---

## Global Constraints

- Package Name: `com.fixnow.app`, Java 17, ViewBinding (`com.fixnow.app.databinding.*`), không phá vỡ các model POJO Firestore (`NguoiDung`, `NhaTro`, `YeuCauSuaChua`, `BaoGia`, `BaoHanhDanhGia`, `KetQuaChanDoanAi`) hay Room schema.
- Toàn bộ linh vật và icon trong Android dùng `VectorDrawable` XML (không chèn ảnh PNG raster lớn, không dùng emoji thô trong UI).
- Khóa ứng dụng theo **Light Mode Material 3 Expressive** (`Theme.Material3.Light.NoActionBar`) trong cả `values/themes.xml` và `values-night/themes.xml`.
- Bảng màu chuẩn: `primary = #00378D`, `primary_container = #0A4DBA`, `secondary_container = #FB6D00`, `tertiary_container = #00897B`, `background = #F9F9FF`, `error = #BA1A1A`.
- Mỗi màn hình chỉ đặt tối đa 1 vị trí xuất hiện chính của FixBot và tối đa 1 huy hiệu ngữ cảnh nhỏ (24–32dp).
- Toàn bộ `ListenerRegistration` của Firestore phải được gỡ an toàn trong `onStop()`, và mọi `ObjectAnimator` phải hủy trong `onDestroy()` / `onStop()`.
- Không sử dụng `CALL_PHONE` (chỉ dùng `Intent.ACTION_DIAL` để mở bàn phím gọi).

## Review Focus

1. **Tài khoản `CHU_TRO` có `danhSachNhaTro` rỗng hoặc chưa có tọa độ (`viDo == 0`)**: Khi chủ trọ vào trang chủ hoặc thêm cơ sở trọ mới không nhập tọa độ GPS, hệ thống không được crash và phải fallback sang `LocationHelper` / địa chỉ đã nhập khi mở `CreateRequestActivity`.
   * *Test tương ứng*: `AuthRepositoryTest.testLandlordRoutesToCustomerHome` & `FixBotFeedbackHelperTest.testRoleWelcomeSpeechHandlesNullAndAllRoles` tại Task 3.
2. **Thợ nhập giá 0, chuỗi rỗng, hoặc vượt $>1.3\times$ trần giá AI (hoặc đơn không có `ChanDoanAi` / `estimatedMaxPrice == 0`)**: Thanh cố vấn FixBot trong `JobDetailQuoteActivity` không được chia cho 0 hoặc throw `NumberFormatException` khi người dùng gõ/xóa ô giá.
   * *Test tương ứng*: `FixBotFeedbackHelperTest.testEvaluateQuotePriceThresholdsAndZeroMax` tại Task 3.
3. **Từ chối quyền Camera / Location / Notification khi tạo đơn hoặc bật radar thợ**: Người dùng từ chối quyền Runtime phải nhận thông báo thân thiện, vẫn chọn được ảnh từ Thư viện và dùng được tọa độ mặc định mà không crash.
   * *Kiểm chứng*: Code review & compile check tại Task 5, Task 6, Task 7.
4. **Xoay màn hình hoặc Android khôi phục Fragment khi `CompleteAndReviewDialog` đang mở**: `YeuCauSuaChua` phải được lưu/đọc qua `Bundle` (`setArguments`/`getArguments`) thay vì chỉ giữ biến instance.
   * *Kiểm chứng*: Code review & verify tại Task 6 và Task 7.
5. **Trùng lặp đơn hàng khi truy vấn nhiều `GeoQueryBounds` trong bán kính 5 km**: Đơn nằm ở vùng giao thoa giữa 2 ô geohash chỉ được xuất hiện 1 lần và đúng chuyên môn + trạng thái `CHO_BAO_GIA`.
   * *Test tương ứng*: `GeoFireQueryTest.testFilterAndDeduplicateNearbyRequests` tại Task 3.

---

## Task Decomposition

### Task 1: Cập Nhật Stitch MCP Design System, 5 Màn Hình Có Linh Vật FixBot & Tài Liệu UI
**Owner (Swarm):** `stitch-designer` (isolated `docs/ui/` only)  
**Files:**
- Modify: `docs/ui/fixnow-stitch-design-system.md`
- Overwrite: `docs/ui/stitch-screens/screen1_customer_home_ai.html` & `docs/ui/stitch-screens/images/screen1_customer_home_ai.png`
- Overwrite: `docs/ui/stitch-screens/screen2_request_tracking_quotes.html` & `docs/ui/stitch-screens/images/screen2_request_tracking_quotes.png`
- Overwrite: `docs/ui/stitch-screens/screen3_technician_radar_quote.html` & `docs/ui/stitch-screens/images/screen3_technician_radar_quote.png`
- Overwrite: `docs/ui/stitch-screens/screen4_warranty_review.html` & `docs/ui/stitch-screens/images/screen4_warranty_review.png`
- Overwrite: `docs/ui/stitch-screens/screen5_auth_multi_role.html` & `docs/ui/stitch-screens/images/screen5_auth_multi_role.png`

**Interfaces:**
- Consumes: Stitch MCP Project `10231036374202726202`, Design System `assets/8845da236f11415a887c213236e56d2f`, 5 Screen IDs trong `docs/ui/fixnow-stitch-design-system.md`.
- Produces: Bộ 5 HTML/PNG mới có linh vật FixBot trên Stitch và local `docs/ui/stitch-screens/`, cùng bảng ánh xạ cập nhật trong `docs/ui/fixnow-stitch-design-system.md`.

- [ ] **Step 1: Đọc schema Stitch MCP tools (`update_design_system.json`, `edit_screens.json`, `get_screen.json`, `download_file.json`)**
- [ ] **Step 2: Gọi `update_design_system` cập nhật Design System `FixNow Vietnam` (`assets/8845da236f11415a887c213236e56d2f`)** với `headlineFont: BE_VIETNAM_PRO`, `bodyFont: BE_VIETNAM_PRO`, `roundness: ROUND_TWELVE`, `colorVariant: EXPRESSIVE`, `customColor: "#00378D"`, và mô tả nhân vật **FixBot** (robot kỹ sư mini mũ bảo hộ cam `#FB6D00`, thân xanh `#00378D`, mặt LED `#0B192C` biểu cảm theo ngữ cảnh) trong `designMd`.
- [ ] **Step 3: Gọi `edit_screens` nâng cấp 5 màn hình trên project `10231036374202726202` với FixBot:**
  - `5ffc0d2688f34c42a61093fd854984bc` (Screen 1): FixBot đeo kính quét AI ở góc Hero Banner & huy hiệu cạnh kết quả chẩn đoán AI.
  - `93dfcbdc65a4491f89243870767edffa` (Screen 2): FixBot phát sóng radar ở thanh chờ báo giá, huy hiệu FixBot cầm biển cảnh báo đỏ ở thẻ báo giá vượt 1.3x trần AI, và khung mini-map theo dõi thợ.
  - `c83c4905f5764d4783eb9ea584901d08` (Screen 3): FixBot radar trên banner phát hiện đơn và bong bóng tư vấn giá chuẩn khung AI cạnh ô nhập giá thợ.
  - `22c9ee9af7d54a6496010758497bfca9` (Screen 4): FixBot cầm khiên bảo chứng `#00897B` đóng dấu trên Chứng nhận bảo hành điện tử và lời cảm ơn đánh giá 5★.
  - `83c23a01fe8140fb8cffb1cf37ab939f` (Screen 5): FixBot vẫy cờ-lê thân thiện cạnh logo FixNow VN kèm bong bóng lời thoại hướng dẫn chọn 3 vai trò.
- [ ] **Step 4: Tải HTML & Screenshot PNG mới cho cả 5 màn hình bằng `get_screen` + `download_file`** vào `docs/ui/stitch-screens/`. (Nếu Stitch MCP timeout hoặc lỗi mạng ở một màn hình cụ thể, ghi chú rõ trong `docs/ui/fixnow-stitch-design-system.md` và cập nhật HTML cục bộ tương ứng).
- [ ] **Step 5: Cập nhật `docs/ui/fixnow-stitch-design-system.md`** với phần **Định nghĩa Linh Vật FixBot** và đối chiếu Feature Matrix mới.
- [ ] **Step 6: Commit**
  Run: `git add docs/ui/ && git commit -m "docs(ui): update Stitch design system and 5 screens with FixBot mascot"`

---

### Task 2: Nền Tảng Design System Android — Themes, Colors, Strings, Menu, Shapes & Bộ Vector Linh Vật FixBot
**Owner (Swarm):** `design-system` (Wave 1)  
**Files:**
- Modify: `app/src/main/res/values/themes.xml`
- Modify: `app/src/main/res/values-night/themes.xml`
- Modify: `app/src/main/res/values/colors.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/menu/menu_customer_bottom_nav.xml`
- Create (5 FixBot Mascot VectorDrawables):
  - `app/src/main/res/drawable/ic_mascot_fixbot_wave.xml`
  - `app/src/main/res/drawable/ic_mascot_fixbot_scan.xml`
  - `app/src/main/res/drawable/ic_mascot_fixbot_radar.xml`
  - `app/src/main/res/drawable/ic_mascot_fixbot_alert.xml`
  - `app/src/main/res/drawable/ic_mascot_fixbot_warranty.xml`
- Create (16 Vector Icons 24dp):
  - `app/src/main/res/drawable/ic_cat_dien.xml`
  - `app/src/main/res/drawable/ic_cat_nuoc.xml`
  - `app/src/main/res/drawable/ic_cat_dieu_hoa.xml`
  - `app/src/main/res/drawable/ic_cat_may_tinh.xml`
  - `app/src/main/res/drawable/ic_cat_gia_dung.xml`
  - `app/src/main/res/drawable/ic_camera_scan.xml`
  - `app/src/main/res/drawable/ic_gallery.xml`
  - `app/src/main/res/drawable/ic_location_pin.xml`
  - `app/src/main/res/drawable/ic_shield_check.xml`
  - `app/src/main/res/drawable/ic_phone_call.xml`
  - `app/src/main/res/drawable/ic_arrow_back.xml`
  - `app/src/main/res/drawable/ic_logout.xml`
  - `app/src/main/res/drawable/ic_apartment.xml`
  - `app/src/main/res/drawable/ic_star_filled.xml`
  - `app/src/main/res/drawable/ic_bolt.xml`
  - `app/src/main/res/drawable/ic_sparkles.xml`
- Create (9 Shape & Gradient Drawables):
  - `app/src/main/res/drawable/bg_hero_ai_gradient.xml`
  - `app/src/main/res/drawable/bg_dashed_upload.xml`
  - `app/src/main/res/drawable/bg_pill_primary_tonal.xml`
  - `app/src/main/res/drawable/bg_pill_success.xml`
  - `app/src/main/res/drawable/bg_pill_warning.xml`
  - `app/src/main/res/drawable/bg_pill_danger.xml`
  - `app/src/main/res/drawable/bg_stepper_circle_active.xml`
  - `app/src/main/res/drawable/bg_stepper_circle_inactive.xml`
  - `app/src/main/res/drawable/bg_mascot_bubble.xml`

**Interfaces:**
- Consumes: `app/src/main/res/values/colors.xml`, `docs/superpowers/specs/2026-11-18-fixnow-mascot-ui-upgrade-design.md` (§5.1, §5.3.1).
- Produces (exact resource names consumed by Tasks 4, 5, 6):
  - Styles in `themes.xml`: `Theme.Fixnow` (parent `Theme.Material3.Light.NoActionBar` with `colorPrimary`, `colorPrimaryContainer`, `colorSecondary`, `colorSecondaryContainer`, `colorTertiary`, `colorTertiaryContainer`, `colorSurface`, `android:colorBackground`, `colorError`, `android:statusBarColor`, `android:windowLightStatusBar = true`) plus `Widget.FixNow.Toolbar`, `Widget.FixNow.PrimaryButton`, `Widget.FixNow.SecondaryCtaButton`, `Widget.FixNow.TonalBadge`.
  - Menu `@menu/menu_customer_bottom_nav` with IDs: `nav_home`, `nav_active_order`, `nav_warranty`, `nav_logout`.
  - All 5 `@drawable/ic_mascot_fixbot_*`, 16 `@drawable/ic_*`, and 9 `@drawable/bg_*` listed above.
  - Extra color tokens in `colors.xml`: `mascot_visor_bg (#0B192C)`, `pill_warning_bg (#FFF3E0)`, `pill_warning_fg (#E65100)`, `pill_danger_bg (#FFEBEE)`, `pill_danger_fg (#BA1A1A)`, `pill_success_bg (#E8F5E9)`, `pill_success_fg (#00695C)`, `surface_dark_radar (#10203A)`.

- [ ] **Step 1: Cập nhật `colors.xml`, `themes.xml`, và `values-night/themes.xml`** (khóa Light Mode M3 Expressive và thêm các token pill + styles).
- [ ] **Step 2: Cập nhật `strings.xml`** bổ sung toàn bộ chuỗi tiếng Việt chuẩn cho FixBot, nút quay lại, Bottom Navigation, thẻ Chủ trọ, xin quyền và nhãn trạng thái.
- [ ] **Step 3: Tạo `res/menu/menu_customer_bottom_nav.xml`** với 4 mục (`nav_home`, `nav_active_order`, `nav_warranty`, `nav_logout`).
- [ ] **Step 4: Tạo 5 `VectorDrawable` của linh vật FixBot (`ic_mascot_fixbot_*.xml`)** kích thước `120dp x 112dp` (`viewportWidth="120"`, `viewportHeight="112"`) sắc nét, đúng bảng màu thương hiệu (`#FB6D00`, `#00378D`, `#0B192C`, `#F0F3FF`) và biểu cảm riêng cho từng trạng thái (`wave`, `scan`, `radar`, `alert`, `warranty`).
- [ ] **Step 5: Tạo 16 Vector Icons 24dp và 9 Shape/Gradient Drawables** trong `res/drawable/`.
- [ ] **Step 6: Chạy kiểm thử compile resources**
  Run: `powershell -Command "./gradlew compileDebugJavaWithJavac"`
  Expected: `BUILD SUCCESSFUL` (không lỗi XML resource linking).
- [ ] **Step 7: Commit**
  Run: `git add app/src/main/res/ && git commit -m "feat(ui): add FixBot mascot vectors, M3 Light theme, icons and shape drawables"`

---

### Task 3: Nâng Cấp Tầng Data, Điều Hướng `CHU_TRO`, GeoQueryBounds & FixBotFeedbackHelper (TDD)
**Owner (Swarm):** `data-core` (Wave 1)  
**Files:**
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/fixnow/app/data/repository/AuthRepository.java`
- Modify: `app/src/main/java/com/fixnow/app/data/repository/GeoTechnicianRepository.java`
- Modify: `app/src/main/java/com/fixnow/app/data/repository/RepairRepository.java`
- Create: `app/src/main/java/com/fixnow/app/utils/FixBotFeedbackHelper.java`
- Modify: `app/src/test/java/com/fixnow/app/data/repository/AuthRepositoryTest.java`
- Modify: `app/src/test/java/com/fixnow/app/utils/GeoFireQueryTest.java`
- Create: `app/src/test/java/com/fixnow/app/utils/FixBotFeedbackHelperTest.java`

**Interfaces:**
- Consumes: `Constants`, `NguoiDung`, `NhaTro`, `YeuCauSuaChua`, `BaoGia`, `CustomerMainActivity` (class reference).
- Produces:
  - `AuthRepository.resolveDestinationClass(Constants.ROLE_CHU_TRO)` returns `CustomerMainActivity.class`.
  - `AuthRepository.addLandlordProperty(String uid, NhaTro nhaTro, Callback<List<NhaTro>> callback)` updates `danhSachNhaTro` in Firestore `nguoi_dung/{uid}`.
  - `GeoTechnicianRepository.filterAndDeduplicateNearbyRequests(List<YeuCauSuaChua> rawRequests, double techLat, double techLng, double radiusKm, List<String> techSkills)` -> `List<YeuCauSuaChua>` (deduplicated by `maYeuCau`, status `CHO_BAO_GIA`, within `radiusKm`, matching skill, sorted nearest-first).
  - `GeoTechnicianRepository.getNearbyRequests(...)` queries Firestore using `GeoFireUtils.getGeoHashQueryBounds` + `Tasks.whenAllSuccess` and filters via `filterAndDeduplicateNearbyRequests(...)`.
  - `RepairRepository.acceptQuotation(...)` executes inside `firestore.runTransaction(...)` checking status == `STATUS_CHO_BAO_GIA`.
  - `FixBotFeedbackHelper`:
    - `public enum QuoteAdviceLevel { EMPTY, IN_AI_RANGE, SLIGHTLY_HIGH, OVER_PRICE_ALERT, NO_AI_REF }`
    - `public static class QuotePriceFeedback { public final QuoteAdviceLevel level; public final int overPercent; public final String message; }`
    - `public static QuotePriceFeedback evaluateQuotePrice(long proposedPrice, long aiMinPrice, long aiMaxPrice)`
    - `public static String getRoleWelcomeSpeech(String vaiTro)`
    - `public static ObjectAnimator startPulseAnimation(View view)`
    - `public static void stopPulseAnimation(ObjectAnimator animator, View view)`

- [ ] **Step 1: Viết/Cập nhật Unit Tests trước (TDD)**:
  - Trong `AuthRepositoryTest.java`: sửa `testRoleRoutingDestination()` khẳng định `Constants.ROLE_CHU_TRO` trả về `CustomerMainActivity.class`.
  - Tạo `FixBotFeedbackHelperTest.java`:
    - `testEvaluateQuotePriceThresholdsAndZeroMax()`: kiểm tra giá `<= 0` (`EMPTY`), giá trong khung `[180000, 300000]` (`IN_AI_RANGE`), giá `350000` (`SLIGHTLY_HIGH`), giá `390000` (đúng 1.3x -> `SLIGHTLY_HIGH`), giá `420000` (`OVER_PRICE_ALERT`, `overPercent == 40`), và trường hợp `aiMaxPrice == 0` (`NO_AI_REF`).
    - `testRoleWelcomeSpeechHandlesNullAndAllRoles()`: kiểm tra thông điệp khác nhau, không rỗng cho `KHACH_HANG`, `CHU_TRO`, `THO`, `null`.
  - Trong `GeoFireQueryTest.java`: thêm `testFilterAndDeduplicateNearbyRequests()` kiểm tra loại bỏ trùng `maYeuCau`, lọc bỏ đơn không phải `CHO_BAO_GIA`, lọc bán kính > 5km và lọc chuyên môn không khớp.
- [ ] **Step 2: Chạy test xác nhận fail**
  Run: `powershell -Command "./gradlew testDebugUnitTest --tests com.fixnow.app.utils.FixBotFeedbackHelperTest --tests com.fixnow.app.data.repository.AuthRepositoryTest --tests com.fixnow.app.utils.GeoFireQueryTest"`
  Expected: FAIL (class/method chưa tồn tại hoặc assertion fail).
- [ ] **Step 3: Cài đặt `FixBotFeedbackHelper.java`**, cập nhật `AndroidManifest.xml` (thêm `POST_NOTIFICATIONS`), `AuthRepository.java`, `GeoTechnicianRepository.java`, và `RepairRepository.java`.
- [ ] **Step 4: Chạy lại toàn bộ Unit Tests xác nhận pass**
  Run: `powershell -Command "./gradlew testDebugUnitTest"`
  Expected: `BUILD SUCCESSFUL` với 100% unit tests PASS.
- [ ] **Step 5: Commit**
  Run: `git add app/src/main/AndroidManifest.xml app/src/main/java/com/fixnow/app/data/repository/ app/src/main/java/com/fixnow/app/utils/FixBotFeedbackHelper.java app/src/test/ && git commit -m "feat(core): route CHU_TRO to CustomerMain, add GeoQueryBounds deduplication, Transaction accept and FixBotFeedbackHelper"`

---

### Task 4: Nâng Cấp Cụm Auth Đa Vai Trò Có FixBot (`LoginActivity` & `RegisterRoleActivity`)
**Owner (Swarm):** `auth-ui` (Wave 2 — chạy sau khi Task 2 & Task 3 merge)  
**Files:**
- Modify: `app/src/main/res/layout/activity_login.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/LoginActivity.java`
- Modify: `app/src/main/res/layout/activity_register_role.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/auth/RegisterRoleActivity.java`

**Interfaces:**
- Consumes:
  - Resources từ Task 2: `@drawable/ic_mascot_fixbot_wave`, `@drawable/bg_mascot_bubble`, `@drawable/bg_pill_primary_tonal`, `@drawable/ic_shield_check`, `@drawable/ic_arrow_back`, `@drawable/ic_apartment`, `@drawable/ic_bolt`.
  - `FixBotFeedbackHelper.getRoleWelcomeSpeech(String vaiTro)` từ Task 3.
  - `AuthRepository` (`loginWithEmail`, `registerUser`, `resolveDestinationClass`).
- Produces: Màn hình Đăng nhập và Đăng ký đa vai trò chuẩn Stitch Screen 5 có FixBot chào đón + 3 thẻ chọn vai trò tương tác + lời thoại FixBot tự đổi theo vai trò.

- [ ] **Step 1: Thiết kế lại `activity_login.xml` & `LoginActivity.java`**:
  - Header thương hiệu gồm `ImageView` hiển thị `ic_mascot_fixbot_wave` + logo `FixNow VN` + slogan + Segmented Pill chuyển tab `[Đăng nhập | Đăng ký mới]` (bấm `Đăng ký mới` mở `RegisterRoleActivity`).
  - Input Email/Mật khẩu bo góc 14dp, nút chính bo pill M3 (`#00378D`), footer bảo mật có icon `ic_shield_check`.
- [ ] **Step 2: Thiết kế lại `activity_register_role.xml` & `RegisterRoleActivity.java`**:
  - Thêm `MaterialToolbar` có nút Back (`ic_arrow_back`).
  - Cụm **FixBot Welcome Bubble** ở đầu trang (`ic_mascot_fixbot_wave` + `tvMascotSpeech` trong `bg_mascot_bubble`).
  - Thay `RadioGroup` ngang bằng **3 Thẻ Chọn Vai Trò (`cardRoleKhachHang`, `cardRoleChuTro`, `cardRoleTho`)** với icon vector, badge phân loại (*Cá nhân & Hộ GĐ*, *Căn hộ & Trọ*, *Đối tác Pro*) và đổi viền `#00378D` + nền tonal khi chọn.
  - Khi đổi vai trò, cập nhật `selectedRole`, ẩn/hiện phần kỹ năng Thợ (`chipGroupSkills`) hoặc nhà trọ Chủ trọ (`layoutLandlord`), đồng thời cập nhật `tvMascotSpeech` bằng `FixBotFeedbackHelper.getRoleWelcomeSpeech(selectedRole)`.
- [ ] **Step 3: Biên dịch kiểm tra**
  Run: `powershell -Command "./gradlew compileDebugJavaWithJavac"`
  Expected: `BUILD SUCCESSFUL`
- [ ] **Step 4: Commit**
  Run: `git add app/src/main/res/layout/activity_login.xml app/src/main/res/layout/activity_register_role.xml app/src/main/java/com/fixnow/app/ui/auth/ && git commit -m "feat(auth-ui): redesign Login and RegisterRole with FixBot mascot and selectable role cards"`

---

### Task 5: Nâng Cấp Luồng Khách Hàng & Chủ Nhà Trọ (`CustomerMain`, `CreateRequest`, `RequestTracking`, `BaoGiaAdapter`)
**Owner (Swarm):** `customer-ui` (Wave 2 — chạy song song với Task 4 & Task 6 sau khi Task 2 & Task 3 merge)  
**Files:**
- Modify: `app/src/main/res/layout/activity_customer_main.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CustomerMainActivity.java`
- Modify: `app/src/main/res/layout/activity_create_request.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CreateRequestActivity.java`
- Modify: `app/src/main/res/layout/activity_request_tracking.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/RequestTrackingActivity.java`
- Modify: `app/src/main/res/layout/item_bao_gia.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/adapter/BaoGiaAdapter.java`

**Interfaces:**
- Consumes:
  - Task 2 resources (`ic_mascot_fixbot_wave`, `scan`, `radar`, `alert`, `ic_cat_*`, `bg_hero_ai_gradient`, `bg_dashed_upload`, `bg_stepper_circle_*`, `menu_customer_bottom_nav`).
  - Task 3: `AuthRepository.addLandlordProperty(...)`, `RepairRepository.acceptQuotation(...)`, `FixBotFeedbackHelper.startPulseAnimation(...)` / `stopPulseAnimation(...)`.
  - `CompleteAndReviewDialog.newInstance(YeuCauSuaChua, OnReviewCompletedListener)`.
- Produces:
  - `CreateRequestActivity` chấp nhận optional Intent extras: `EXTRA_CATEGORY`, `EXTRA_ADDRESS`, `EXTRA_LAT`, `EXTRA_LNG`.
  - Toàn bộ luồng Khách hàng & Chủ nhà trọ hoàn thiện (Camera thật, GPS thật, Landlord property selector, Live-tracking map & Call button, BottomNav).

- [ ] **Step 1: Thiết kế lại `activity_customer_main.xml` & `CustomerMainActivity.java`**:
  - Top Bar chuẩn Stitch với chip địa chỉ (`ic_location_pin`), tên người dùng, avatar chữ cái đầu.
  - **Thẻ Quản Lý Khu Trọ (`cardLandlordProperties`)** hiển thị khi `ROLE_CHU_TRO`: có `ic_mascot_fixbot_wave`, `ChipGroup` chọn nhanh nhà trọ từ `danhSachNhaTro`, và nút `+ Thêm khu trọ` mở dialog lưu qua `AuthRepository.addLandlordProperty(...)`. Khu trọ được chọn cập nhật địa chỉ hiện tại và truyền sang `CreateRequestActivity` (`EXTRA_ADDRESS`, `EXTRA_LAT`, `EXTRA_LNG`).
  - **Hero Card AI Vision** dùng `bg_hero_ai_gradient`, `ic_mascot_fixbot_scan`, nút cam pill `Chụp ảnh chẩn đoán ngay`.
  - **5 Thẻ Danh Mục Pastel** dùng Vector Icon (`ic_cat_dien`, `ic_cat_nuoc`, `ic_cat_dieu_hoa`, `ic_cat_may_tinh`, `ic_cat_gia_dung`), loại bỏ emoji.
  - Bổ sung `Constants.STATUS_CHO_NGHIEM_THU` vào query `cardActiveRequest`, chuyển listener sang `onStart()`/`onStop()`.
  - Tích hợp `BottomNavigationView` (`menu_customer_bottom_nav`: Trang chủ, Đơn hiện tại, Bảo hành, Đăng xuất có dialog xác nhận).
- [ ] **Step 2: Thiết kế lại `activity_create_request.xml` & `CreateRequestActivity.java`**:
  - Thêm `MaterialToolbar` có nút Back.
  - Khung upload ảnh nét đứt (`bg_dashed_upload`) kèm `ic_mascot_fixbot_scan`. Khi AI đang chạy, bật `FixBotFeedbackHelper.startPulseAnimation` trên `ivMascotScan` cùng banner *"FixBot đang phân tích lỗi & đối chiếu bảng giá thị trường..."*, tắt animation ở callback / `onStop()`.
  - Gắn `ic_mascot_fixbot_alert` trong hộp `layoutSafetyAdvice`.
  - Xin quyền Runtime (`CAMERA` khi bấm Chụp ảnh; `ACCESS_FINE_LOCATION` + `POST_NOTIFICATIONS` khi API >= 33); sử dụng `ActivityResultContracts.TakePicture` + `FileProvider` (`getPackageName() + ".fileprovider"`) tạo ảnh thật từ Camera (nút `btnCapturePhoto`), và `GetContent` cho `btnPickGallery`.
  - Lấy GPS thực từ `LocationHelper` (hoặc từ extra nếu Chủ trọ chọn khu trọ có tọa độ), và lấy `hoTen` + `soDienThoai` thật từ `AuthRepository.getCurrentUserProfile()`.
- [ ] **Step 3: Thiết kế lại `activity_request_tracking.xml`, `item_bao_gia.xml`, `RequestTrackingActivity.java`, `BaoGiaAdapter.java`**:
  - Thêm `MaterialToolbar` Back + badge mã đơn.
  - Nâng cấp Stepper 4 bước dạng 4 node tròn + vạch nối; bổ sung thẻ tóm tắt sự cố & khung giá AI trên màn tracking.
  - Khung chờ báo giá dùng `ic_mascot_fixbot_radar` kèm `startPulseAnimation`.
  - `item_bao_gia.xml` & `BaoGiaAdapter.java`: avatar chữ cái đầu, tag *"Đề xuất tốt nhất"* cho báo giá hợp lệ rẻ/tốt đầu tiên, badge xanh *"✓ Chuẩn khung AI"* nếu `giaDeXuat <= aiMaxPrice`, và banner đỏ gắn `ic_mascot_fixbot_alert` nếu `isPriceHighAlert(...)`. (Giữ nguyên static methods `isPriceHighAlert`, `calculateOverPricePercent`, `applyAcceptedQuote` để pass 100% `BaoGiaPriceAlertTest`).
  - Khi đơn ở trạng thái `DA_CHOT` / `DANG_SUA`: hiển thị nút **Gọi thợ (`Intent.ACTION_DIAL`)** và **Bản đồ `osmdroid` Live-Tracking (`mapViewTracking`)** vẽ marker khách + marker thợ từ `viDoThoHienTai`, `kinhDoThoHienTai` (cùng lifecycle `onResume`/`onPause`).
  - Đăng ký/gỡ Firestore listeners trong `onStart()`/`onStop()` (gọi `RepairRepository.safeRemoveListener`) và dọn animator.
- [ ] **Step 4: Biên dịch kiểm tra**
  Run: `powershell -Command "./gradlew compileDebugJavaWithJavac"`
  Expected: `BUILD SUCCESSFUL`
- [ ] **Step 5: Commit**
  Run: `git add app/src/main/res/layout/activity_customer_main.xml app/src/main/res/layout/activity_create_request.xml app/src/main/res/layout/activity_request_tracking.xml app/src/main/res/layout/item_bao_gia.xml app/src/main/java/com/fixnow/app/ui/customer/CustomerMainActivity.java app/src/main/java/com/fixnow/app/ui/customer/CreateRequestActivity.java app/src/main/java/com/fixnow/app/ui/customer/RequestTrackingActivity.java app/src/main/java/com/fixnow/app/ui/adapter/BaoGiaAdapter.java && git commit -m "feat(customer-ui): complete Customer/Landlord UX, real Camera/GPS, FixBot AI/Radar and live tracking map"`

---

### Task 6: Nâng Cấp Luồng Thợ Sửa Chữa & Sổ Bảo Hành Điện Tử (`Technician` + `Warranty` + `CompleteAndReviewDialog`)
**Owner (Swarm):** `tech-warranty-ui` (Wave 2 — chạy song song với Task 4 & Task 5 sau khi Task 2 & Task 3 merge)  
**Files:**
- Modify: `app/src/main/res/layout/activity_technician_main.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/TechnicianMainActivity.java`
- Modify: `app/src/main/res/layout/item_nearby_job.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/NearbyJobAdapter.java`
- Modify: `app/src/main/res/layout/activity_job_detail_quote.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/JobDetailQuoteActivity.java`
- Modify: `app/src/main/res/layout/activity_active_job_progress.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/technician/ActiveJobProgressActivity.java`
- Modify: `app/src/main/res/layout/activity_warranty_history.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/WarrantyHistoryActivity.java`
- Modify: `app/src/main/res/layout/item_bao_hanh.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/adapter/WarrantyHistoryAdapter.java`
- Modify: `app/src/main/res/layout/dialog_complete_and_review.xml`
- Modify: `app/src/main/java/com/fixnow/app/ui/customer/CompleteAndReviewDialog.java`

**Interfaces:**
- Consumes:
  - Task 2 resources (`ic_mascot_fixbot_radar`, `scan`, `alert`, `warranty`, `ic_arrow_back`, `ic_logout`, `ic_phone_call`, `ic_shield_check`, `ic_star_filled`, `bg_pill_*`).
  - Task 3: `FixBotFeedbackHelper.evaluateQuotePrice(...)`, `startPulseAnimation(...)`, `stopPulseAnimation(...)`.
  - Keep exact public static signature `CompleteAndReviewDialog.newInstance(YeuCauSuaChua request, OnReviewCompletedListener listener)` so `RequestTrackingActivity` remains compatible.
- Produces: Màn hình Radar Thợ, Chi tiết báo giá có cố vấn FixBot realtime, Tiến độ thợ (gọi khách + chụp ảnh Camera thật), Sổ Bảo Hành chứng nhận số và BottomSheet nghiệm thu an toàn khi xoay màn hình.

- [ ] **Step 1: Nâng cấp `TechnicianMainActivity` + `activity_technician_main.xml` + `item_nearby_job.xml` + `NearbyJobAdapter.java`**:
  - Header thợ có avatar tròn chữ cái đầu, badge *"Đối tác xác thực"*, công tắc Trực tuyến pill xanh, nút Đăng xuất (`ic_logout`) có hộp thoại xác nhận.
  - Banner nổi màu tối (`surface_dark_radar`) trên bản đồ hiển thị số đơn radar 5 km quanh vị trí thợ; trạng thái trống dưới Bottom Card hiển thị `ic_mascot_fixbot_radar` có pulse animation.
  - Xin quyền GPS + `POST_NOTIFICATIONS` (Android 13+) an toàn, chuyển listener `activeJobListener` sang `onStart()`/`onStop()`.
  - `item_nearby_job.xml`: nâng cấp thẻ đơn gọn sắc nét, badge danh mục màu pastel tương ứng chuyên môn.
- [ ] **Step 2: Nâng cấp `JobDetailQuoteActivity` + `activity_job_detail_quote.xml`**:
  - Thêm `MaterialToolbar` nút Back, thẻ AI tham chiếu có `ic_mascot_fixbot_scan`.
  - Gắn `TextWatcher` vào `etQuotedPrice` gọi `FixBotFeedbackHelper.evaluateQuotePrice(...)`: cập nhật động khung Cố vấn FixBot (`ic_mascot_fixbot_scan` màu xanh khi trong khung AI, hoặc `ic_mascot_fixbot_alert` màu cam/đỏ khi vượt trần / vượt 1.3x AI).
  - Loại bỏ emoji trong 4 chip ETA (`10 phút`, `15 phút`, `25 phút`, `35 phút`), đổi nút CTA thành màu cam `#FB6D00` bo pill.
- [ ] **Step 3: Nâng cấp `ActiveJobProgressActivity` + `activity_active_job_progress.xml`**:
  - Thêm `MaterialToolbar` nút Back + nút gọi khách hàng (`Intent.ACTION_DIAL`).
  - Hỗ trợ chụp ảnh sau sửa trực tiếp từ Camera (`TakePicture` + `FileProvider`) kèm lựa chọn Thư viện, đặt `ic_mascot_fixbot_warranty` ở phần lập phiếu bảo hành điện tử.
- [ ] **Step 4: Nâng cấp `WarrantyHistoryActivity`, `WarrantyHistoryAdapter`, `CompleteAndReviewDialog` & XML tương ứng**:
  - `WarrantyHistoryActivity`: `MaterialToolbar` Back + banner xanh ngọc *"Đã lưu offline trong máy • Tra cứu không cần mạng"* + Empty state có `ic_mascot_fixbot_warranty`.
  - `item_bao_hanh.xml` & `WarrantyHistoryAdapter`: Thiết kế thẻ **Chứng Nhận Bảo Hành Số** viền `#00897B`, `ic_mascot_fixbot_warranty`, `LinearProgressIndicator` hiển thị tỷ lệ thời hạn bảo hành còn lại, và xử lý hết hạn / còn hạn rõ ràng.
  - `CompleteAndReviewDialog`: Lưu `YeuCauSuaChua` vào `Bundle` (`ARG_REQUEST`) trong `newInstance(...)` và đọc lại trong `onCreate` / `onViewCreated` (đảm bảo an toàn khi cấu hình thay đổi), gắn `ic_mascot_fixbot_warranty` ở tiêu đề dialog, bỏ emoji trong 4 chip đánh giá nhanh.
- [ ] **Step 5: Biên dịch kiểm tra**
  Run: `powershell -Command "./gradlew compileDebugJavaWithJavac"`
  Expected: `BUILD SUCCESSFUL`
- [ ] **Step 6: Commit**
  Run: `git add app/src/main/res/layout/activity_technician_main.xml app/src/main/res/layout/item_nearby_job.xml app/src/main/res/layout/activity_job_detail_quote.xml app/src/main/res/layout/activity_active_job_progress.xml app/src/main/res/layout/activity_warranty_history.xml app/src/main/res/layout/item_bao_hanh.xml app/src/main/res/layout/dialog_complete_and_review.xml app/src/main/java/com/fixnow/app/ui/technician/ app/src/main/java/com/fixnow/app/ui/customer/WarrantyHistoryActivity.java app/src/main/java/com/fixnow/app/ui/customer/CompleteAndReviewDialog.java app/src/main/java/com/fixnow/app/ui/adapter/WarrantyHistoryAdapter.java && git commit -m "feat(tech-warranty-ui): upgrade Technician flow, FixBot price advisor, Warranty certificate cards and Review dialog"`

---

### Task 7: Kiểm Chứng Tích Hợp Toàn Nhánh (Whole-Branch Verification)
**Owner (Swarm):** `verifier` (Wave 3 — chạy sau khi tất cả branch của Wave 1 & Wave 2 đã merge vào `master`)  
**Files:** Read-only inspection + build/test execution (không tự sửa code; báo lỗi về tác giả tương ứng nếu phát hiện lỗi).

- [ ] **Step 1: Chạy toàn bộ Unit Test trên `master`**
  Run: `powershell -Command "./gradlew testDebugUnitTest --console=plain"`
  Expected: `BUILD SUCCESSFUL`, 0 failures, 0 skipped assertions.
- [ ] **Step 2: Chạy build APK Debug hoàn chỉnh**
  Run: `powershell -Command "./gradlew assembleDebug --console=plain"`
  Expected: `BUILD SUCCESSFUL` (tất cả ViewBinding, VectorDrawable, Theme và Manifest hợp lệ).
- [ ] **Step 3: Kiểm tra Review Focus & Diff Audit**:
  - Xác nhận không còn `TODO`, không còn emoji thô trong layout XML mới, không có `CALL_PHONE`, `CompleteAndReviewDialog` dùng `Bundle`, các `ListenerRegistration` gỡ trong `onStop()`, và 5 màn hình Stitch HTML/PNG mới đã được lưu trong `docs/ui/stitch-screens/`.
- [ ] **Step 4: Báo cáo `[done]`** với tóm tắt diff, kết quả build/test thực tế và danh sách bất kỳ vấn đề nào cần sửa.

---

## Self-Review Checklist
- **Spec coverage:** Đã phủ 100% các mục trong Spec `2026-11-18-fixnow-mascot-ui-upgrade-design.md`: 5 biểu cảm FixBot (`Task 2`), Stitch MCP update (`Task 1`), M3 Light Theme & Vector Icons (`Task 2`), Auth & Role Cards (`Task 4`), Customer + Landlord `CHU_TRO` + Camera/GPS + Live Tracking (`Task 3`, `Task 5`), Technician Advisor + Warranty Certificate + Review Dialog Bundle (`Task 3`, `Task 6`), Verification (`Task 7`).
- **Ownership safety:** Wave 1 (`stitch-designer` $\rightarrow$ `docs/ui/`, `design-system` $\rightarrow$ `app/src/main/res/{values,values-night,menu,drawable}/`, `data-core` $\rightarrow$ `AndroidManifest.xml`, `data/repository/`, `utils/FixBotFeedbackHelper.java`, `src/test/`) hoàn toàn tách biệt file. Wave 2 (`auth-ui`, `customer-ui`, `tech-warranty-ui`) chạy trên branch/worktree sau khi Wave 1 merge, mỗi worker sở hữu tập layout XML và Java classes riêng biệt, 0 file trùng lặp.
- **Type consistency:** Các tên resource (`ic_mascot_fixbot_*`, `menu_customer_bottom_nav`, `bg_*`) và method signature (`FixBotFeedbackHelper.evaluateQuotePrice`, `getRoleWelcomeSpeech`, `startPulseAnimation`, `AuthRepository.addLandlordProperty`, `CompleteAndReviewDialog.newInstance`) khớp chính xác giữa các Task.
