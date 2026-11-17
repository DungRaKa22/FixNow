# Tài Liệu Thiết Kế Kỹ Thuật Dự Án FixNow (Design Document)

**Ngày lập**: 2026-11-17  
**Dự án**: FixNow (Android App)  
**Trạng thái**: Đã thống nhất & Chờ phê duyệt (Ready for Approval)  
**Định dạng**: Dự án đầy đủ (Full Project Design)

---

## 1. Mục Đích & Bối Cảnh (Intent & The Why)

**FixNow** là ứng dụng di động Android kết nối trực tiếp người dân (hộ gia đình, sinh viên ở trọ, chủ nhà trọ) với đội ngũ thợ sửa chữa tại địa phương (điện, nước, điều hòa, máy tính, thiết bị gia dụng).

### Vấn đề cần giải quyết:
1. **Tìm thợ tin cậy & tức thời**: Người dùng khi gặp sự cố khẩn cấp (nhảy aptomat, vỡ ống nước, hỏng máy tính) cần tìm nhanh thợ gần nhất đang trực tuyến trong bán kính quanh mình.
2. **Minh bạch chi phí trước khi làm**: Ứng dụng AI đa phương thức (Gemini 2.5 Flash / OpenAI Vision) phân tích hình ảnh/video sự cố để chẩn đoán nguyên nhân và đưa ra khoảng giá tham chiếu địa phương trước khi thợ báo giá, tránh tình trạng ép giá hoặc báo giá quá cao.
3. **Theo dõi tiến độ & Bảo hành điện tử**: Giám sát vị trí thợ di chuyển theo thời gian thực (trên nền OpenStreetMap), cập nhật trạng thái sửa chữa, nghiệm thu và lưu trữ phiếu bảo hành điện tử (hỗ trợ tra cứu offline).

---

## 2. Mục Tiêu, Phi Mục Tiêu & Chống Mục Tiêu (Goals, Non-Goals, Anti-Goals)

### 2.1. Mục Tiêu (Goals)
- Xây dựng ứng dụng Android native bằng Java theo kiến trúc **MVVM kết hợp Repository Pattern**.
- Hỗ trợ 3 nhóm vai trò người dùng trong cùng một ứng dụng: Khách hàng (`KHACH_HANG`), Chủ nhà trọ (`CHU_TRO`), Thợ sửa chữa (`THO`).
- Cơ sở dữ liệu Cloud Firestore thời gian thực với schema đặt tên bằng **Tiếng Việt không dấu** (`camelCase` cho các trường dữ liệu).
- Tích hợp động cơ AI đa phương thức (Dual AI Provider: Google Gemini API ưu tiên miễn phí, OpenAI fallback).
- Cơ chế tìm thợ theo mô hình **Đấu thầu ngược phát sóng (Broadcast Reverse-Auction)** trong bán kính 5 km bằng `geofire-android-common` kết hợp bản đồ mở `osmdroid` (OpenStreetMap).
- Thiết kế giao diện (UI) hiện đại bằng công cụ Stitch MCP và triển khai thành Android Material Design 3.
- Quản lý đồng bộ trạng thái đơn theo thời gian thực và lưu đệm lịch sử sửa chữa/bảo hành bằng Room Database cho phép tra cứu offline.

### 2.2. Phi Mục Tiêu (Non-Goals)
- Không xây dựng cổng thanh toán trực tuyến trong phiên bản 1.0 (khách hàng và thợ thanh toán trực tiếp bằng tiền mặt hoặc chuyển khoản ngân hàng sau khi nghiệm thu).
- Không xây dựng máy chủ backend trung gian (Custom Node.js/Spring Boot backend) - hệ thống sử dụng kiến trúc hoàn toàn không máy chủ (Serverless).
- Không phát triển phiên bản iOS trong giai đoạn này (tập trung 100% Android).

### 2.3. Chống Mục Tiêu (Anti-Goals)
- **Không phát sinh chi phí hạ tầng (Zero-Cost)**: Tuyệt đối không dùng các dịch vụ yêu cầu thẻ tín dụng hoặc gói trả phí (ví dụ: không dùng Firebase SMS OTP, không dùng Google Maps API có tính phí vượt ngưỡng, không dùng Firebase Storage yêu cầu Blaze).
- Không gây tràn hạn mức (Quota Exceeded) của gói Spark miễn phí trên Firebase: không lắng nghe dữ liệu tràn lan, quản lý chặt chẽ vòng đời của `ListenerRegistration`.
- Không sử dụng các dịch vụ gửi thông báo đẩy (Push Notification) phụ thuộc vào server riêng hay Cloud Functions trả phí; tập trung trải nghiệm theo dõi đơn trực tuyến (Active Session).

---

