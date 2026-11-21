# Mô Tả Dự Án FixNow Vietnam (Project Overview)

## 1. Mục Đích & Giá Trị Cốt Lõi

**FixNow** là ứng dụng di động Android kết nối trực tiếp hộ gia đình, sinh viên thuê trọ và chủ nhà trọ với đội ngũ thợ sửa chữa dân dụng tại địa phương (**Điện**, **Nước**, **Điều hòa**, **Máy tính**, **Gia dụng**).

Ba trụ cột giải quyết bài toán thực tế tại đô thị Việt Nam:
1. **Minh bạch chi phí bằng Vision AI trước khi gọi thợ**: Người dùng chụp ảnh hỏng hóc, AI chẩn đoán sự cố, đưa ra cảnh báo an toàn khẩn cấp và **neo khung giá tham chiếu thị trường (VNĐ)** để chống tình trạng đội giá / chặt chém.
2. **Đấu thầu ngược phát sóng 5 km (Broadcast Reverse-Auction)**: Yêu cầu được phát tới các thợ có chuyên môn phù hợp trong bán kính 5 km; khách hàng so sánh trực tiếp giá chào, khoảng cách, ETA, điểm sao (kèm cảnh báo đỏ tự động nếu thợ báo vượt $>1.3\times$ trần AI) và chủ động chốt thợ.
3. **Theo dõi trực tiếp & Bảo hành điện tử Offline**: Định vị GPS thợ đang di chuyển trên bản đồ OpenStreetMap, nghiệm thu đánh giá sao bằng Firestore Transaction và lưu trữ chứng nhận bảo hành điện tử xuống Room Database để tra cứu không cần mạng.

---

## 2. Phân Quyền 3 Vai Trò Người Dùng

| Mã vai trò | Đối tượng | Trải nghiệm chính trong ứng dụng |
| :--- | :--- | :--- |
| `KHACH_HANG` | Cá nhân, hộ gia đình, sinh viên ở trọ | Chụp ảnh quét AI, chọn 5 danh mục sửa chữa, phát sóng tìm thợ 5 km, so sánh báo giá realtime, theo dõi thợ trên bản đồ, nghiệm thu & lưu sổ bảo hành offline. |
| `CHU_TRO` | Chủ nhà trọ, quản lý căn hộ dịch vụ | Toàn bộ tính năng của `KHACH_HANG` cộng thêm **Thẻ Quản Lý Khu Trọ** ngay trên trang chủ: lưu nhiều cơ sở trọ (`danhSachNhaTro`) và chọn nhanh cơ sở đang hỏng để tự điền địa chỉ/tọa độ khi tạo đơn. |
| `THO` | Thợ sửa chữa tự do / kỹ thuật viên | Bật/tắt trạng thái trực tuyến, quét đơn `CHO_BAO_GIA` quanh 5 km theo kỹ năng đăng ký, nhận tư vấn giá realtime từ FixBot khi nhập báo giá, chạy dịch vụ định vị ngầm khi tới nhà khách, chụp ảnh sau sửa và phát hành bảo hành điện tử. |

---

## 3. Vòng Đời Trạng Thái Đơn Sửa Chữa (State Machine)

```text
CHO_BAO_GIA ──(Khách chốt 1 báo giá)──► DA_CHOT ──(Thợ bấm bắt đầu sửa)──► DANG_SUA
     │                                                                        │
 (Khách hủy)                                                    (Thợ chụp ảnh & nhập bảo hành)
     ▼                                                                        ▼
  DA_HUY                                                               CHO_NGHIEM_THU
                                                                              │
                                                        (Khách chấm sao & xác nhận Transaction)
                                                                              ▼
                                                                         HOAN_THANH
```

