# Tài Liệu Thiết Kế Nâng Cấp Toàn Diện UX/UI & Linh Vật FixBot (Design Document)

**Ngày lập**: 2026-11-18  
**Dự án**: FixNow Vietnam (Android App + Stitch Design System)  
**Trạng thái**: Chờ phê duyệt (Ready for Approval)  
**Quy mô (Size)**: Nâng cấp quy mô dự án (Full Project UX/UI & Brand Mascot Upgrade)

---

## 1. Mục Đích & Bối Cảnh (Intent & The Why)

Mã nguồn FixNow hiện đã hoàn thiện khung chức năng 5 Phase (Auth, AI Vision, Đấu thầu báo giá, Tracking ngầm, Bảo hành Room offline), nhưng trải nghiệm giao diện thực tế trên Android còn khoảng cách lớn so với bộ mẫu Stitch Material 3 Expressive:
1. `themes.xml` chưa áp dụng bảng màu thương hiệu khiến các thành phần Material 3 rơi về tím mặc định.
2. Giao diện đang dùng tạm emoji thô (`⚡`, `💧`, `📸`), icon hệ thống Android cũ và khung chữ nhật chưa bo góc, thiếu điểm nhấn nhận diện thương hiệu.
3. Trải nghiệm điều hướng (UX) còn đứt gãy ở một số điểm: các màn hình con thiếu thanh Top Bar quay lại, trang chủ thiếu Bottom Navigation, màn theo dõi đơn chưa có bản đồ thợ di chuyển trực tiếp, tạo đơn chưa chụp ảnh Camera thật/lấy GPS thật, và vai trò Chủ nhà trọ (`CHU_TRO`) bị trỏ vào `MainActivity` trống.

Đợt nâng cấp này giải quyết đồng thời hai mục tiêu: **đưa linh vật thương hiệu "Thợ Nhí FixBot" xuất hiện xuyên suốt ứng dụng** (từ bản thiết kế Stitch MCP tới từng màn hình Android) và **hoàn thiện toàn diện UX/UI** để ứng dụng đạt độ chỉn chu, sống động, có cá tính riêng khi sử dụng thực tế và trình diễn/bảo vệ đồ án.

---

## 2. Mục Tiêu, Phi Mục Tiêu & Chống Mục Tiêu (Goals, Non-Goals, Anti-Goals)

### 2.1. Mục Tiêu (Goals)
- **Xây dựng hệ thống linh vật "Thợ Nhí FixBot"** đồng bộ từ Stitch MCP xuống bộ `VectorDrawable` đa biểu cảm trên Android (5 trạng thái ngữ cảnh: Chào đón, Quét AI, Phát sóng Radar, Cảnh báo đội giá/an toàn, Bảo chứng bảo hành 5★).
- **Cập nhật Stitch MCP & Tài liệu UI**: Cập nhật Design System và chỉnh sửa 5 màn hình trên Stitch tích hợp linh vật FixBot, xuất lại bộ HTML + PNG lưu vào `docs/ui/stitch-screens/`.
- **Chuẩn hóa Material 3 Expressive Theme & Thư viện Drawable**: Áp dụng trọn vẹn bảng màu `#00378D` (Primary) – `#FB6D00` (Secondary) – `#00897B` (Tertiary), thay thế 100% emoji/icon hệ thống cũ bằng Vector Icons 24dp sắc nét, nền gradient, khung nét đứt và badge bo tròn pill.
- **Khép kín toàn bộ điểm khuyết UX trên toàn bộ 10 màn hình/dialog**:
  - Bổ sung Top App Bar có nút Back chuẩn M3 cho mọi màn hình con và Bottom Navigation cho trang chủ.
  - Hoàn thiện luồng Chủ nhà trọ (`CHU_TRO`) ngay trên trang chủ (chọn khu trọ & truyền địa chỉ sang màn tạo đơn).
  - Bổ sung bản đồ `osmdroid` hiển thị vị trí thợ di chuyển realtime và nút gọi điện trực tiếp trên `RequestTrackingActivity`.
  - Bổ sung phản hồi trực tiếp của FixBot khi thợ nhập giá báo (`JobDetailQuoteActivity`) và xin quyền Runtime GPS/Camera/Notification + chụp ảnh Camera thật qua `FileProvider` trên `CreateRequestActivity`.