## 3. Ràng Buộc Kỹ Thuật (Constraints)

1. **Ngôn ngữ & Nền tảng**:
   - Ngôn ngữ: Java 17, Android SDK (minSdk 24, targetSdk 34/37).
   - Build Tool: Gradle với **Kotlin DSL (`build.gradle.kts`)** và Version Catalog (`libs.versions.toml`).
   - Package Name: `com.fixnow.app` (khớp chính xác với `google-services.json`).
2. **Cơ sở dữ liệu & Xác thực**:
   - Firebase Authentication: Email & Password (gói Spark 50.000 MAUs miễn phí).
   - Cloud Firestore: Spark Free Tier (50.000 read/ngày, 20.000 write/ngày).
3. **Lưu trữ đa phương tiện**:
   - Cloudinary Android SDK (Upload preset không cần chữ ký - Unsigned Preset, gói miễn phí 25 GB).
4. **Bản đồ & Định vị**:
   - `FusedLocationProviderClient` (lấy tọa độ GPS).
   - `osmdroid` (OpenStreetMap) với cấu hình User-Agent hợp lệ, hoàn toàn miễn phí.
   - Android `ForegroundService` kết hợp thông báo liên tục (Persistent Notification) đảm bảo thợ cập nhật vị trí ổn định ngay cả khi chuyển sang Google Maps dẫn đường.
5. **AI Vision**:
   - Google Gemini 2.5 Flash qua Google AI Studio (miễn phí text/image/video).
   - OpenAI gpt-4o-mini Vision (chạy dự phòng khi cần).

---

## 4. Các Hướng Tiếp Cận Đã Cân Nhắc (Approaches)

### Tiếp cận 1: Triển khai theo từng Phase có kiểm thử độc lập (ĐƯỢC CHỌN)
- **Mô tả**: Bám sát 5 Phase của tài liệu thiết kế. Mỗi Phase tập trung vào một phân hệ (Setup & Models $\rightarrow$ Auth & Role Routing $\rightarrow$ AI Vision & Create Request $\rightarrow$ GeoFire Radar & Quoting $\rightarrow$ Tracking & Warranty), đồng thời biên dịch và kiểm thử ngay sau mỗi Phase.
- **Lý do chọn**: Giảm thiểu tối đa lỗi dồn tích, kiểm soát chặt chẽ việc tương thích thư viện trên Gradle Kotlin DSL và kiểm tra mapping Firestore schema Tiếng Việt ngay từ đầu.

### Tiếp cận 2: Tiếp cận UI-First (Dựng toàn bộ giao diện với dữ liệu giả lập trước)
- **Mô tả**: Tạo layout và Activity với mock data trước, sau đó nối Firebase và AI vào sau.
- **Lý do loại**: Tốn công refactor lại khi kết nối dữ liệu thật; binding dữ liệu Firestore tiếng Việt sẽ làm thay đổi cấu trúc Adapter và Model.

### Tiếp cận 3: Tiếp cận Monolithic (Sinh toàn bộ mã nguồn cùng lúc)
- **Mô tả**: Viết toàn bộ code trong một lượt.
- **Lý do loại**: Rất dễ gây lỗi biên dịch nghiêm trọng, khó cô lập lỗi và dễ cạn bộ nhớ ngữ cảnh.

---

## 5. Các Quyết Định Cụ Thể Của Người Dùng (User-Decided Specifications)

1. **Định dạng cấu hình Build**: Giữ nguyên **Gradle Kotlin DSL (`build.gradle.kts`)**, quản lý dependencies qua Kotlin DSL type-safe.
2. **Mô hình tìm thợ (Khớp lệnh)**: Áp dụng **Phương án A - Đấu thầu ngược phát sóng (Broadcast Reverse-Auction)**.
   - Khách đăng yêu cầu $\rightarrow$ hệ thống phát sóng tới tất cả thợ trong bán kính 5 km có chuyên môn phù hợp.
   - Các thợ gửi báo giá $\rightarrow$ khách hàng so sánh trên `RecyclerView` theo thời gian thực (giá, khoảng cách, ETA, số sao) và chọn 1 thợ phù hợp nhất để chốt đơn (`DA_CHOT`).
   - Các marker thợ trên bản đồ trang chủ đóng vai trò minh họa trực quan mật độ thợ đang trực tuyến quanh khu vực.
3. **Cơ chế thông báo**: Áp dụng **Phương án A - Tập trung phiên trực tuyến (Active Session)**.
   - Sử dụng Firestore `SnapshotListener` kết hợp phát chuông/rung và Snackbar/Toast trực tiếp trong ứng dụng khi có báo giá mới hoặc khi đơn chuyển trạng thái.
   - Tuyệt đối không cần thêm Cloud Functions hay dịch vụ push notification thứ ba nhằm đảm bảo 100% Zero-Cost.
