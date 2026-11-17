# Tài Liệu Thiết Kế Giao Diện UI - FixNow (Stitch MCP Design System)

**Dự án Stitch**: `FixNow - Ứng Dụng Sửa Chữa & Chẩn Đoán AI`  
**Stitch Project ID**: `10231036374202726202` (`projects/10231036374202726202`)  
**Design System ID**: `assets/8845da236f11415a887c213236e56d2f` (`FixNow Vietnam`)  
**Nền tảng**: Android Mobile (Material Design 3 Expressive, tỷ lệ 412x915)  
**Ngày cập nhật**: 2026-11-17

---

## 1. Bảng Màu & Mã Token (Material Design 3 Expressive)

| Nhóm Màu | Tên Token | Mã Hex | Ý nghĩa & Vị trí sử dụng trong Android |
| :--- | :--- | :--- | :--- |
| **Primary (Xanh Thợ Chuyên Nghiệp)** | `primary` | `#00378D` | Màu thương hiệu chính, nút CTA, thanh tiêu đề, viền active |
| | `primary-container` | `#0A4DBA` | Nút hành động chính (CTA), banner công nghệ Vision AI |
| | `primary_dark` | `#083582` | Nền gradient tối của Hero Card AI |
| | `on-primary` | `#FFFFFF` | Chữ/icon hiển thị trên nền xanh primary |
| **Secondary (Cam Cứu Hộ / An Toàn)** | `secondary-container`| `#FB6D00` / `#FF6F00` | Nút chụp ảnh quét AI, nhãn cảnh báo khẩn cấp, radar sóng |
| | `secondary` | `#9E4200` | Trạng thái hover/active của nút cam |
| **Tertiary (Xanh Bảo Chứng / Bảo Hành)**| `tertiary` | `#00453E` | Màu thương hiệu bảo hành điện tử |
| | `tertiary-container`| `#005F55` / `#00897B` | Huy hiệu xác thực thợ, tick chứng nhận bảo hành |
| **Cảnh Báo & Lỗi (Risk Alert)** | `error` | `#BA1A1A` / `#D32F2F` | Sự cố nguy cơ cao, cảnh báo giá cao > 1.3x AI trần |
| | `safety_banner_bg` | `#FFF3F0` | Thẻ hướng dẫn an toàn khẩn cấp |
| | `safety_banner_border`| `#FFCDD2` | Viền thẻ hướng dẫn an toàn |
| **Bề Mặt & Nền (Surfaces)** | `background` | `#F9F9FF` / `#F8F9FD` | Nền canvas ứng dụng phẳng, nhẹ nhàng |
| | `surface-container-lowest`| `#FFFFFF` | Nền card trắng nổi bật |
| | `surface-container-low`| `#F0F3FF` | Nền input, dải thông tin phụ, thẻ tóm tắt |
| | `outline-variant` | `#C3C6D5` / `#E2E8F0` | Viền mỏng 1px của các card M3 |
| **Danh Mục Dịch Vụ (Pastel Badges)**| `cat_dien_bg` / `fg` | `#FFF8E1` / `#E65100` | Điện dân dụng (Aptomat, ổ cắm, công tắc) |
| | `cat_nuoc_bg` / `fg` | `#E0F7FA` / `#00838F` | Hệ thống nước (Ống nước, vòi sen, bồn rửa) |
| | `cat_dieu_hoa_bg` / `fg` | `#E8EAF6` / `#283593` | Điều hòa & Điện lạnh |
| | `cat_may_tinh_bg` / `fg` | `#F3E5F5` / `#6A1B9A` | Máy tính & Mạng nội bộ |
| | `cat_gia_dung_bg` / `fg` | `#EFEBE9` / `#4E342E` | Thiết bị gia dụng khác |

---

## 2. Danh Sách 5 Màn Hình Cốt Lõi Đã Tạo Trên Stitch & Lưu Về Máy

