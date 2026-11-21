package com.fixnow.app.data.model;

import androidx.annotation.Keep;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Keep
public class YeuCauSuaChua implements Serializable {
    private String maYeuCau;
    private String maKhachHang;
    private String tenKhachHang;
    private String soDienThoaiKhach;
    private String chuyenMon;
    private String moTaSuCo;
    private List<String> danhSachAnh;
    private String videoUrl;
    private double viDo;
    private double kinhDo;
    private String geohash;
    private String diaChiText;
    private String thoiGianHen;
    private KetQuaChanDoanAi chanDoanAi;
    private String trangThai; // CHO_BAO_GIA, DA_CHOT, DANG_SUA, CHO_NGHIEM_THU, HOAN_THANH, DA_HUY
    private String maBaoGiaDuocChon;
    private String maThoDuocChon;
    private String tenThoDuocChon;
    private String soDienThoaiTho;
    private long giaThoaThuan;
    private double viDoThoHienTai;
    private double kinhDoThoHienTai;
    private long giaCuoiCung;
    private List<String> danhSachAnhSauSua;
    private int soThangBaoHanh;
    private String dieuKhoanBaoHanh;
    private long ngayTao;
    private long ngayCapNhat;

    public YeuCauSuaChua() {
        // No-arg constructor for Firestore deserialization
        this.danhSachAnh = new ArrayList<>();
        this.danhSachAnhSauSua = new ArrayList<>();
    }

    public String getMaYeuCau() {
        return maYeuCau;
    }

    public void setMaYeuCau(String maYeuCau) {
        this.maYeuCau = maYeuCau;
    }

    public String getMaKhachHang() {
        return maKhachHang;
    }

    public void setMaKhachHang(String maKhachHang) {
        this.maKhachHang = maKhachHang;
    }

    public String getTenKhachHang() {
        return tenKhachHang;
    }

    public void setTenKhachHang(String tenKhachHang) {
        this.tenKhachHang = tenKhachHang;
    }

    public String getSoDienThoaiKhach() {
        return soDienThoaiKhach;
    }

    public void setSoDienThoaiKhach(String soDienThoaiKhach) {
        this.soDienThoaiKhach = soDienThoaiKhach;
    }

    public String getChuyenMon() {
        return chuyenMon;
    }

    public void setChuyenMon(String chuyenMon) {
        this.chuyenMon = chuyenMon;
    }

    public String getMoTaSuCo() {
        return moTaSuCo;
    }

    public void setMoTaSuCo(String moTaSuCo) {
        this.moTaSuCo = moTaSuCo;
    }

    public List<String> getDanhSachAnh() {
        return danhSachAnh;
    }

    public void setDanhSachAnh(List<String> danhSachAnh) {
        this.danhSachAnh = danhSachAnh;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public double getViDo() {
        return viDo;
    }

    public void setViDo(double viDo) {
        this.viDo = viDo;
    }

    public double getKinhDo() {
        return kinhDo;
    }

    public void setKinhDo(double kinhDo) {
        this.kinhDo = kinhDo;
    }

    public String getGeohash() {
        return geohash;
    }

    public void setGeohash(String geohash) {
        this.geohash = geohash;
    }

    public String getDiaChiText() {
        return diaChiText;
    }

    public void setDiaChiText(String diaChiText) {
        this.diaChiText = diaChiText;
    }

    public String getThoiGianHen() {
        return thoiGianHen;
    }

    public void setThoiGianHen(String thoiGianHen) {
        this.thoiGianHen = thoiGianHen;
    }

    public KetQuaChanDoanAi getChanDoanAi() {
        return chanDoanAi;
    }

    public void setChanDoanAi(KetQuaChanDoanAi chanDoanAi) {
        this.chanDoanAi = chanDoanAi;
    }

    public String getTrangThai() {
        return trangThai;
    }

    public void setTrangThai(String trangThai) {
        this.trangThai = trangThai;
    }

    public String getMaBaoGiaDuocChon() {
        return maBaoGiaDuocChon;
    }

    public void setMaBaoGiaDuocChon(String maBaoGiaDuocChon) {
        this.maBaoGiaDuocChon = maBaoGiaDuocChon;
    }

    public String getMaThoDuocChon() {
        return maThoDuocChon;
    }

    public void setMaThoDuocChon(String maThoDuocChon) {
        this.maThoDuocChon = maThoDuocChon;
    }

    public String getTenThoDuocChon() {
        return tenThoDuocChon;
    }

    public void setTenThoDuocChon(String tenThoDuocChon) {
        this.tenThoDuocChon = tenThoDuocChon;
    }

    public String getSoDienThoaiTho() {
        return soDienThoaiTho;
    }

    public void setSoDienThoaiTho(String soDienThoaiTho) {
        this.soDienThoaiTho = soDienThoaiTho;
    }

    public long getGiaThoaThuan() {
        return giaThoaThuan;
    }

    public void setGiaThoaThuan(long giaThoaThuan) {
        this.giaThoaThuan = giaThoaThuan;
    }

    public double getViDoThoHienTai() {
        return viDoThoHienTai;
    }

    public void setViDoThoHienTai(double viDoThoHienTai) {
        this.viDoThoHienTai = viDoThoHienTai;
    }

    public double getKinhDoThoHienTai() {
        return kinhDoThoHienTai;
    }

    public void setKinhDoThoHienTai(double kinhDoThoHienTai) {
        this.kinhDoThoHienTai = kinhDoThoHienTai;
    }

    public long getGiaCuoiCung() {
        return giaCuoiCung;
    }

    public void setGiaCuoiCung(long giaCuoiCung) {
        this.giaCuoiCung = giaCuoiCung;
    }

    public List<String> getDanhSachAnhSauSua() {
        return danhSachAnhSauSua;
    }

    public void setDanhSachAnhSauSua(List<String> danhSachAnhSauSua) {
        this.danhSachAnhSauSua = danhSachAnhSauSua;
    }

    public int getSoThangBaoHanh() {
        return soThangBaoHanh;
    }

    public void setSoThangBaoHanh(int soThangBaoHanh) {
        this.soThangBaoHanh = soThangBaoHanh;
    }

    public String getDieuKhoanBaoHanh() {
        return dieuKhoanBaoHanh;
    }

    public void setDieuKhoanBaoHanh(String dieuKhoanBaoHanh) {
        this.dieuKhoanBaoHanh = dieuKhoanBaoHanh;
    }

    public long getNgayTao() {
        return ngayTao;
    }

    public void setNgayTao(long ngayTao) {
        this.ngayTao = ngayTao;
    }

    public long getNgayCapNhat() {
        return ngayCapNhat;
    }

    public void setNgayCapNhat(long ngayCapNhat) {
        this.ngayCapNhat = ngayCapNhat;
    }
}
