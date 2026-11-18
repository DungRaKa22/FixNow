# Tài Liệu Thiết Kế Giao Diện UI - FixNow (Stitch MCP Design System)

**Dự án Stitch**: `FixNow - Ứng Dụng Sửa Chữa & Chẩn Đoán AI`  
**Stitch Project ID**: `10231036374202726202` (`projects/10231036374202726202`)  
**Design System ID**: `assets/8845da236f11415a887c213236e56d2f` (`FixNow Vietnam`)  
**Cấu hình Theme Stitch**: `LIGHT` • `BE_VIETNAM_PRO` • `ROUND_TWELVE` • `EXPRESSIVE`  
**Nền tảng**: Android Mobile (Material Design 3 Expressive, tỷ lệ 412x915 / Stitch export 780px @2x)  
**Ngày cập nhật**: 2026-11-18

---

## 1. Bảng Màu, Kiểu Chữ & Bo Góc (Material Design 3 Expressive)

* **Kiểu chữ (Typography)**: `Be Vietnam Pro` (`BE_VIETNAM_PRO`) cho cả `headlineFont`, `bodyFont` và `labelFont` (trọng lượng 400–800, line-height tối thiểu `1.45x–1.6x` chống cắt dấu thanh tiếng Việt).
* **Hệ thống bo góc (Shapes)**: `ROUND_TWELVE` (`12dp` cơ sở cho input/badge, `16dp–24dp` cho card/hero/bottom sheet, `9999px` pill cho nút CTA & chip lọc).
* **Biến thể màu (Color Variant)**: `EXPRESSIVE` trên nền **Light Mode** cố định (`#F9F9FF`).

| Nhóm Màu | Tên Token | Mã Hex | Ý nghĩa & Vị trí sử dụng trong Android |
| :--- | :--- | :--- | :--- |
| **Primary (Xanh Thợ Chuyên Nghiệp)** | `primary` | `#00378D` | Màu thương hiệu chính, nút CTA, thanh tiêu đề, viền active, áo thợ FixBot |
| | `primary-container` | `#0A4DBA` | Nút hành động chính (CTA), banner công nghệ Vision AI |
| | `primary_dark` | `#083582` | Nền gradient tối của Hero Card AI |
| | `on-primary` | `#FFFFFF` | Chữ/icon hiển thị trên nền xanh primary |
| **Secondary (Cam Cứu Hộ / An Toàn)** | `secondary-container`| `#FB6D00` / `#FF6F00` | Nút chụp ảnh quét AI, CTA gửi báo giá thợ, sóng radar, mũ bảo hộ FixBot |
| | `secondary` | `#9E4200` | Trạng thái hover/active của nút cam |
| **Tertiary (Xanh Bảo Chứng / Bảo Hành)**| `tertiary` | `#00453E` | Màu thương hiệu bảo hành điện tử |
| | `tertiary-container`| `#00897B` / `#005F55` | Huy hiệu xác thực thợ, khiên bảo chứng bảo hành FixBot, chuẩn khung AI |
| **Linh Vật FixBot (LED Visor & States)**| `mascot_visor_bg` | `#0B192C` | Mặt kính LED tối màu của FixBot |
| | `mascot_eye_wave` | `#38BDF8` | Mắt xanh da trời chào đón / hướng dẫn vai trò |
| | `mascot_eye_scan` | `#22D3EE` | Mắt xanh cyan quét & đối chiếu Vision AI |
| | `mascot_eye_alert` | `#F87171` | Mắt đỏ cảnh báo giá cao > 1.3x trần AI & an toàn khẩn cấp |
| | `mascot_eye_warranty`| `#34D399` | Mắt cười `^‿^` xanh ngọc bảo chứng bảo hành 5★ |
| **Cảnh Báo & Lỗi (Risk Alert)** | `error` | `#BA1A1A` / `#D32F2F` | Sự cố nguy cơ cao, cảnh báo giá cao > 1.3x AI trần |
| | `safety_banner_bg` | `#FFF3F0` | Thẻ hướng dẫn an toàn khẩn cấp & cảnh báo đội giá |
| | `safety_banner_border`| `#FFCDD2` | Viền thẻ hướng dẫn an toàn |
| **Bề Mặt & Nền (Surfaces)** | `background` | `#F9F9FF` / `#F8F9FD` | Nền canvas ứng dụng phẳng, nhẹ nhàng |
| | `surface-container-lowest`| `#FFFFFF` | Nền card trắng nổi bật |
| | `surface-container-low`| `#F0F3FF` | Nền input, bong bóng thoại FixBot, thẻ tóm tắt |
| | `outline-variant` | `#C3C6D5` / `#E2E8F0` | Viền mỏng 1px của các card M3 |
| **Danh Mục Dịch Vụ (Pastel Badges)**| `cat_dien_bg` / `fg` | `#FFF8E1` / `#E65100` | Điện dân dụng (Aptomat, ổ cắm, công tắc) |
| | `cat_nuoc_bg` / `fg` | `#E0F7FA` / `#00838F` | Hệ thống nước (Ống nước, vòi sen, bồn rửa) |
| | `cat_dieu_hoa_bg` / `fg` | `#E8EAF6` / `#283593` | Điều hòa & Điện lạnh |
| | `cat_may_tinh_bg` / `fg` | `#F3E5F5` / `#6A1B9A` | Máy tính & Mạng nội bộ |
| | `cat_gia_dung_bg` / `fg` | `#EFEBE9` / `#4E342E` | Thiết bị gia dụng khác |

