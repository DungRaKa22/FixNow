package com.fixnow.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.firestore.Exclude;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Keep
public class NguoiDung implements Serializable {
    private String uid;
    private String hoTen;
    private String email;
    private String soDienThoai;
    private String anhDaiDien;
    private String vaiTro; // "KHACH_HANG", "CHU_TRO", "THO"
    private boolean trangThaiTrucTuyen;
    private List<String> kyNang;
    private String gioiThieu;
    private String diaChiGoc;
    private double viDo;
    private double kinhDo;
    private String geohash;
    private double diemDanhGia;
    private int soDonHoanThanh;
    private List<NhaTro> danhSachNhaTro;
    private long ngayTao;

    public NguoiDung() {
        // No-arg constructor for Firestore deserialization
        this.kyNang = new ArrayList<>();
        this.danhSachNhaTro = new ArrayList<>();
        this.diaChiGoc = "";
    }

    public NguoiDung(String uid, String hoTen, String email, String soDienThoai, String anhDaiDien,
                     String vaiTro, boolean trangThaiTrucTuyen, List<String> kyNang, String gioiThieu,
                     double viDo, double kinhDo, String geohash, double diemDanhGia, int soDonHoanThanh,
                     List<NhaTro> danhSachNhaTro, long ngayTao) {
        this(uid, hoTen, email, soDienThoai, anhDaiDien, vaiTro, trangThaiTrucTuyen, kyNang, gioiThieu,
                "", viDo, kinhDo, geohash, diemDanhGia, soDonHoanThanh, danhSachNhaTro, ngayTao);
    }

    public NguoiDung(String uid, String hoTen, String email, String soDienThoai, String anhDaiDien,
                     String vaiTro, boolean trangThaiTrucTuyen, List<String> kyNang, String gioiThieu,
                     String diaChiGoc, double viDo, double kinhDo, String geohash, double diemDanhGia,
                     int soDonHoanThanh, List<NhaTro> danhSachNhaTro, long ngayTao) {
        this.uid = uid;
        this.hoTen = hoTen;
        this.email = email;
        this.soDienThoai = soDienThoai;
        this.anhDaiDien = anhDaiDien;
        this.vaiTro = vaiTro;
        this.trangThaiTrucTuyen = trangThaiTrucTuyen;
        this.kyNang = kyNang != null ? kyNang : new ArrayList<>();
        this.gioiThieu = gioiThieu;
        this.diaChiGoc = diaChiGoc != null ? diaChiGoc : "";
        this.viDo = viDo;
        this.kinhDo = kinhDo;
        this.geohash = geohash;
        this.diemDanhGia = diemDanhGia;
        this.soDonHoanThanh = soDonHoanThanh;
        this.danhSachNhaTro = danhSachNhaTro != null ? danhSachNhaTro : new ArrayList<>();
        this.ngayTao = ngayTao;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getHoTen() {
        return hoTen;
    }

    public void setHoTen(String hoTen) {
        this.hoTen = hoTen;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getSoDienThoai() {
        return soDienThoai;
    }

    public void setSoDienThoai(String soDienThoai) {
        this.soDienThoai = soDienThoai;
    }

    public String getAnhDaiDien() {
        return anhDaiDien;
    }

    public void setAnhDaiDien(String anhDaiDien) {
        this.anhDaiDien = anhDaiDien;
    }

    public String getVaiTro() {
        return vaiTro;
    }

    public void setVaiTro(String vaiTro) {
        this.vaiTro = vaiTro;
    }

    public boolean isTrangThaiTrucTuyen() {
        return trangThaiTrucTuyen;
    }

    public void setTrangThaiTrucTuyen(boolean trangThaiTrucTuyen) {
        this.trangThaiTrucTuyen = trangThaiTrucTuyen;
    }

    public List<String> getKyNang() {
        return kyNang;
    }

    public void setKyNang(List<String> kyNang) {
        this.kyNang = kyNang;
    }

    public String getGioiThieu() {
        return gioiThieu;
    }

    public void setGioiThieu(String gioiThieu) {
        this.gioiThieu = gioiThieu;
    }

    public String getDiaChiGoc() {
        return diaChiGoc;
    }

    public void setDiaChiGoc(String diaChiGoc) {
        this.diaChiGoc = diaChiGoc;
    }

    @Exclude
    public boolean hasValidBaseCoordinates() {
        return (viDo != 0.0 || kinhDo != 0.0)
                && viDo >= -90.0 && viDo <= 90.0
                && kinhDo >= -180.0 && kinhDo <= 180.0;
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

    public double getDiemDanhGia() {
        return diemDanhGia;
    }

    public void setDiemDanhGia(double diemDanhGia) {
        this.diemDanhGia = diemDanhGia;
    }

    public int getSoDonHoanThanh() {
        return soDonHoanThanh;
    }

    public void setSoDonHoanThanh(int soDonHoanThanh) {
        this.soDonHoanThanh = soDonHoanThanh;
    }

    public List<NhaTro> getDanhSachNhaTro() {
        return danhSachNhaTro;
    }

    public void setDanhSachNhaTro(List<NhaTro> danhSachNhaTro) {
        this.danhSachNhaTro = danhSachNhaTro;
    }

    public long getNgayTao() {
        return ngayTao;
    }

    public void setNgayTao(long ngayTao) {
        this.ngayTao = ngayTao;
    }
}
