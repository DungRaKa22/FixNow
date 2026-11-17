package com.fixnow.app.data.model;

import com.fixnow.app.utils.Constants;
import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ModelMappingTest {

    private Gson gson;

    @Before
    public void setUp() {
        gson = new Gson();
    }

    @Test
    public void testConstants() {
        assertEquals("nguoi_dung", Constants.COLLECTION_NGUOI_DUNG);
        assertEquals("yeu_cau_sua_chua", Constants.COLLECTION_YEU_CAU);
        assertEquals("bao_gia", Constants.SUB_COLLECTION_BAO_GIA);
        assertEquals("bao_hanh_danh_gia", Constants.COLLECTION_BAO_HANH);

        assertEquals("KHACH_HANG", Constants.ROLE_KHACH_HANG);
        assertEquals("CHU_TRO", Constants.ROLE_CHU_TRO);
        assertEquals("THO", Constants.ROLE_THO);

        assertEquals("DIEN", Constants.CAT_DIEN);
        assertEquals("NUOC", Constants.CAT_NUOC);
        assertEquals("DIEU_HOA", Constants.CAT_DIEU_HOA);
        assertEquals("MAY_TINH", Constants.CAT_MAY_TINH);
        assertEquals("GIA_DUNG", Constants.CAT_GIA_DUNG);

        assertEquals("CHO_BAO_GIA", Constants.STATUS_CHO_BAO_GIA);
        assertEquals("DA_CHOT", Constants.STATUS_DA_CHOT);
        assertEquals("DANG_SUA", Constants.STATUS_DANG_SUA);
        assertEquals("CHO_NGHIEM_THU", Constants.STATUS_CHO_NGHIEM_THU);
        assertEquals("HOAN_THANH", Constants.STATUS_HOAN_THANH);
        assertEquals("DA_HUY", Constants.STATUS_DA_HUY);

        assertEquals("CHO_DUYET", Constants.QUOTE_CHO_DUYET);
        assertEquals("CHAP_NHAN", Constants.QUOTE_CHAP_NHAN);
        assertEquals("TU_CHOI", Constants.QUOTE_TU_CHOI);
    }

    @Test
    public void testNguoiDungMapping() {
        NguoiDung user = new NguoiDung();
        user.setUid("user_123");
        user.setHoTen("Nguyen Van A");
        user.setEmail("a@example.com");
        user.setSoDienThoai("0901234567");
        user.setVaiTro(Constants.ROLE_THO);
        user.setTrangThaiTrucTuyen(true);
        user.setKyNang(Collections.singletonList(Constants.CAT_DIEN));
        user.setViDo(10.762622);
        user.setKinhDo(106.660172);
        user.setGeohash("w4rqp");
        user.setDiemDanhGia(4.8);
        user.setSoDonHoanThanh(15);
        user.setNgayTao(System.currentTimeMillis());

        NhaTro nhaTro = new NhaTro("Ký túc xá A", "123 Đường B", 10.76, 106.66, "w4rqp");
        List<NhaTro> listTro = new ArrayList<>();
        listTro.add(nhaTro);
        user.setDanhSachNhaTro(listTro);

        String json = gson.toJson(user);
        assertNotNull(json);

        NguoiDung deserialized = gson.fromJson(json, NguoiDung.class);
        assertEquals("user_123", deserialized.getUid());
        assertEquals("Nguyen Van A", deserialized.getHoTen());
        assertEquals(Constants.ROLE_THO, deserialized.getVaiTro());
        assertTrue(deserialized.isTrangThaiTrucTuyen());
        assertEquals(1, deserialized.getDanhSachNhaTro().size());
        assertEquals("Ký túc xá A", deserialized.getDanhSachNhaTro().get(0).getTenNhaTro());
    }

    @Test
    public void testYeuCauSuaChuaMapping() {
        YeuCauSuaChua request = new YeuCauSuaChua();
        request.setMaYeuCau("req_999");
        request.setMaKhachHang("user_123");
        request.setTenKhachHang("Nguyen Van A");
        request.setSoDienThoaiKhach("0901234567");
        request.setChuyenMon(Constants.CAT_DIEN);
        request.setMoTaSuCo("Cháy aptomat tổng");
        request.setDanhSachAnh(Collections.singletonList("https://cloudinary.com/img1.jpg"));
        request.setViDo(10.762622);
        request.setKinhDo(106.660172);
        request.setGeohash("w4rqp");
        request.setDiaChiText("Phòng 102, Nhà trọ 123");
        request.setTrangThai(Constants.STATUS_CHO_BAO_GIA);

        KetQuaChanDoanAi aiResult = new KetQuaChanDoanAi();
        aiResult.setValidIssue(true);
        aiResult.setCategoryCode(Constants.CAT_DIEN);
        aiResult.setDetectedIssue("Chập aptomat chịu tải quá mức");
        aiResult.setSeverity("CAO");
        aiResult.setEstimatedMinPrice(150000);
        aiResult.setEstimatedMaxPrice(250000);
        aiResult.setPriceExplanation("Thay aptomat 32A và kiểm tra dây");
        aiResult.setRecommendedSkills(Collections.singletonList(Constants.CAT_DIEN));
        aiResult.setSafetyAdvice("Ngắt cầu dao chính ngay lập tức");

        request.setChanDoanAi(aiResult);

        String json = gson.toJson(request);
        assertNotNull(json);

        YeuCauSuaChua deserialized = gson.fromJson(json, YeuCauSuaChua.class);
        assertEquals("req_999", deserialized.getMaYeuCau());
        assertEquals(Constants.STATUS_CHO_BAO_GIA, deserialized.getTrangThai());
        assertNotNull(deserialized.getChanDoanAi());
        assertEquals("CAO", deserialized.getChanDoanAi().getSeverity());
        assertEquals(150000, deserialized.getChanDoanAi().getEstimatedMinPrice());
    }

    @Test
    public void testBaoGiaMapping() {
        BaoGia quote = new BaoGia();
        quote.setMaBaoGia("quote_001");
        quote.setMaYeuCau("req_999");
        quote.setMaTho("tho_888");
        quote.setTenTho("Tran Van B");
        quote.setSoDienThoaiTho("0912345678");
        quote.setKhoangCachKm(1.5);
        quote.setGiaDeXuat(200000);
        quote.setChiTietChiPhi("Công thay 100k + Aptomat Panasonic 100k");
        quote.setThoiGianDuKienPhut(25);
        quote.setTrangThai(Constants.QUOTE_CHO_DUYET);

        String json = gson.toJson(quote);
        assertNotNull(json);

        BaoGia deserialized = gson.fromJson(json, BaoGia.class);
        assertEquals("quote_001", deserialized.getMaBaoGia());
        assertEquals(200000, deserialized.getGiaDeXuat());
        assertEquals(Constants.QUOTE_CHO_DUYET, deserialized.getTrangThai());
    }

    @Test
    public void testBaoHanhDanhGiaMapping() {
        BaoHanhDanhGia warranty = new BaoHanhDanhGia();
        warranty.setMaHoSo("warranty_001");
        warranty.setMaYeuCau("req_999");
        warranty.setMaKhachHang("user_123");
        warranty.setMaTho("tho_888");
        warranty.setTenTho("Tran Van B");
        warranty.setChuyenMon(Constants.CAT_DIEN);
        warranty.setTomTatSuCo("Thay aptomat 32A");
        warranty.setGiaCuoiCung(200000);
        warranty.setSoThangBaoHanh(6);
        warranty.setDieuKhoanBaoHanh("Bảo hành 1 đổi 1 aptomat trong 6 tháng nếu chập cháy");
        warranty.setSoSaoDanhGia(5.0f);
        warranty.setNhanXet("Thợ đến nhanh, sửa nhiệt tình chu đáo");
        warranty.setNgayHoanThanh(System.currentTimeMillis());

        String json = gson.toJson(warranty);
        assertNotNull(json);

        BaoHanhDanhGia deserialized = gson.fromJson(json, BaoHanhDanhGia.class);
        assertEquals("warranty_001", deserialized.getMaHoSo());
        assertEquals(6, deserialized.getSoThangBaoHanh());
        assertEquals(5.0f, deserialized.getSoSaoDanhGia(), 0.01f);
    }
}
