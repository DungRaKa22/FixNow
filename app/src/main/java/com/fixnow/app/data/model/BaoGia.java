package com.fixnow.app.data.model;

import androidx.annotation.Keep;

import java.io.Serializable;

@Keep
public class BaoGia implements Serializable {
    private String maBaoGia;
    private String maYeuCau;
    private String maTho;
    private String tenTho;
    private String soDienThoaiTho;
    private String anhTho;
    private double diemDanhGiaTho;
    private int soDonThoHoanThanh;
    private double khoangCachKm;
    private long giaDeXuat;
    private String chiTietChiPhi;
    private int thoiGianDuKienPhut;
    private String trangThai; // CHO_DUYET, CHAP_NHAN, TU_CHOI
    private long ngayTao;

    public BaoGia() {
        // No-arg constructor for Firestore deserialization
    }

    public BaoGia(String maBaoGia, String maYeuCau, String maTho, String tenTho,
                  String soDienThoaiTho, String anhTho, double diemDanhGiaTho,
                  int soDonThoHoanThanh, double khoangCachKm, long giaDeXuat,
                  String chiTietChiPhi, int thoiGianDuKienPhut, String trangThai, long ngayTao) {
        this.maBaoGia = maBaoGia;
        this.maYeuCau = maYeuCau;
        this.maTho = maTho;
        this.tenTho = tenTho;
        this.soDienThoaiTho = soDienThoaiTho;
        this.anhTho = anhTho;
        this.diemDanhGiaTho = diemDanhGiaTho;
        this.soDonThoHoanThanh = soDonThoHoanThanh;
        this.khoangCachKm = khoangCachKm;
        this.giaDeXuat = giaDeXuat;
        this.chiTietChiPhi = chiTietChiPhi;
        this.thoiGianDuKienPhut = thoiGianDuKienPhut;
        this.trangThai = trangThai;
        this.ngayTao = ngayTao;
    }

    public String getMaBaoGia() {
        return maBaoGia;
    }

    public void setMaBaoGia(String maBaoGia) {
        this.maBaoGia = maBaoGia;
    }

    public String getMaYeuCau() {
        return maYeuCau;
    }

    public void setMaYeuCau(String maYeuCau) {
        this.maYeuCau = maYeuCau;
    }

    public String getMaTho() {
        return maTho;
    }

    public void setMaTho(String maTho) {
        this.maTho = maTho;
    }

    public String getTenTho() {
        return tenTho;
    }

    public void setTenTho(String tenTho) {
        this.tenTho = tenTho;
    }

    public String getSoDienThoaiTho() {
        return soDienThoaiTho;
    }

    public void setSoDienThoaiTho(String soDienThoaiTho) {
        this.soDienThoaiTho = soDienThoaiTho;
    }

    public String getAnhTho() {
        return anhTho;
    }

    public void setAnhTho(String anhTho) {
        this.anhTho = anhTho;
    }

    public double getDiemDanhGiaTho() {
        return diemDanhGiaTho;
    }

    public void setDiemDanhGiaTho(double diemDanhGiaTho) {
        this.diemDanhGiaTho = diemDanhGiaTho;
    }

    public int getSoDonThoHoanThanh() {
        return soDonThoHoanThanh;
    }

    public void setSoDonThoHoanThanh(int soDonThoHoanThanh) {
        this.soDonThoHoanThanh = soDonThoHoanThanh;
    }

    public double getKhoangCachKm() {
        return khoangCachKm;
    }

    public void setKhoangCachKm(double khoangCachKm) {
        this.khoangCachKm = khoangCachKm;
    }

    public long getGiaDeXuat() {
        return giaDeXuat;
    }

    public void setGiaDeXuat(long giaDeXuat) {
        this.giaDeXuat = giaDeXuat;
    }

    public String getChiTietChiPhi() {
        return chiTietChiPhi;
    }

    public void setChiTietChiPhi(String chiTietChiPhi) {
        this.chiTietChiPhi = chiTietChiPhi;
    }

    public int getThoiGianDuKienPhut() {
        return thoiGianDuKienPhut;
    }

    public void setThoiGianDuKienPhut(int thoiGianDuKienPhut) {
        this.thoiGianDuKienPhut = thoiGianDuKienPhut;
    }

    public String getTrangThai() {
        return trangThai;
    }

    public void setTrangThai(String trangThai) {
        this.trangThai = trangThai;
    }

    public long getNgayTao() {
        return ngayTao;
    }

    public void setNgayTao(long ngayTao) {
        this.ngayTao = ngayTao;
    }
}