---

## 2. Đặc Tả Linh Vật Thương Hiệu: Thợ Nhí FixBot (Brand Mascot)

**Thợ Nhí FixBot** là linh vật robot kỹ sư mini đại diện cho sự kết hợp giữa **AI Vision minh bạch** và **đội ngũ thợ sửa chữa tận tâm** của FixNow Vietnam.

* **Cấu trúc thị giác chuẩn (Visual Anatomy)**:
  * **Mũ bảo hộ kỹ sư**: Màu cam cứu hộ `#FB6D00` (viền mũ `#E05D00`/`#D95A00`), chính giữa trán đính biểu tượng tia chớp trắng.
  * **Ăng-ten radar**: Gắn đỉnh mũ, có khả năng tỏa vòng sóng quét AI hoặc sóng radar 5km.
  * **Khuôn mặt LED Visor**: Màn hình tối `#0B192C` bo góc hiển thị đôi mắt LED đổi màu và biểu cảm theo ngữ cảnh.
  * **Thân & Trang phục**: Vỏ robot bo tròn trắng – xanh nhạt `#F0F3FF` kết hợp áo kỹ thuật xanh thương hiệu `#00378D`, thắt lưng dụng cụ và tay cầm cờ-lê hoặc đạo cụ theo trạng thái.
* **Quy tắc đặt trên màn hình**: Tối đa **1 vị trí xuất hiện chính** (Hero/Banner/Empty state) và **1 huy hiệu ngữ cảnh nhỏ (24–32dp)** kèm lời thoại tiếng Việt súc tích, không gây rối mắt.

| Biểu cảm FixBot | Đặc điểm thị giác | Vị trí trên Stitch | Ánh xạ Android VectorDrawable (Mục tiêu) |
| :--- | :--- | :--- | :--- |
| **1. Chào đón & Hướng dẫn (`wave`)** | Mũ cam `#FB6D00`, mắt cười xanh sáng `#38BDF8`, vẫy cờ-lê bạc | Header & Speech Bubble màn hình Đăng nhập/Đăng ký (Screen 5) | `ic_mascot_fixbot_wave.xml` (`LoginActivity`, `RegisterRoleActivity`, thẻ `CHU_TRO` trên `CustomerMainActivity`) |
| **2. Chẩn đoán Vision AI (`scan`)** | Mắt LED cyan `#22D3EE`, vòng quét cam/cyan quanh ăng-ten | Góc phải Hero Vision AI & badge *FixBot đối chiếu chuẩn thị trường* (Screen 1) | `ic_mascot_fixbot_scan.xml` (`CustomerMainActivity`, `CreateRequestActivity`, `JobDetailQuoteActivity`) |
| **3. Phát sóng Radar 5km (`radar`)** | Ăng-ten tỏa sóng radar đồng tâm `#FB6D00`, mắt tập trung tìm kiếm | Dải đếm ngược chờ báo giá 5km (Screen 2) & banner radar khẩn cấp của thợ (Screen 3) | `ic_mascot_fixbot_radar.xml` (`RequestTrackingActivity`, `TechnicianMainActivity`) |
| **4. Cảnh báo Giá & An toàn (`alert`)** | Mắt đỏ cảnh giác `#F87171` kết hợp tam giác cảnh báo `!` đỏ `#BA1A1A` | Banner cảnh báo báo giá vượt >1.3x trần AI trên thẻ báo giá thứ 3 (Screen 2) | `ic_mascot_fixbot_alert.xml` (`item_bao_gia.xml`, `CreateRequestActivity`, `JobDetailQuoteActivity`) |
| **5. Bảo chứng Bảo hành 5★ (`warranty`)** | Mắt cười híp `^‿^` xanh ngọc `#34D399`, cầm khiên `#00897B` dấu tick trắng | Con dấu *FixNow Guarantee* & huy hiệu tri ân đánh giá 5★ (Screen 4) | `ic_mascot_fixbot_warranty.xml` (`item_bao_hanh.xml`, `WarrantyHistoryActivity`, `CompleteAndReviewDialog`, `ActiveJobProgressActivity`) |