* **`CHO_BAO_GIA`**: Đơn mới tạo, hiển thị trên Radar thợ trong bán kính 5 km; các thợ nộp báo giá vào subcollection `bao_gia`.
* **`DA_CHOT`**: Khách chọn thợ qua Firestore Transaction (`RepairRepository.acceptQuotation`), khóa sang báo giá `CHAP_NHAN`, mở nút gọi điện `ACTION_DIAL` và bật `TrackingForegroundService` đẩy tọa độ thợ lên đơn.
* **`DANG_SUA`**: Thợ đã tới nơi và đang thi công.
* **`CHO_NGHIEM_THU`**: Thợ hoàn thành, tải ảnh sau sửa, nhập chi phí cuối và số tháng bảo hành (`1 / 3 / 6 / 12` tháng). Máy khách tự bật `CompleteAndReviewDialog`.
* **`HOAN_THANH`**: `ReviewWarrantyRepository.completeJobAndReviewTransaction` cập nhật điểm sao trung bình + tổng đơn của thợ, đổi trạng thái đơn và sinh bản ghi `bao_hanh_danh_gia` đồng bộ xuống Room DB.
* **`DA_HUY`**: Khách hủy đơn khi còn ở giai đoạn `CHO_BAO_GIA`.

---

## 4. Cấu Trúc Cơ Sở Dữ Liệu Cloud Firestore (Tiếng Việt Không Dấu)

* **`nguoi_dung/{uid}`**: `uid`, `hoTen`, `email`, `soDienThoai`, `anhDaiDien`, `vaiTro`, `trangThaiTrucTuyen`, `kyNang` (`DIEN`, `NUOC`, `DIEU_HOA`, `MAY_TINH`, `GIA_DUNG`), `gioiThieu`, `viDo`, `kinhDo`, `geohash`, `diemDanhGia`, `soDonHoanThanh`, `danhSachNhaTro` (`[{tenNhaTro, diaChi, viDo, kinhDo, geohash}]`), `ngayTao`.
* **`yeu_cau_sua_chua/{maYeuCau}`**: `maYeuCau`, `maKhachHang`, `tenKhachHang`, `soDienThoaiKhach`, `chuyenMon`, `moTaSuCo`, `danhSachAnh`, `videoUrl`, `viDo`, `kinhDo`, `geohash`, `diaChiText`, `thoiGianHen`, `chanDoanAi` (`KetQuaChanDoanAi`), `trangThai`, `maBaoGiaDuocChon`, `maThoDuocChon`, `tenThoDuocChon`, `soDienThoaiTho`, `giaThoaThuan`, `viDoThoHienTai`, `kinhDoThoHienTai`, `giaCuoiCung`, `danhSachAnhSauSua`, `soThangBaoHanh`, `dieuKhoanBaoHanh`, `ngayTao`, `ngayCapNhat`.
  * **Subcollection `bao_gia/{maBaoGia}`**: `maBaoGia`, `maYeuCau`, `maTho`, `tenTho`, `soDienThoaiTho`, `anhTho`, `diemDanhGiaTho`, `soDonThoHoanThanh`, `khoangCachKm`, `giaDeXuat`, `chiTietChiPhi`, `thoiGianDuKienPhut`, `trangThai` (`CHO_DUYET`, `CHAP_NHAN`, `TU_CHOI`), `ngayTao`.
* **`bao_hanh_danh_gia/{maHoSo}`** *(đồng thời là Room `@Entity`)*: `maHoSo`, `maYeuCau`, `maKhachHang`, `maTho`, `tenTho`, `chuyenMon`, `tomTatSuCo`, `giaCuoiCung`, `danhSachAnhSauSua`, `soThangBaoHanh`, `dieuKhoanBaoHanh`, `ngayHetHanBaoHanh`, `soSaoDanhGia`, `nhanXet`, `ngayHoanThanh`.

---

## 5. Hệ Thống Giao Diện & Linh Vật "Thợ Nhí FixBot"

