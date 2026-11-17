# Tài Liệu Thiết Kế Giao Diện UI - FixNow (Stitch MCP Design System)

**Dự án Stitch**: `FixNow - Ứng Dụng Sửa Chữa & Chẩn Đoán AI`  
**Stitch Project ID**: `10231036374202726202` (`projects/10231036374202726202`)  
**Design System ID**: `assets/8845da236f11415a887c213236e56d2f` (`FixNow Vietnam`)  
**Nền tảng**: Android Mobile (Material Design 3 Expressive, tỷ lệ 412x915)  
**Ngày tạo**: 2026-11-17

---

## 1. Bảng Màu & Mã Token (Material Design 3)

| Nhóm Màu | Tên Token | Mã Hex | Ý nghĩa & Vị trí sử dụng |
| :--- | :--- | :--- | :--- |
| **Primary (Xanh Thợ Chuyên Nghiệp)** | `primary` | `#00378D` | Màu thương hiệu chính, uy tín kỹ thuật, viền active |
| | `primary-container` | `#0A4DBA` | Nút hành động chính (CTA), banner công nghệ |
| | `on-primary` | `#FFFFFF` | Chữ/icon hiển thị trên nền xanh primary |
| **Secondary (Cam Cứu Hộ / An Toàn)** | `secondary-container`| `#FB6D00` / `#FF6F00` | Nút chụp ảnh quét AI, nhãn cảnh báo khẩn cấp, radar sóng |
| | `secondary` | `#9E4200` | Trạng thái hover/active của nút cam |
| **Tertiary (Xanh Bảo Chứng / Bảo Hành)**| `tertiary` | `#00453E` | Màu thương hiệu bảo hành điện tử |
| | `tertiary-container`| `#005F55` / `#00897B` | Huy hiệu xác thực thợ, tick chứng nhận bảo hành |
| **Cảnh Báo & Lỗi (Risk Alert)** | `error` | `#BA1A1A` / `#D32F2F` | Sự cố nguy cơ cao, aptomat chập cháy |
| | `error-container` | `#FFDAD6` / `#FFF3F0` | Thẻ hướng dẫn an toàn, cảnh báo ngắt cầu dao |
| **Bề Mặt & Nền (Surfaces)** | `background` / `surface`| `#F9F9FF` / `#F8F9FD` | Nền canvas ứng dụng phẳng, nhẹ nhàng |
| | `surface-container-lowest`| `#FFFFFF` | Nền card trắng nổi bật |
| | `surface-container-low`| `#F0F3FF` | Nền input, dải thông tin phụ |
| | `outline-variant` | `#C3C6D5` / `#E2E8F0` | Viền mỏng 1px của các card M3 |

---

## 2. Danh Sách 4 Màn Hình Cốt Lõi Đã Tạo Trên Stitch

### Màn Hình 1: Khách Hàng - Trang Chủ & Chẩn Đoán Sự Cố Bằng AI
- **Screen ID**: `5ffc0d2688f34c42a61093fd854984bc`
- **Tên màn hình**: `FixNow - Trang chủ & Chẩn đoán AI`
- **File HTML**: `projects/10231036374202726202/files/6a0c5d1b9bcc4f3f9c91a88e47309b41`
- **Ảnh Thumbnail / Screenshot**: `projects/10231036374202726202/files/fc4c012325a24fcfa6d905f6e4c833ce`
- **Các thành phần chính**:
  1. **Top App Bar**: Chip định vị `123 Xuân Thủy, Cầu Giấy`, chuông thông báo có chấm đỏ, avatar người dùng.
  2. **Hero Card AI Vision**: Banner công nghệ *FixNow Vision AI 2.4*, khung scan nét đứt, nút cam *Chụp ảnh sự cố* & *Tải ảnh lên*.
  3. **Thẻ Kết Quả Chẩn Đoán AI**:
     - Badge độ chính xác 98%.
     - Tên sự cố: *Chập cầu dao & Aptomat nhảy liên tục*.
     - Huy hiệu cảnh báo đỏ: *Nguy cơ cao*.
     - Khoảng giá chuẩn thị trường: **180.000đ – 300.000đ** (Minh bạch - Không lo thợ đội giá).
     - Banner chỉ dẫn an toàn: *Ngắt ngay nguồn điện tổng trước khi thợ tới*.
     - Nút CTA lớn: *Phát sóng tìm thợ quanh đây (bán kính 5km)*.
  4. **Lưới 5 Danh Mục**: Điện, Nước, Điều hòa, Máy tính, Đồ gia dụng.
  5. **Mini-Map Thợ Trực Tuyến**: Bản đồ Cầu Giấy với sóng radar, 8 thợ online, cam kết có mặt sau 15–20 phút.
  6. **Bottom Navigation Bar**: 4 Tab (Trang chủ, Đơn của tôi, Bảo hành, Tài khoản).