---

## 3. Danh Sách 5 Màn Hình Cốt Lõi Đã Cập Nhật Trên Stitch & Lưu Về Máy

Tất cả mã nguồn HTML/CSS (`Be Vietnam Pro` + inline SVG FixBot) và ảnh chụp màn hình PNG mới nhất từ Stitch MCP đã được tải về và lưu đè cục bộ tại:
- Mã nguồn HTML: `docs/ui/stitch-screens/*.html`
- Ảnh chụp màn hình: `docs/ui/stitch-screens/images/*.png`

> **Lưu ý về Screen ID trên Stitch**: Khi nâng cấp qua `edit_screens` (`GEMINI_3_8_FLASH`), Stitch giữ nguyên 5 màn hình gốc trên canvas đồng thời sinh bản nâng cấp mới có gắn FixBot & font `Be Vietnam Pro`. Bảng dưới liệt kê cả ID gốc và ID bản nâng cấp hiện hành đã tải xuống.

---

### Màn Hình 1: Khách Hàng - Trang Chủ & Chẩn Đoán Sự Cố Bằng AI
* **Stitch Screen ID**: `03f0b18de69d4edbac6d696411a34a06` *(Nâng cấp từ gốc `5ffc0d2688f34c42a61093fd854984bc`)*
* **File HTML cục bộ**: [screen1_customer_home_ai.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen1_customer_home_ai.html)
* **Ảnh chụp màn hình**: [screen1_customer_home_ai.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen1_customer_home_ai.png)
* **Ánh xạ Android Layout**: `activity_customer_main.xml` & `activity_create_request.xml`
* **Các thành phần nổi bật**:
  1. **Top App Bar**: Chip định vị `123 Xuân Thủy, Cầu Giấy`, chuông thông báo có chấm đỏ, avatar người dùng.
  2. **Hero Card AI Vision + FixBot Scan**: Banner *FixNow Vision AI 2.4* đặt linh vật **Thợ Nhí FixBot** đeo mắt LED cyan & ăng-ten quét ở góc phải trên, khung scan nét đứt, nút cam *Chụp ảnh sự cố* & *Tải ảnh lên* (tích hợp preview quét AI tương tác).
  3. **Thẻ Kết Quả Chẩn Đoán AI**:
     - Badge độ chính xác 98%, tên sự cố *Chập cầu dao & Aptomat nhảy liên tục*, nhãn đỏ *Nguy cơ cao*.
     - Hộp giá tham chiếu **180.000₫ – 300.000₫** tích hợp huy hiệu **FixBot đối chiếu chuẩn thị trường** (`Minh bạch - Không lo thợ đội giá`).
     - Banner chỉ dẫn an toàn khẩn cấp & nút CTA *Phát sóng tìm thợ quanh đây (bán kính 5km)*.
  4. **Lưới 5 Danh Mục Pastel**: Điện (`#FFF8E1`), Nước (`#E0F7FA`), Điều hòa (`#E8EAF6`), Máy tính (`#F3E5F5`), Đồ gia dụng (`#EFEBE9`).
  5. **Mini-Map Thợ Trực Tuyến & Bottom Nav**: Bản đồ Cầu Giấy với sóng radar, 8 thợ online, cam kết có mặt sau 15–20 phút.

---