4. **Cơ sở dữ liệu Tiếng Việt không dấu**:
   - **Tên Collections**:
     - `nguoi_dung`: Hồ sơ khách hàng, chủ trọ, thợ.
     - `yeu_cau_sua_chua`: Phiếu yêu cầu sửa chữa.
     - Subcollection `yeu_cau_sua_chua/{maYeuCau}/bao_gia`: Danh sách báo giá từ các thợ.
     - `bao_hanh_danh_gia`: Phiếu bảo hành điện tử và đánh giá sao sau khi nghiệm thu.
   - **Tên trường (Fields - `camelCase` Tiếng Việt không dấu)**:
     - `nguoi_dung`: `uid`, `hoTen`, `email`, `soDienThoai`, `anhDaiDien`, `vaiTro` (`"KHACH_HANG"`, `"CHU_TRO"`, `"THO"`), `trangThaiTrucTuyen`, `kyNang` (mảng: `DIEN`, `NUOC`, `DIEU_HOA`, `MAY_TINH`, `GIA_DUNG`), `gioiThieu`, `viDo`, `kinhDo`, `geohash`, `diemDanhGia`, `soDonHoanThanh`, `danhSachNhaTro` (danh sách đối tượng chứa `{tenNhaTro, diaChi, viDo, kinhDo, geohash}`), `ngayTao`.
     - `yeu_cau_sua_chua`: `maYeuCau`, `maKhachHang`, `tenKhachHang`, `soDienThoaiKhach`, `chuyenMon`, `moTaSuCo`, `danhSachAnh`, `videoUrl`, `viDo`, `kinhDo`, `geohash`, `diaChiText`, `thoiGianHen`, `chanDoanAi` (Map nhúng), `trangThai` (`"CHO_BAO_GIA"`, `"DA_CHOT"`, `"DANG_SUA"`, `"CHO_NGHIEM_THU"`, `"HOAN_THANH"`, `"DA_HUY"`), `maBaoGiaDuocChon`, `maThoDuocChon`, `tenThoDuocChon`, `soDienThoaiTho`, `giaThoaThuan`, `viDoThoHienTai`, `kinhDoThoHienTai`, `giaCuoiCung`, `danhSachAnhSauSua`, `soThangBaoHanh`, `dieuKhoanBaoHanh`, `ngayTao`, `ngayCapNhat`.
     - `bao_gia`: `maBaoGia`, `maYeuCau`, `maTho`, `tenTho`, `soDienThoaiTho`, `anhTho`, `diemDanhGiaTho`, `soDonThoHoanThanh`, `khoangCachKm`, `giaDeXuat`, `chiTietChiPhi`, `thoiGianDuKienPhut`, `trangThai` (`"CHO_DUYET"`, `"CHAP_NHAN"`, `"TU_CHOI"`), `ngayTao`.
     - `bao_hanh_danh_gia`: `maHoSo`, `maYeuCau`, `maKhachHang`, `maTho`, `tenTho`, `chuyenMon`, `tomTatSuCo`, `giaCuoiCung`, `danhSachAnhSauSua`, `soThangBaoHanh`, `dieuKhoanBaoHanh`, `ngayHetHanBaoHanh`, `soSaoDanhGia`, `nhanXet`, `ngayHoanThanh`.
5. **Thiết kế giao diện (UI)**: Sử dụng **MCP Stitch** để phác thảo các component và màn hình trực quan chuẩn trước khi tích hợp vào Android XML.
6. **Tệp cấu hình Firebase**: Đã có tệp `google-services.json` (Package: `com.fixnow.app`, Project: `fixnow-f5dd2`) tại máy người dùng để đưa vào `app/`.

---

## 6. Ma Trận Trạng Thái Đơn Hàng (State Machine) Chi Tiết

