package com.fixnow.app.data.model;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Keep
@Entity(tableName = "bao_hanh_danh_gia")
public class BaoHanhDanhGia implements Serializable {

    @PrimaryKey
    @NonNull
    private String maHoSo = "";

    private String maYeuCau;
    private String maKhachHang;
    private String maTho;
    private String tenTho;
    private String soDienThoaiTho;
    private String chuyenMon;
    private String tomTatSuCo;
    private long giaCuoiCung;
    private List<String> danhSachAnhSauSua;
    private int soThangBaoHanh;
    private String dieuKhoanBaoHanh;
    private long ngayHetHanBaoHanh;
    private float soSaoDanhGia;
    private String nhanXet;
    private long ngayHoanThanh;

    public BaoHanhDanhGia() {
        // No-arg constructor for Firestore deserialization
        this.danhSachAnhSauSua = new ArrayList<>();
    }

    @androidx.room.Ignore
    public BaoHanhDanhGia(@NonNull String maHoSo, String maYeuCau, String maKhachHang, String maTho,
                          String tenTho, String chuyenMon, String tomTatSuCo, long giaCuoiCung,
                          List<String> danhSachAnhSauSua, int soThangBaoHanh, String dieuKhoanBaoHanh,
                          long ngayHetHanBaoHanh, float soSaoDanhGia, String nhanXet, long ngayHoanThanh) {
        this(maHoSo, maYeuCau, maKhachHang, maTho, tenTho, "", chuyenMon, tomTatSuCo, giaCuoiCung,
                danhSachAnhSauSua, soThangBaoHanh, dieuKhoanBaoHanh, ngayHetHanBaoHanh,
                soSaoDanhGia, nhanXet, ngayHoanThanh);
    }

    @androidx.room.Ignore
    public BaoHanhDanhGia(@NonNull String maHoSo, String maYeuCau, String maKhachHang, String maTho,
                          String tenTho, String soDienThoaiTho, String chuyenMon, String tomTatSuCo,
                          long giaCuoiCung, List<String> danhSachAnhSauSua, int soThangBaoHanh,
                          String dieuKhoanBaoHanh, long ngayHetHanBaoHanh, float soSaoDanhGia,
                          String nhanXet, long ngayHoanThanh) {
        this.maHoSo = maHoSo;
        this.maYeuCau = maYeuCau;
        this.maKhachHang = maKhachHang;
        this.maTho = maTho;
        this.tenTho = tenTho;
        this.soDienThoaiTho = soDienThoaiTho;
        this.chuyenMon = chuyenMon;
        this.tomTatSuCo = tomTatSuCo;
        this.giaCuoiCung = giaCuoiCung;
        this.danhSachAnhSauSua = danhSachAnhSauSua != null ? danhSachAnhSauSua : new ArrayList<>();
        this.soThangBaoHanh = soThangBaoHanh;
        this.dieuKhoanBaoHanh = dieuKhoanBaoHanh;
        this.ngayHetHanBaoHanh = ngayHetHanBaoHanh;
        this.soSaoDanhGia = soSaoDanhGia;
        this.nhanXet = nhanXet;
        this.ngayHoanThanh = ngayHoanThanh;
    }

    @NonNull
    public String getMaHoSo() {
        return maHoSo;
    }

    public void setMaHoSo(@NonNull String maHoSo) {
        this.maHoSo = maHoSo;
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

    public String getChuyenMon() {
        return chuyenMon;
    }

    public void setChuyenMon(String chuyenMon) {
        this.chuyenMon = chuyenMon;
    }

    public String getTomTatSuCo() {
        return tomTatSuCo;
    }

    public void setTomTatSuCo(String tomTatSuCo) {
        this.tomTatSuCo = tomTatSuCo;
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

    public long getNgayHetHanBaoHanh() {
        return ngayHetHanBaoHanh;
    }

    public void setNgayHetHanBaoHanh(long ngayHetHanBaoHanh) {
        this.ngayHetHanBaoHanh = ngayHetHanBaoHanh;
    }

    public float getSoSaoDanhGia() {
        return soSaoDanhGia;
    }

    public void setSoSaoDanhGia(float soSaoDanhGia) {
        this.soSaoDanhGia = soSaoDanhGia;
    }

    public String getNhanXet() {
        return nhanXet;
    }

    public void setNhanXet(String nhanXet) {
        this.nhanXet = nhanXet;
    }

    public long getNgayHoanThanh() {
        return ngayHoanThanh;
    }

    public void setNgayHoanThanh(long ngayHoanThanh) {
        this.ngayHoanThanh = ngayHoanThanh;
    }
}