### Màn Hình 2: Khách Hàng - Theo Dõi Đơn, Live Map & Sàn Báo Giá Realtime (Reverse-Auction)
* **Stitch Screen ID**: `3ec40fde1acc43d3b417deba48ab67ec` *(Nâng cấp từ gốc `93dfcbdc65a4491f89243870767edffa` qua `6e8689f149914305b490c5a19a3c458d`)*
* **File HTML cục bộ**: [screen2_request_tracking_quotes.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen2_request_tracking_quotes.html)
* **Ảnh chụp màn hình**: [screen2_request_tracking_quotes.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen2_request_tracking_quotes.png)
* **Ánh xạ Android Layout**: `activity_request_tracking.xml` & `item_bao_gia.xml`
* **Các thành phần nổi bật**:
  1. **Header & Stepper 4 Giai Đoạn**: `#FN-8291`, trạng thái *Đang nhận báo giá (3 thợ)*; Stepper 4 bước (Chờ báo giá $\rightarrow$ Chốt thợ $\rightarrow$ Đang sửa $\rightarrow$ Nghiệm thu).
  2. **Tóm Tắt Đơn & Khung Giá AI**: Có thể thu gọn/mở rộng, hiển thị khoảng giá chuẩn `180.000₫ – 300.000₫`.
  3. **Live Technician Tracking Mini-Map**: Bản đồ phố Xuân Thủy / Cầu Giấy hiển thị ghim nhà khách (`#00378D`), ghim xe thợ di chuyển (`#FB6D00`), lộ trình nét đứt, thanh trạng thái *Thợ đang di chuyển trực tiếp • 1.2 km (~10 phút)* và nút tắt *Gọi thợ*.
  4. **Banner Radar 5km FixBot**: Nền xanh đậm nổi bật có linh vật **FixBot phát sóng radar 5km** (*"FixBot đang phát sóng tìm thợ quanh 5km..."*) cạnh đồng hồ đếm ngược `04:32`.
  5. **Danh Sách Báo Giá Đấu Thầu Ngược**:
     - *Thợ 1 (Đề xuất tốt nhất)*: Nguyễn Văn Hùng (4.9★, 142 đơn), giá `220.000₫` (*Trong khung AI*).
     - *Thợ 2 (Đến nhanh nhất)*: Trần Đình Trọng (4.8★, 89 đơn), cách 600m (8 phút tới), giá `250.000₫`.
     - *Thợ 3 (Cảnh báo giá cao)*: Lê Hoàng Nam, giá `420.000₫` kèm banner cảnh báo đỏ có icon **FixBot Alert**: *"FixBot cảnh báo: Cao hơn 40% giá trần AI"*.
  6. **Footer Bar**: Hủy đơn yêu cầu & Hotline hỗ trợ khẩn cấp `1900 6868`.

---

### Màn Hình 3: Thợ Sửa Chữa - Radar Tìm Việc Bán Kính 5km & Cố Vấn Báo Giá FixBot
* **Stitch Screen ID**: `69e309634b2649029e9a03c07cfa8410` *(Nâng cấp từ gốc `c83c4905f5764d4783eb9ea584901d08`)*
* **File HTML cục bộ**: [screen3_technician_radar_quote.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen3_technician_radar_quote.html)
* **Ảnh chụp màn hình**: [screen3_technician_radar_quote.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen3_technician_radar_quote.png)
* **Ánh xạ Android Layout**: `activity_technician_main.xml` & `activity_job_detail_quote.xml`
* **Các thành phần nổi bật**:
  1. **Thanh Header Thợ**: Thợ Nguyễn Văn Hùng (4.9★), công tắc *ĐANG TRỰC TUYẾN*, doanh thu ngày `650.000đ • 3 đơn`.
  2. **Bản Đồ Radar 5km + Huy Hiệu FixBot Radar**: Thay thế icon cũ trên banner nổi tối màu bằng vector **FixBot Radar** có ăng-ten phát sóng cam (`Phát hiện 1 yêu cầu khẩn cấp: Cách bạn 1.2 km`).
  3. **Bottom Sheet Đơn Hàng**: `#FN-8291`, nhãn *CẦN THỢ GẤP*, ảnh hiện trạng từ khách, khung tham chiếu Vision AI (`180.000đ – 300.000đ`).
  4. **Form Nhập Báo Giá & Cố Vấn Giá FixBot**:
     - Ô nhập giá `220.000 VNĐ` đi kèm **Bong bóng Cố Vấn FixBot**: *"FixBot: Giá chuẩn khung AI - Tỷ lệ chốt 92%!"* (cập nhật động theo mức giá nhập vào).
     - Chip ETA: [10 phút], [15 phút], [25 phút] + ghi chú vật tư + nút CTA cam `#FB6D00`: **GỬI BÁO GIÁ CHO KHÁCH (Còn 04:12)** + thanh bảo lãnh SafePay.