Tất cả mã nguồn HTML/CSS và ảnh chụp màn hình (PNG) đã được tải về lưu trữ cục bộ tại thư mục:
- Mã nguồn HTML: `docs/ui/stitch-screens/*.html`
- Ảnh chụp màn hình: `docs/ui/stitch-screens/images/*.png`

---

### Màn Hình 1: Khách Hàng - Trang Chủ & Chẩn Đoán Sự Cố Bằng AI
* **Stitch Screen ID**: `5ffc0d2688f34c42a61093fd854984bc`
* **File HTML cục bộ**: [screen1_customer_home_ai.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen1_customer_home_ai.html)
* **Ảnh chụp màn hình**: [screen1_customer_home_ai.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen1_customer_home_ai.png)
* **Ánh xạ Android Layout**: `activity_customer_main.xml` & `activity_create_request.xml`
* **Các thành phần nổi bật**:
  1. **Top App Bar**: Chip định vị `123 Xuân Thủy, Cầu Giấy`, chuông thông báo có chấm đỏ, avatar người dùng.
  2. **Hero Card AI Vision**: Banner công nghệ *FixNow Vision AI 2.4*, khung scan nét đứt, nút cam *Chụp ảnh sự cố* & *Tải ảnh lên*.
  3. **Thẻ Kết Quả Chẩn Đoán AI**:
     - Badge độ chính xác 98%.
     - Tên sự cố: *Chập cầu dao & Aptomat nhảy liên tục*.
     - Huy hiệu cảnh báo đỏ: *Nguy cơ cao*.
     - Khoảng giá chuẩn thị trường: **180.000đ – 300.000đ** (Minh bạch - Không lo thợ đội giá).
     - Banner chỉ dẫn an toàn: *Ngắt ngay nguồn điện tổng trước khi thợ tới*.
     - Nút CTA lớn: *Phát sóng tìm thợ quanh đây (bán kính 5km)*.
  4. **Lưới 5 Danh Mục**: Điện (`#FFF8E1`), Nước (`#E0F7FA`), Điều hòa (`#E8EAF6`), Máy tính (`#F3E5F5`), Đồ gia dụng (`#EFEBE9`).
  5. **Mini-Map Thợ Trực Tuyến**: Bản đồ Cầu Giấy với sóng radar, 8 thợ online, cam kết có mặt sau 15–20 phút.

---

### Màn Hình 2: Khách Hàng - Theo Dõi Đơn & Sàn So Sánh Báo Giá Realtime (Reverse-Auction)
* **Stitch Screen ID**: `93dfcbdc65a4491f89243870767edffa`
* **File HTML cục bộ**: [screen2_request_tracking_quotes.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen2_request_tracking_quotes.html)
* **Ảnh chụp màn hình**: [screen2_request_tracking_quotes.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen2_request_tracking_quotes.png)
* **Ánh xạ Android Layout**: `activity_request_tracking.xml` & `item_bao_gia.xml`
* **Các thành phần nổi bật**:
  1. **Header & Mã đơn**: `#FN-8291`, trạng thái *Đang nhận báo giá (3 thợ)* với chấm nhấp nháy realtime.
  2. **Stepper 4 Giai đoạn**: Chờ báo giá (Active) $\rightarrow$ Đã chốt thợ $\rightarrow$ Đang sửa $\rightarrow$ Nghiệm thu & Bảo hành.
  3. **Tóm Tắt Đơn & Giá Chuẩn AI**: Thẻ co giãn hiển thị sự cố chập aptomat và khoảng giá mốc `180.000đ – 300.000đ`.
  4. **Danh Sách Báo Giá Đấu Thầu Ngược**:
     - *Thợ 1 (Đề xuất tốt nhất)*: Nguyễn Văn Hùng (4.9★, 142 đơn), cách 1.2km, giá 220.000đ (Xanh lá - chuẩn giá AI), nút *Chốt thợ này ngay*.
     - *Thợ 2 (Đến nhanh nhất)*: Trần Đình Trọng (4.8★), cách 600m (8 phút tới), giá 250.000đ.
     - *Thợ 3 (Cảnh báo giá cao)*: Lê Hoàng Nam, giá 420.000đ kèm nhãn cảnh báo đỏ *Cao hơn 40% giá tham chiếu AI*.
  5. **Footer Bar**: Hủy yêu cầu & Gọi tổng đài hỗ trợ khẩn cấp 1900 6868.