---

### Màn Hình 2: Khách Hàng - Theo Dõi Đơn & Sàn So Sánh Báo Giá Realtime (Reverse-Auction)
- **Screen ID**: `93dfcbdc65a4491f89243870767edffa`
- **Tên màn hình**: `FixNow - Theo dõi đơn & Sàn báo giá thời gian thực`
- **File HTML**: `projects/10231036374202726202/files/637e30474bbb4eca86d2c87a8ffc77f3`
- **Ảnh Screenshot**: `projects/10231036374202726202/files/06deb895c25e42dc821ddf1c9852a19c`
- **Các thành phần chính**:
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
- **Screen ID**: `c83c4905f5764d4783eb9ea584901d08`
- **Tên màn hình**: `FixNow Thợ - Radar Tìm Việc & Sàn Báo Giá`
- **File HTML**: `projects/10231036374202726202/files/35d85cd1f44b41f88af538f9ecc9bbea`
- **Ảnh Screenshot**: `projects/10231036374202726202/files/942d73efe7d84698b04c9fe80be11c8d`
- **Các thành phần chính**:
  1. **Thanh Header Thợ**: Tên thợ, chuyên môn Điện - Nước, xếp hạng 4.9★, công tắc gạt *ĐANG TRỰC TUYẾN*, doanh thu ngày `650.000đ (3 đơn)`.
  2. **Bản Đồ Radar Sóng 5km**: Quét vị trí Cầu Giấy, sóng radar lan toả, 4 ghim đơn việc, banner thông báo: *Phát hiện 1 yêu cầu khẩn cấp cách 1.2 km*.
  3. **Bottom Sheet Đơn Hàng**:
     - Mã `#FN-8291`, nhãn *CẦN THỢ GẤP*, ảnh chụp sự cố hỏng hóc từ khách hàng.
     - Khung phân tích AI: Lỗi aptomat LiOA và mức giá mốc 180k - 300k.
  4. **Form Nhập Báo Giá Thầu**:
     - Giá đề xuất: `220.000 ₫` (Hệ thống tích hợp tag xanh: Nằm trong khung giá chuẩn AI).
     - Chip chọn nhanh thời gian tới: `10 phút`, `15 phút`, `25 phút`.
     - Ghi chú vật tư: Cam kết thay aptomat LiOA chính hãng bảo hành 6 tháng.
     - Nút CTA lớn: **GỬI BÁO GIÁ CHO KHÁCH (Còn 04:15)**.

---

### Màn Hình 4: Khách Hàng - Phiếu Bảo Hành Điện Tử & Đánh Giá Nghiệm Thu
- **Screen ID**: `22c9ee9af7d54a6496010758497bfca9`
- **Tên màn hình**: `FixNow - Phiếu Bảo Hành Điện Tử & Nghiệm Thu`
- **File HTML**: `projects/10231036374202726202/files/45eb84fbef434a71bc027edd936c9e09`
- **Ảnh Screenshot**: `projects/10231036374202726202/files/5c1dfecfd4934b3297edc39931d202e1`
- **Các thành phần chính**:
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

## 3. Hướng Dẫn Tích Hợp Vào Android XML & Jetpack Compose
1. **Typography**: Đã cấu hình font chữ `Plus Jakarta Sans` - tải tệp `.ttf` vào thư mục `app/src/main/res/font/`.
2. **Colors**: Khai báo các giá trị màu hex trong `app/src/main/res/values/colors.xml`.
3. **Icons**: Sử dụng bộ **Material Symbols Outlined** tương thích trực tiếp với Android Vector Drawables.
4. **Layout Mapping**:
   - Màn hình 1 $\rightarrow$ `activity_customer_main.xml` & `activity_create_request.xml` (Task 7, 9)
   - Màn hình 2 $\rightarrow$ `activity_request_tracking.xml` & `item_bao_gia.xml` (Task 9)
   - Màn hình 3 $\rightarrow$ `activity_technician_main.xml` & `activity_job_detail_quote.xml` (Task 8)
   - Màn hình 4 $\rightarrow$ `dialog_complete_and_review.xml` & `activity_warranty_history.xml` (Task 10)