* **Ngôn ngữ thiết kế**: Material Design 3 Expressive (khóa Light Mode sáng sủa `#F9F9FF`), cặp màu thương hiệu **Xanh Thợ Chuyên Nghiệp (`#00378D`)** – **Cam Cứu Hộ (`#FB6D00`)** – **Xanh Bảo Chứng (`#00897B`)**, font chuẩn trên Stitch `Be Vietnam Pro`.
* **Linh vật Thợ Nhí FixBot**: Robot kỹ sư mini đội mũ bảo hộ cam đính tia chớp, mặt kính LED tối `#0B192C` biểu cảm qua 5 `VectorDrawable` (`120dp × 112dp`):
  1. `ic_mascot_fixbot_wave.xml`: Chào đón ở màn Đăng nhập/Đăng ký & thẻ Chủ nhà trọ.
  2. `ic_mascot_fixbot_scan.xml`: Quét Vision AI trên Hero Banner, màn Tạo đơn & thẻ tham chiếu AI.
  3. `ic_mascot_fixbot_radar.xml`: Phát sóng tìm thợ 5 km (kèm hiệu ứng pulse) trên màn Chờ báo giá & Radar thợ.
  4. `ic_mascot_fixbot_alert.xml`: Cảnh báo an toàn khẩn cấp & cảnh báo đỏ khi giá báo vượt $>1.3\times$ trần AI.
  5. `ic_mascot_fixbot_warranty.xml`: Bảo chứng trên Chứng nhận bảo hành điện tử & hộp thoại Nghiệm thu 5★.

---

## 6. Sơ Đồ Cấu Trúc Mã Nguồn Chính

```text
Fixnow/
├── app/
│   ├── build.gradle.kts
│   ├── google-services.json
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/fixnow/app/
│       │   │   ├── FixNowApplication.java
│       │   │   ├── data/
│       │   │   │   ├── local/        # FixNowDatabase, BaoHanhDao, Converters
│       │   │   │   ├── model/        # 6 POJOs (NguoiDung, NhaTro, YeuCauSuaChua, BaoGia, ...)
│       │   │   │   ├── remote/ai/    # AiProviderManager, GeminiVisionClient, OpenAiVisionClient, AiResponseParser
│       │   │   │   ├── remote/media/ # MediaCompressor, CloudinaryUploader
│       │   │   │   └── repository/   # Auth, Repair, GeoTechnician, ReviewWarranty Repositories
│       │   │   ├── service/          # TrackingForegroundService (GPS location updates)
│       │   │   ├── ui/
│       │   │   │   ├── auth/         # LoginActivity, RegisterRoleActivity
│       │   │   │   ├── customer/     # CustomerMain, CreateRequest, RequestTracking, WarrantyHistory, CompleteAndReviewDialog
│       │   │   │   ├── technician/   # TechnicianMain, NearbyJobAdapter, JobDetailQuote, ActiveJobProgress
│       │   │   │   ├── adapter/      # BaoGiaAdapter, WarrantyHistoryAdapter
│       │   │   │   └── viewmodel/    # 10 MVVM ViewModels (Login, RegisterRole, CustomerMain, CreateRequest, RequestTracking, TechnicianMain, JobDetailQuote, ActiveJobProgress, WarrantyHistory, CompleteReview)
│       │   │   └── utils/            # Constants, LocationHelper, OsmMapHelper, FixBotFeedbackHelper
│       │   └── res/                  # values/, values-night/, drawable/ (30+ vectors & shapes), layout/, menu/, xml/
│       ├── androidTest/java/com/fixnow/app/ # 5 Espresso UI test suites + ExampleInstrumentedTest
│       └── test/java/com/fixnow/app/ # 21 JUnit4 test suites (81 unit tests)
├── docs/
│   ├── superpowers/                  # Design specs & Implementation plans
│   └── ui/                           # fixnow-stitch-design-system.md & stitch-screens/ (5 HTMLs + 5 PNGs)
└── memory/                           # Project memory (.md)
```