---

### Màn Hình 3: Thợ Sửa Chữa - Radar Tìm Việc Bán Kính 5km & Báo Giá Nhanh
* **Stitch Screen ID**: `c83c4905f5764d4783eb9ea584901d08`
* **File HTML cục bộ**: [screen3_technician_radar_quote.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen3_technician_radar_quote.html)
* **Ảnh chụp màn hình**: [screen3_technician_radar_quote.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen3_technician_radar_quote.png)
* **Ánh xạ Android Layout**: `activity_technician_main.xml` & `activity_job_detail_quote.xml`
* **Các thành phần nổi bật**:
  1. **Thanh Header Thợ**: Tên thợ, chuyên môn Điện - Nước, xếp hạng 4.9★, công tắc gạt *ĐANG TRỰC TUYẾN*, doanh thu ngày `650.000đ (3 đơn)`.
  2. **Bản Đồ Radar Sóng 5km**: Quét vị trí Cầu Giấy, sóng radar lan toả, 4 ghim đơn việc, banner thông báo: *Phát hiện 1 yêu cầu khẩn cấp cách 1.2 km*.
  3. **Bottom Sheet Đơn Hàng**: Mã `#FN-8291`, nhãn *CẦN THỢ GẤP*, ảnh chụp sự cố hỏng hóc từ khách hàng.
  4. **Form Nhập Báo Giá Thầu**:
     - Giá đề xuất: `220.000 ₫` (Hệ thống tích hợp tag xanh: Nằm trong khung giá chuẩn AI).
     - Chip chọn nhanh thời gian tới: [10 phút], [15 phút], [25 phút], [35 phút].
     - Ghi chú vật tư: Cam kết thay aptomat LiOA chính hãng bảo hành 6 tháng.
     - Nút CTA lớn: **GỬI BÁO GIÁ CHO KHÁCH (Còn 04:15)**.

---

### Màn Hình 4: Khách Hàng - Phiếu Bảo Hành Điện Tử & Đánh Giá Nghiệm Thu
* **Stitch Screen ID**: `22c9ee9af7d54a6496010758497bfca9`
* **File HTML cục bộ**: [screen4_warranty_review.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen4_warranty_review.html)
* **Ảnh chụp màn hình**: [screen4_warranty_review.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen4_warranty_review.png)
* **Ánh xạ Android Layout**: `dialog_complete_and_review.xml`, `activity_warranty_history.xml`, `item_bao_hanh.xml`
* **Các thành phần nổi bật**:
  1. **Header & Offline Status**: Mã bảo hành `#BH-8291-LIOA`, chia sẻ, tải PDF; dải banner xanh: *Đã lưu offline trong máy - Tra cứu không cần mạng*.
  2. **Thẻ Chứng Thư Bảo Hành Số**:
     - Con dấu bảo chứng *FixNow Guarantee*, mã QR bảo hành.
     - Trạng thái: **CÒN HẠN BẢO HÀNH (Còn 178 ngày)** kèm thanh đếm ngược.
     - Thông tin chi phí `220.000 ₫`, thời hạn 6 tháng, thông tin thợ phụ trách và nút gọi trực tiếp.
  3. **So Sánh Ảnh Before & After**:
     - *Trước khi sửa*: Ảnh hộp điện cháy sém, nhảy aptomat.
     - *Sau khi sửa*: Ảnh hộp điện LiOA mới tinh, dây đi ống gen đạt chuẩn.
  4. **Form Đánh Giá Nghiệm Thu**:
     - Chấm 5 sao vàng ★★★★★.
     - Các chip đánh giá nhanh: *Đúng giờ*, *Tay nghề giỏi*, *Giá đúng cam kết*, *Dọn dẹp sạch sẽ*.
     - Lời nhận xét của chủ nhà.
     - Nút hành động: *Yêu cầu thợ bảo hành lại miễn phí* (nếu phát sinh lỗi) và Hotline 24/7.