---

### Màn Hình 4: Khách Hàng - Phiếu Bảo Hành Điện Tử & Đánh Giá Nghiệm Thu
* **Stitch Screen ID**: `32313ff28a504f28a5bd4620049d8d43` *(Nâng cấp từ gốc `22c9ee9af7d54a6496010758497bfca9`)*
* **File HTML cục bộ**: [screen4_warranty_review.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen4_warranty_review.html)
* **Ảnh chụp màn hình**: [screen4_warranty_review.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen4_warranty_review.png)
* **Ánh xạ Android Layout**: `dialog_complete_and_review.xml`, `activity_warranty_history.xml`, `item_bao_hanh.xml`
* **Các thành phần nổi bật**:
  1. **Header & Offline Status**: Mã `#BH-8291-LIOA`, dải banner xanh *Đã lưu offline trong máy • Tra cứu không cần mạng*.
  2. **Thẻ Chứng Nhận Bảo Hành Chính Hãng + FixBot Guarantee**:
     - Con dấu góc phải trên hiển thị **FixBot mắt cười `^‿^` cầm Khiên Bảo Chứng `#00897B`** (*FIXNOW GUARANTEE • Chính Hãng*).
     - Mã QR `FN-8291-LIOA`, tiến trình *CÒN HẠN BẢO HÀNH (Còn 178 ngày)*, chi phí `220.000 ₫ SafePay`, thông tin thợ & nút gọi trực tiếp.
  3. **Hồ Sơ Nghiệm Thu Before / After**: Ảnh trước & sau khi thay Aptomat LiOA, ghi chú kỹ thuật bàn giao.
  4. **Đánh Giá Dịch Vụ + FixBot 5★ Badge**:
     - Hàng sao 5/5 kèm huy hiệu **FixBot 5 sao**: *"FixBot: Cảm ơn bạn đã tin chọn & đánh giá 5★!"*.
     - 4 chip đánh giá nhanh tương tác (*Đúng giờ*, *Tay nghề giỏi*, *Giá đúng cam kết*, *Dọn dẹp sạch sẽ*), nhận xét khách hàng, nút *Yêu cầu thợ bảo hành lại miễn phí* và Hotline `1900 6868`.

---

### Màn Hình 5: Đăng Nhập & Đăng Ký Phân Quyền Đa Vai Trò (Với FixBot Vẫy Cờ-lê)
* **Stitch Screen ID**: `b1dd68652c2e411bac98f400e8b942e9` *(Nâng cấp từ gốc `83c23a01fe8140fb8cffb1cf37ab939f`)*
* **File HTML cục bộ**: [screen5_auth_multi_role.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen5_auth_multi_role.html)
* **Ảnh chụp màn hình**: [screen5_auth_multi_role.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen5_auth_multi_role.png)
* **Ánh xạ Android Layout**: `activity_login.xml` & `activity_register_role.xml`
* **Các thành phần nổi bật**:
  1. **Brand Header + FixBot Vẫy Cờ-lê**: Logo `FixNow VN` đặt cạnh **Thợ Nhí FixBot** vẫy chiếc cờ-lê bạc chào mừng và slogan *"Sửa chữa nhanh chóng • Báo giá minh bạch"*.
  2. **FixBot Speech Bubble Tương Tác (`FIXBOT TRỢ LÝ AI`)**: Bong bóng thoại nền `#F0F3FF` có đuôi trỏ lên FixBot, hướng dẫn chọn vai trò và **tự động đổi lời thoại** khi chọn từng thẻ (*Khách hàng*, *Chủ nhà trọ*, *Thợ sửa chữa*).
  3. **Segmented Control & 3 Thẻ Vai Trò**: `[Đăng nhập | Đăng ký mới]`, 3 thẻ tương tác (`Khách hàng - Cá nhân & Hộ GĐ`, `Chủ nhà trọ - Căn hộ & Trọ`, `Thợ sửa chữa - Đối tác Pro`), trường thông tin động theo vai trò, nút `#00378D`, Google/Zalo và footer bảo mật 256-bit SSL.