### 2.2. Phi Mục Tiêu (Non-Goals)
- Không thay đổi cấu trúc schema Cloud Firestore (`nguoi_dung`, `yeu_cau_sua_chua`, `bao_gia`, `bao_hanh_danh_gia`) hay Room Database hiện có.
- Không thêm thư viện hoạt ảnh bên thứ ba nặng nề (như Lottie hay Rive cần tệp JSON ngoài) nếu `VectorDrawable` kết hợp Android `ObjectAnimator` / `ViewPropertyAnimator` đã đáp ứng mượt mà.
- Không xây dựng thêm cổng thanh toán trực tuyến hay hệ thống chat nhắn tin phức tạp ngoài phạm vi phiên bản 1.0.

### 2.3. Chống Mục Tiêu (Anti-Goals)
- **Không dùng ảnh raster mờ/nặng cho linh vật hoặc icon**: Linh vật và icon trong Android phải là `VectorDrawable` sắc nét ở mọi mật độ điểm ảnh, không làm phình kích thước APK.
- **Không phá vỡ logic nghiệp vụ & kiểm thử hiện có**: Toàn bộ bộ Unit Test hiện tại phải tiếp tục xanh (`PASS`), chỉ cập nhật test điều hướng `CHU_TRO` tương ứng với màn hình mới.
- **Không lạm dụng linh vật gây rối mắt**: Mỗi màn hình chỉ đặt **1 điểm xuất hiện chính (Hero/Empty/Banner)** và tối đa **1 huy hiệu ngữ cảnh nhỏ (24–32dp)** đi kèm lời thoại ngắn gọn, hữu ích.

---

## 3. Ràng Buộc Kỹ Thuật (Constraints)