---

### Màn Hình 5: Đăng Nhập & Đăng Ký Phân Quyền Đa Vai Trò (Mới Tạo Trên Stitch)
* **Stitch Screen ID**: `83c23a01fe8140fb8cffb1cf37ab939f`
* **File HTML cục bộ**: [screen5_auth_multi_role.html](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/screen5_auth_multi_role.html)
* **Ảnh chụp màn hình**: [screen5_auth_multi_role.png](file:///c:/Documents/adr/Fixnow/docs/ui/stitch-screens/images/screen5_auth_multi_role.png)
* **Ánh xạ Android Layout**: `activity_login.xml` & `activity_register_role.xml`
* **Các thành phần nổi bật**:
  1. **Brand Identity**: Logo FixNow công nghệ và slogan *"Sửa chữa nhanh chóng • Báo giá minh bạch"*.
  2. **Segmented Control**: Chuyển đổi mượt mà giữa `[Đăng nhập]` và `[Đăng ký mới]`.
  3. **Bộ Chọn 3 Vai Trò**:
     - *Khách hàng (KHACH_HANG)*: Icon người dùng/nhà ở, tìm thợ tức thì và bảo hành minh bạch.
     - *Chủ nhà trọ (CHU_TRO)*: Quản lý khu trọ, nhập địa chỉ/chung cư mini, bảo trì hàng loạt.
     - *Thợ sửa chữa (THO)*: Bộ chip kỹ năng nghề nghiệp (*Điện, Nước, Điều hòa, Máy tính, Gia dụng*), bảo lãnh tài khoản SafePay.
  4. **Form Nhập Liệu & Bảo Mật**:
     - Trường nhập Số điện thoại/Email, Mật khẩu có nút ẩn/hiện.
     - Nút hành động chính `#00378D` bo góc pill M3, đăng nhập mạng xã hội (Google/Zalo).

---

## 3. Đối Chiếu Tính Năng (Feature Matrix) & Tích Hợp Android

| Tính năng trên Stitch | Layout Android tương ứng | Trạng thái tích hợp trong Code |
| :--- | :--- | :--- |
| **Hero Card AI Vision 2.4** | `activity_customer_main.xml` | Đã tích hợp nút `btnQuickAiScan` gọi trực tiếp `CreateRequestActivity` |
| **5 Danh mục màu Pastel** | `activity_customer_main.xml` | Đã cập nhật 5 màu hex pastel (`#FFF8E1`, `#E0F7FA`, `#E8EAF6`, `#F3E5F5`, `#EFEBE9`) |
| **Thẻ Chẩn đoán AI 98%** | `activity_create_request.xml` | Đã tích hợp `cardAiResult`, hiển thị khoảng giá VNĐ và lời khuyên an toàn khẩn cấp |
| **Cảnh báo giá cao > 1.3x** | `item_bao_gia.xml` | `BaoGiaAdapter.isPriceHighAlert()` tự động hiển thị banner cảnh báo đỏ và % chênh lệch |
| **Chip chọn nhanh ETA thợ** | `activity_job_detail_quote.xml`| Đã thêm `chipEta10`, `chipEta15`, `chipEta25`, `chipEta35` tự động điền `etEtaMinutes` |
| **Chip đánh giá nghiệm thu** | `dialog_complete_and_review.xml`| Đã thêm 4 chip (*Đúng giờ*, *Tay nghề giỏi*, *Giá đúng cam kết*, *Dọn dẹp sạch sẽ*) tự động điền nhận xét |
| **Đếm ngược bảo hành offline**| `item_bao_hanh.xml` & `WarrantyHistoryActivity`| Tự động đếm số ngày còn hạn và lưu cache Room DB xem offline |
| **Đăng ký đa vai trò** | `activity_register_role.xml` | Đã hỗ trợ chọn 3 vai trò, nhập khu trọ hoặc chọn chip kỹ năng thợ |