---

## 4. Đối Chiếu Tính Năng (Feature Matrix) & Lộ Trình Tích Hợp Android

| Tính năng trên Stitch (Đã cập nhật) | Layout / Lớp Android tương ứng | Trạng thái tích hợp Android |
| :--- | :--- | :--- |
| **FixNow Vietnam M3 Light Theme (`Be Vietnam Pro`, `#00378D`, `#FB6D00`, `#00897B`)** | `themes.xml`, `values-night/themes.xml`, `colors.xml` | Đã khóa Light M3 Expressive & áp dụng đầy đủ bảng màu, button/toolbar styles (`Task 2`) |
| **Bộ 5 biểu cảm Thợ Nhí FixBot (`wave`, `scan`, `radar`, `alert`, `warranty`)** | `res/drawable/ic_mascot_fixbot_*.xml` & `FixBotFeedbackHelper` | Đã tạo đủ 5 `VectorDrawable` (120dp × 112dp) & helper phản hồi ngữ cảnh/pulse (`Task 2`, `Task 3`) |
| **Hero Card AI Vision 2.4 + FixBot Scan** | `activity_customer_main.xml`, `activity_create_request.xml` | Đã nâng cấp gradient Hero Banner, khung upload nét đứt + `ic_mascot_fixbot_scan`, Camera `TakePicture` thật qua `FileProvider` & GPS/hồ sơ thật (`Task 5`) |
| **5 Danh mục màu Pastel (Vector Icons)** | `activity_customer_main.xml`, `res/drawable/ic_cat_*.xml`, `menu_customer_bottom_nav.xml` | Đã thay 100% emoji bằng Vector Icon 24dp & tích hợp `BottomNavigationView` 4 tab (`Task 2`, `Task 5`) |
| **Luồng Chủ nhà trọ (`CHU_TRO`) & chọn khu trọ** | `AuthRepository`, `CustomerMainActivity`, `activity_register_role.xml` | Đã định tuyến `CHU_TRO` $\rightarrow$ `CustomerMainActivity` & bổ sung thẻ Quản lý khu trọ + dialog `+ Thêm khu trọ` (`Task 3`, `Task 5`) |
| **Banner Radar FixBot + Live Mini-Map theo dõi thợ** | `activity_request_tracking.xml`, `RequestTrackingActivity` | Đã tích hợp `ic_mascot_fixbot_radar` (pulse), Stepper 4 node tròn, bản đồ `osmdroid` live-tracking thợ & nút gọi `ACTION_DIAL` (`Task 5`) |
| **Cảnh báo FixBot Alert giá cao > 1.3x trần AI** | `item_bao_gia.xml`, `BaoGiaAdapter` | Đã nâng cấp thẻ báo giá có avatar thợ, huy hiệu *Đề xuất tốt nhất*, *Chuẩn khung AI* & banner đỏ gắn `ic_mascot_fixbot_alert` (`Task 5`) |
| **Cố vấn giá FixBot realtime & Chip ETA thợ** | `activity_job_detail_quote.xml`, `JobDetailQuoteActivity`, `activity_technician_main.xml` | Đã tích hợp `TextWatcher` cố vấn giá FixBot realtime, radar banner tối & empty state `ic_mascot_fixbot_radar` (`Task 3`, `Task 6`) |
| **Chứng nhận bảo hành điện tử FixBot & Đánh giá 5★** | `item_bao_hanh.xml`, `WarrantyHistoryActivity`, `dialog_complete_and_review.xml`, `CompleteAndReviewDialog` | Đã nâng cấp thẻ Chứng nhận số `#00897B`, thanh tiến trình `LinearProgressIndicator`, lưu `Bundle` an toàn & gắn `ic_mascot_fixbot_warranty` (`Task 6`) |
| **Đăng nhập / Đăng ký đa vai trò với FixBot Bubble** | `activity_login.xml`, `activity_register_role.xml`, `RegisterRoleActivity` | Đã tích hợp Header FixBot vẫy cờ-lê, thanh chuyển `[Đăng nhập | Đăng ký mới]`, 3 thẻ chọn vai trò & bong bóng lời thoại động (`Task 4`) |