1. **Tương thích ViewBinding & Java 17**: Mọi thay đổi ID trong `res/layout/*.xml` phải đồng bộ 100% với các lớp Activity, Dialog và Adapter sử dụng `databinding.*Binding`.
2. **Chế độ Sáng/Tối (Theme Consistency)**: Ứng dụng khóa hiển thị theo chuẩn **Light Mode Material 3 Expressive** (`Theme.Material3.Light.NoActionBar` trong cả `values/themes.xml` và `values-night/themes.xml`) để đảm bảo bảng màu nền trắng xanh `#F9F9FF` và các thẻ Pastel danh mục không bị đảo màu sai lệch trên thiết bị bật Dark Mode hệ thống. *(Đề xuất kỹ thuật / Builder's Call)*
3. **Stitch MCP Project**: Sử dụng đúng Project ID `10231036374202726202` và Design System `assets/8845da236f11415a887c213236e56d2f` đã lưu trong `docs/ui/fixnow-stitch-design-system.md`. Nếu dịch vụ Stitch MCP từ xa bị giới hạn kết nối/timeout ở một màn hình cụ thể, ghi chú rõ trong tài liệu UI và đảm bảo bản HTML cục bộ + Android XML vẫn hoàn thiện 100%. *(Đề xuất kỹ thuật / Builder's Call)*
4. **Hạ tầng 100% Zero-Cost**: Mọi tính năng bản đồ (`osmdroid`) và gọi điện (`Intent.ACTION_DIAL`) không phát sinh chi phí hay yêu cầu quyền nguy hiểm không cần thiết (`ACTION_DIAL` không cần quyền `CALL_PHONE`).

---

## 4. Các Phương Án Đã Cân Nhắc (Approaches)

### Phương án 1: "Thợ Nhí FixBot" (Robot Kỹ Sư Mũ Bảo Hộ Cam + Mặt LED AI) — ĐƯỢC NGƯỜI DÙNG CHỌN
- **Mô tả**: Linh vật robot kỹ sư mini thân bo tròn màu trắng – xanh `#00378D`, đội mũ bảo hộ kỹ sư màu cam cứu hộ `#FB6D00` đính tia chớp, đỉnh đầu có ăng-ten sóng radar, khuôn mặt là màn hình LED tối `#0B192C` hiển thị mắt biểu cảm đổi màu theo trạng thái (xanh dương chào đón, xanh cyan quét AI, cam radar, đỏ cảnh báo đội giá, xanh ngọc bảo hành 5★), tay cầm cờ-lê.
- **Ưu điểm**: Kết hợp trọn vẹn hai giá trị cốt lõi của FixNow (AI Vision chẩn đoán minh bạch + Đội ngũ thợ sửa chữa tận tâm); hình khối hình học rõ ràng giúp vẽ `VectorDrawable` XML cực kỳ sắc nét từ cỡ 24dp tới 140dp và mô tả nhất quán trên Stitch.
- **Đánh đổi**: Mang phong cách công nghệ hiện đại hơn thú cưng truyền thống.

### Phương án 2: "Ong Thợ Tia Chớp" (Ong Kỹ Thuật Chăm Chỉ) — Loại
- **Lý do loại**: Sắc vàng chủ đạo của ong dễ lệch khỏi cặp màu thương hiệu Xanh `#00378D` – Cam `#FB6D00`, ít gợi liên tưởng đến công nghệ AI Vision chẩn đoán sự cố.

### Phương án 3: "Cún Cứu Hộ Bolt" (Thú Cưng Kỹ Thuật Đội Mũ Bảo Hộ) — Loại
- **Lý do loại**: Giàu cảm xúc nhưng kém rõ nét khi thu nhỏ xuống huy hiệu 24–28dp trên thẻ báo giá và yếu tính biểu tượng AI/Radar.

---

## 5. Đặc Tả Chi Tiết Linh Vật, Giao Diện & Trải Nghiệm (Specifications)

### 5.1. Bộ 5 Biểu Cảm `VectorDrawable` Của Linh Vật FixBot *(Đề xuất kỹ thuật / Builder's Call)*
Tên nhân vật hiển thị trong lời thoại hướng dẫn: **FixBot** (hoặc **"Trợ lý FixBot"**).

| Tên file Drawable | Trạng thái / Biểu cảm | Đặc điểm thị giác | Vị trí xuất hiện trong App |
| :--- | :--- | :--- | :--- |
| `ic_mascot_fixbot_wave.xml` | **Chào đón & Hướng dẫn** | Mũ cam `#FB6D00`, mắt cười xanh sáng `#38BDF8`, tay vẫy cờ-lê | Header `LoginActivity`, `RegisterRoleActivity`, thẻ chọn nhà trọ `CHU_TRO` trên `CustomerMainActivity` |
| `ic_mascot_fixbot_scan.xml` | **Chẩn đoán Vision AI** | Đeo kính lúp radar `#22D3EE`, vòng quét nét đứt cam quanh ăng-ten | Hero Banner `CustomerMainActivity`, khung chụp ảnh & thẻ kết quả AI trên `CreateRequestActivity`, thẻ tham chiếu AI trên `JobDetailQuoteActivity` |
| `ic_mascot_fixbot_radar.xml` | **Phát sóng Radar 5km** | Ăng-ten tỏa 2 vòng sóng cam `#FB6D00`, mắt tập trung tìm kiếm | Khung chờ báo giá `RequestTrackingActivity` (kèm hiệu ứng pulse nhẹ), trạng thái quét/trống đơn `TechnicianMainActivity` |
| `ic_mascot_fixbot_alert.xml` | **Cảnh báo Giá & An toàn** | Chân mày nhíu cảnh giác, mắt đỏ nhạt `#F87171`, cầm biển tam giác `!` đỏ `#BA1A1A` | Hộp cảnh báo an toàn khẩn cấp (`CreateRequestActivity`), cảnh báo báo giá vượt $>1.3\times$ trần AI (`item_bao_gia.xml`, `JobDetailQuoteActivity`) |
| `ic_mascot_fixbot_warranty.xml`| **Bảo chứng Bảo hành 5★**| Mắt cười híp `^‿^` xanh ngọc `#34D399`, cầm huy hiệu khiên tick trắng `#00897B` | Thẻ chứng nhận `item_bao_hanh.xml`, Empty state & banner `WarrantyHistoryActivity`, header `CompleteAndReviewDialog`, `ActiveJobProgressActivity` |

### 5.2. Cập Nhật Thiết Kế Trên Stitch MCP
1. **Design System (`update_design_system`)**: Cập nhật `FixNow Vietnam` (`assets/8845da236f11415a887c213236e56d2f`) với font `BE_VIETNAM_PRO`, `ROUND_TWELVE`, `EXPRESSIVE`, bổ sung mô tả chi tiết nhân vật **FixBot** vào `designMd`.
2. **Chỉnh sửa 5 màn hình (`edit_screens`)** trong project `10231036374202726202`:
   - *Screen 1 (`5ffc0d2688f34c42a61093fd854984bc` - Customer Home & AI)*: Đưa FixBot đeo kính quét AI lên góc phải Hero Banner *FixNow Vision AI* và huy hiệu FixBot cạnh kết quả chẩn đoán giá.
   - *Screen 2 (`93dfcbdc65a4491f89243870767edffa` - Tracking & Quotes)*: Đưa FixBot phát sóng radar vào dải đếm ngược chờ báo giá và huy hiệu FixBot cầm biển cảnh báo đỏ ở báo giá vượt trần AI, kèm khung mini-map theo dõi thợ.
   - *Screen 3 (`c83c4905f5764d4783eb9ea584901d08` - Technician Radar & Quote)*: Đưa FixBot cổ vũ lên banner phát hiện đơn khẩn cấp và bong bóng gợi ý *"FixBot: Giá chuẩn khung AI - Tỷ lệ chốt 92%!"* ngay cạnh ô nhập giá của thợ.
   - *Screen 4 (`22c9ee9af7d54a6496010758497bfca9` - Warranty & Review)*: Đưa FixBot cầm khiên bảo chứng xanh `#00897B` đóng dấu lên Chứng nhận bảo hành điện tử & lời cảm ơn đánh giá 5 sao.
   - *Screen 5 (`83c23a01fe8140fb8cffb1cf37ab939f` - Multi-Role Auth)*: Đưa FixBot vẫy cờ-lê chào mừng trên cụm thương hiệu đầu trang cùng lời thoại hướng dẫn chọn 3 vai trò.
3. Tải lại mã HTML và ảnh chụp màn hình PNG mới của cả 5 màn hình lưu đè vào `docs/ui/stitch-screens/` và cập nhật `docs/ui/fixnow-stitch-design-system.md`.

### 5.3. Nâng Cấp Chi Tiết Từng Màn Hình & Luồng UX Trên Android

1. **Hệ thống Theme, Icon & Shape nền (`res/values/`, `res/drawable/`)**:
   - Cấu hình đầy đủ `colorPrimary`, `colorOnPrimary`, `colorPrimaryContainer`, `colorSecondary`, `colorSecondaryContainer`, `colorTertiary`, `colorTertiaryContainer`, `colorSurface`, `colorBackground`, `colorError`, `android:statusBarColor` trong `themes.xml` và `values-night/themes.xml`.
   - Tạo bộ Vector Icons 24dp đồng bộ: `ic_cat_dien`, `ic_cat_nuoc`, `ic_cat_dieu_hoa`, `ic_cat_may_tinh`, `ic_cat_gia_dung`, `ic_camera_scan`, `ic_gallery`, `ic_location_pin`, `ic_shield_check`, `ic_phone_call`, `ic_arrow_back`, `ic_logout`, `ic_apartment`, `ic_star_filled`, `ic_bolt`, `ic_Sparkles`.
   - Tạo bộ Shape Drawables: `bg_hero_ai_gradient.xml` (gradient xanh `#00378D` $\rightarrow$ `#0A4DBA` bo góc 24dp), `bg_dashed_upload.xml` (viền nét đứt bo góc 16dp), `bg_pill_primary_tonal.xml`, `bg_pill_success.xml`, `bg_pill_warning.xml`, `bg_pill_danger.xml`, `bg_stepper_circle_active.xml`, `bg_stepper_circle_inactive.xml`.

2. **Cụm Auth Đa Vai Trò (`LoginActivity` & `RegisterRoleActivity`)**: *(Đề xuất kỹ thuật / Builder's Call)*
   - Thiết kế lại Header thương hiệu nổi bật gồm **FixBot vẫy tay** (`ic_mascot_fixbot_wave`) + thẻ logo `FixNow VN` + thanh chuyển đổi giả lập Segmented Pill `[Đăng nhập | Đăng ký mới]` giúp chuyển qua lại mượt giữa 2 màn.
   - Trên `RegisterRoleActivity`: Thay `RadioGroup` ngang đơn điệu bằng **3 Thẻ Chọn Vai Trò (Selectable Role Cards)** chuẩn Stitch Screen 5 (*Khách hàng - Cá nhân & Hộ GĐ*, *Chủ nhà trọ - Căn hộ & Trọ*, *Thợ sửa chữa - Đối tác Pro*). Khi đổi vai trò, bong bóng lời thoại của FixBot tự động đổi câu chào phù hợp (*"FixBot giúp bạn tìm thợ uy tín trong 15 phút!"* / *"FixBot hỗ trợ quản lý bảo trì mọi phòng trọ của bạn!"* / *"Bật radar nhận việc quanh 5km không chiết khấu ẩn!"*). Giữ tương thích hoặc cập nhật sạch sẽ logic chọn vai trò trong `RegisterRoleActivity.java`.

3. **Trang Chủ Khách Hàng & Chủ Nhà Trọ (`CustomerMainActivity`)**: *(Đề xuất kỹ thuật / Builder's Call)*
   - **Hợp nhất vai trò `CHU_TRO`**: Cập nhật `AuthRepository.resolveDestinationClass(ROLE_CHU_TRO)` trỏ thẳng tới `CustomerMainActivity.class` (thay cho `MainActivity.class` trống) và cập nhật `AuthRepositoryTest`.
   - Khi tài khoản đăng nhập có `vaiTro == ROLE_CHU_TRO`, hiển thị **Thẻ Quản Lý Khu Trọ** ngay dưới Top Bar (kèm `ic_mascot_fixbot_wave`, danh sách `Chip` các nhà trọ từ `danhSachNhaTro` và nút `+ Thêm phòng/cơ sở` lưu nhanh vào Firestore); khu trọ đang chọn sẽ tự động cập nhật chip địa chỉ và truyền sang `CreateRequestActivity`.
   - **Top Bar chuẩn Stitch**: Chip vị trí bo tròn có icon ghim cam, lời chào người dùng.
   - **Hero Card AI Vision**: Nền gradient `bg_hero_ai_gradient`, huy hiệu *FIXNOW VISION AI*, hình **FixBot đeo kính quét AI** (`ic_mascot_fixbot_scan`) nổi bật bên phải, nút cam bo tròn pill *Chụp ảnh chẩn đoán ngay*.
   - **5 Thẻ Danh Mục Dịch Vụ**: Đổi sang icon Vector chuẩn trong ô tròn bo góc trên nền Pastel, bỏ hoàn toàn emoji.
   - **Banner Đơn Đang Xử Lý**: Bổ sung `Constants.STATUS_CHO_NGHIEM_THU` vào danh sách trạng thái lắng nghe để khách luôn thấy nút *"NGHIỆM THU & NHẬN BẢO HÀNH"* ngay trên trang chủ.
   - **Bottom Navigation Bar** cố định dưới đáy: `Trang chủ` | `Đơn hiện tại` (mở đơn active hoặc thông báo tạo đơn) | `Bảo hành` (`WarrantyHistoryActivity`) | `Đăng xuất` (có hộp thoại xác nhận).

4. **Tạo Yêu Cầu & Quét AI (`CreateRequestActivity`)**: *(Đề xuất kỹ thuật / Builder's Call)*
   - Bổ sung `MaterialToolbar` có nút Back, khung tải ảnh viền nét đứt `bg_dashed_upload` với hình `ic_mascot_fixbot_scan`.
   - Khi đang chờ AI phân tích: hiển thị khung trạng thái FixBot đang quét ảnh (hiệu ứng nhịp thở/pulse nhẹ trên mascot) kèm dòng chữ *"FixBot đang phân tích lỗi & đối chiếu bảng giá thị trường..."*.
   - Thẻ kết quả AI: gắn huy hiệu FixBot chuẩn giá hoặc `ic_mascot_fixbot_alert` ở hộp chỉ dẫn an toàn khẩn cấp.
   - **Nối dữ liệu thiết bị thật**:
     - Xin quyền Runtime (`CAMERA` khi bấm Chụp ảnh, `ACCESS_FINE_LOCATION` khi lấy vị trí, `POST_NOTIFICATIONS` trên Android 13+) với fallback thân thiện nếu từ chối.
     - Nút **Chụp ảnh** sử dụng `ActivityResultContracts.TakePicture()` kết hợp `FileProvider` (tạo file ảnh tạm trong `cacheDir`), còn nút **Thư viện** giữ `GetContent()`.
     - Tự động điền tọa độ thực từ `LocationHelper`, địa chỉ khu trọ (nếu truyền từ `CHU_TRO`), và `hoTen` + `soDienThoai` thật từ hồ sơ `NguoiDung` thay vì chuỗi mặc định.

5. **Theo Dõi Đơn, Sàn Báo Giá & Live Map (`RequestTrackingActivity` + `item_bao_gia.xml`)**: *(Đề xuất kỹ thuật / Builder's Call)*
   - Bổ sung `MaterialToolbar` có nút Back và mã đơn pill `#...`.
   - Nâng cấp **Stepper 4 bước** thành 4 nút tròn nối vạch ngang (`1. Chờ giá` $\rightarrow$ `2. Đã chốt` $\rightarrow$ `3. Đang sửa` $\rightarrow$ `4. Bảo hành`) đổi màu xanh `#00378D` / xanh ngọc `#00897B` theo giai đoạn.
   - Bổ sung **Thẻ Tóm Tắt Sự Cố & Khung Giá AI** để khách luôn đối chiếu được ngay khi xem danh sách báo giá.
   - **Khung Chờ Báo Giá (Empty State)**: Hiển thị **FixBot phát sóng Radar** (`ic_mascot_fixbot_radar` có animation pulse nhẹ) thay cho ô chữ xám khô khan.
   - **Thẻ Báo Giá (`item_bao_gia.xml`)**: Thêm avatar tròn chữ cái đầu/icon thợ, dải băng *"★ Đề xuất tốt nhất"* cho báo giá hợp lệ đầu tiên nằm trong khung AI, huy hiệu xanh *"✓ Chuẩn khung AI"* nếu giá $\le$ trần AI, hoặc banner đỏ có **FixBot cảnh báo** (`ic_mascot_fixbot_alert`) nếu giá $> 1.3\times$ trần AI.
   - **Khi đã chốt thợ (`DA_CHOT` / `DANG_SUA`)**: Hiển thị nút **Gọi cho thợ (`Intent.ACTION_DIAL`)** ngay trên thẻ thợ và bật **Bản đồ `osmdroid` Live-Tracking** vẽ cả vị trí khách lẫn vị trí thợ (`viDoThoHienTai`, `kinhDoThoHienTai`) cập nhật realtime khi `TrackingForegroundService` đẩy tọa độ mới.
   - Sửa `CompleteAndReviewDialog` lưu/khôi phục `YeuCauSuaChua` qua `Bundle` (`setArguments`) để an toàn khi xoay màn hình.

6. **Luồng Thợ Sửa Chữa (`TechnicianMainActivity`, `JobDetailQuoteActivity`, `ActiveJobProgressActivity`)**: *(Đề xuất kỹ thuật / Builder's Call)*
   - `TechnicianMainActivity`: Header có avatar thợ, huy hiệu *Đối tác xác thực*, công tắc *Trực tuyến* pill xanh, nút Đăng xuất gọn gàng; banner nổi màu tối trên bản đồ hiển thị số đơn phát hiện; trạng thái trống dưới Bottom Card có **FixBot Radar** động viên *"FixBot đang quét bán kính 5km quanh bạn..."*.
   - `JobDetailQuoteActivity`: Thêm `MaterialToolbar` nút Back; trên ô nhập giá có **Thanh Cố Vấn Giá FixBot realtime (`TextWatcher`)** — tự động báo xanh *"FixBot: Giá nằm trong khung chuẩn AI, dễ được khách chốt!"* hoặc báo cam/đỏ nếu vượt ngưỡng $1.3\times$ trần AI; nút CTA lớn màu Cam Cứu Hộ `#FB6D00` chuẩn Stitch Screen 3.
   - `ActiveJobProgressActivity`: Thêm `MaterialToolbar` nút Back, nút gọi nhanh cho khách hàng (`ACTION_DIAL`), minh họa `ic_mascot_fixbot_warranty` ở phần lập biên bản bảo hành và hỗ trợ chụp ảnh nghiệm thu thật qua Camera/`FileProvider` (hoặc chọn thư viện).

7. **Sổ Bảo Hành Điện Tử & Nghiệm Thu (`WarrantyHistoryActivity`, `item_bao_hanh.xml`, `CompleteAndReviewDialog`)**:
   - `WarrantyHistoryActivity`: `MaterialToolbar` có nút Back + dải banner xanh ngọc *"Đã lưu offline trong máy • Tra cứu không cần mạng"* + Empty state có `ic_mascot_fixbot_warranty`.
   - `item_bao_hanh.xml`: Thiết kế dạng **Chứng Nhận Bảo Hành Số** viền xanh bảo chứng `#00897B`, gắn huy hiệu `ic_mascot_fixbot_warranty`, thanh tiến trình `LinearProgressIndicator` thể hiện trực quan tỷ lệ ngày bảo hành còn lại, ảnh kết quả sau sửa (nếu có) và nút gọi thợ hỗ trợ bảo hành lại.
   - `CompleteAndReviewDialog`: Gắn `ic_mascot_fixbot_warranty` ở đầu BottomSheet, bỏ emoji trong các chip đánh giá nhanh thay bằng giao diện M3 tinh gọn.

---

## 6. Những Chi Tiết Dành Cho Lập Trình Viên (Left to the Builder)

- Tọa độ đường cong Bezier/SVG chi tiết của 5 file `ic_mascot_fixbot_*.xml` và 16 vector icon 24dp.
- Thông số padding/margin/elevation tinh chỉnh (theo bội số 4dp/8dp) và thời lượng chuyển động `ObjectAnimator` (500–900ms lặp nhẹ cho hiệu ứng sóng radar/quét AI).
- Tối ưu hóa truy vấn lọc bán kính trong `GeoTechnicianRepository` bằng `GeoFireUtils.getGeoHashQueryBounds` kết hợp sắp xếp theo điểm khớp lệnh `calculateMatchingScore` nếu không làm ảnh hưởng cấu trúc dữ liệu hiện tại.
- Giải phóng an toàn các `ObjectAnimator` và `MapView` lifecycle khi đóng màn hình.