| Trạng thái (`trangThai`) | Tác nhân kích hoạt | Thao tác trên Firestore | Phản ứng giao diện (UI) |
| :--- | :--- | :--- | :--- |
| `CHO_BAO_GIA` | Khách hàng đăng yêu cầu | Tạo document trong `yeu_cau_sua_chua` với `trangThai = "CHO_BAO_GIA"` | Khách thấy màn hình chờ báo giá; thợ trong bán kính 5 km thấy đơn trên Radar và gửi báo giá vào subcollection `bao_gia` |
| `DA_CHOT` | Khách hàng bấm **Chốt thợ** trên 1 báo giá | Cập nhật `trangThai = "DA_CHOT"`, gán `maThoDuocChon`, `giaThoaThuan`, đổi báo giá sang `"CHAP_NHAN"` | Mở số điện thoại liên hệ 2 bên; hiển thị bản đồ theo dõi thợ di chuyển |
| `DANG_SUA` | Thợ tới nơi, bấm **Bắt đầu sửa chữa** | Cập nhật `trangThai = "DANG_SUA"`, `ngayCapNhat` | Tiến trình chuyển sang bước "Đang tiến hành sửa chữa" |
| `CHO_NGHIEM_THU` | Thợ sửa xong, tải ảnh kết quả, nhập số tháng bảo hành & bấm **Hoàn tất** | Cập nhật `trangThai = "CHO_NGHIEM_THU"`, lưu tạm `giaCuoiCung`, `danhSachAnhSauSua`, `soThangBaoHanh`, `dieuKhoanBaoHanh` vào đơn | Máy khách tự động bật hộp thoại **Nghiệm thu & Đánh giá sao** (`CompleteAndReviewDialog`) |
| `HOAN_THANH` | Khách hàng kiểm tra và bấm **Xác nhận nghiệm thu & Gửi đánh giá** | Chạy `Firestore.runTransaction()`: cập nhật `trangThai = "HOAN_THANH"`, tạo bản ghi vào `bao_hanh_danh_gia`, tính lại `diemDanhGia` và `soDonHoanThanh` của thợ | Đơn hoàn tất, hiển thị Phiếu bảo hành điện tử có đếm ngược ngày còn hạn |
| `DA_HUY` | Khách hủy đơn trước khi thợ bắt đầu sửa | Cập nhật `trangThai = "DA_HUY"` | Đơn đóng lại, dừng các listener định vị |

---

## 7. Lộ Trình 5 Phase Triển Khai (Roadmap)

| Giai đoạn | Nội dung chính | Tiêu chí nghiệm thu |
| :--- | :--- | :--- |
| **Phase 1: Setup & Data Layer** | Chép `google-services.json`, đổi package sang `com.fixnow.app`, cấu hình Kotlin DSL, khai báo quyền AndroidManifest, tạo các Model POJO tiếng Việt, Room Database và `Constants`. | Chạy `./gradlew assembleDebug` thành công (`BUILD SUCCESSFUL`). Các Model mapping đúng schema Firestore. |
| **Phase 2: Auth & Role Routing** | Thiết lập Firebase Auth (Email/Password), màn hình Đăng ký/Đăng nhập, chọn vai trò và lưu thông tin vào `nguoi_dung`, điều hướng theo vai trò. | Đăng ký tài khoản mới thành công, tạo đúng document trong `nguoi_dung`, mở đúng màn hình chính tương ứng. |
| **Phase 3: AI Vision & Tạo Yêu Cầu** | Nén ảnh, tải lên Cloudinary, gọi REST API Gemini/OpenAI phân tích sự cố và trả về khoảng giá VNĐ; màn hình Tạo yêu cầu sửa chữa. | Chụp ảnh hoặc chọn ảnh $\rightarrow$ AI trả về kết quả JSON hợp lệ trong 2-4 giây $\rightarrow$ Bấm tạo yêu cầu lưu thành công vào `yeu_cau_sua_chua`. |
| **Phase 4: GeoFire Radar & Báo Giá** | Tích hợp bản đồ `osmdroid`, thuật toán GeoFire quét đơn/thợ trong bán kính 5 km, thợ gửi báo giá, khách hàng nhận báo giá realtime và chốt thợ. | Thợ thấy đơn quanh khu vực đúng chuyên môn; khách thấy báo giá xuất hiện theo thời gian thực; khách bấm chốt chuyển trạng thái đơn sang `DA_CHOT`. |
| **Phase 5: Tracking, Nghiệm Thu & Bảo Hành** | Theo dõi vị trí thợ di chuyển qua `ForegroundService`, chuyển trạng thái `DANG_SUA` $\rightarrow$ `CHO_NGHIEM_THU` $\rightarrow$ `HOAN_THANH`, nghiệm thu chấm sao bằng Transaction; lưu phiếu bảo hành vào Room. | Điểm sao và số đơn của thợ tự động cập nhật chính xác; phiếu bảo hành hiển thị ngày hết hạn và tra cứu được khi không có mạng. |

---

## 8. Những Chi Tiết Kỹ Thuật Dành Cho Lập Trình Viên (Left to the Builder)

- Định nghĩa vector drawable và layout XML chuẩn Material Design 3.
- Cấu hình OkHttp Logging Interceptor cho môi trường Debug.
- Xử lý các ngoại lệ mạng và lỗi mất kết nối bằng Snackbar/Toast tiếng Việt.
- Cơ chế tự giải phóng `ListenerRegistration` của Firestore trong `onStop()` để bảo toàn hạn mức gói Spark.
