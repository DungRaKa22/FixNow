package com.fixnow.app.data.model;

import androidx.annotation.Keep;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Tài liệu công khai (không chứa PII: không email, không số điện thoại) cho collection
 * {@code tho_truc_tuyen/{uid}} nhằm hiển thị marker thợ đang trực tuyến trên bản đồ khách hàng.
 */
@Keep
public class OnlineTechnician implements Serializable {
    private String uid;
    private String hoTen;
    private List<String> kyNang;
    private double viDo;
    private double kinhDo;
    private String geohash;
    private double diemDanhGia;
    private boolean trangThaiTrucTuyen;
    private long ngayCapNhat;

    public OnlineTechnician() {
        // No-arg constructor for Firestore deserialization
        this.kyNang = new ArrayList<>();
    }

    public OnlineTechnician(String uid, String hoTen, List<String> kyNang,
                            double viDo, double kinhDo, String geohash,
                            double diemDanhGia, boolean trangThaiTrucTuyen, long ngayCapNhat) {
        this.uid = uid;
        this.hoTen = hoTen;
        this.kyNang = kyNang != null ? new ArrayList<>(kyNang) : new ArrayList<>();
        this.viDo = viDo;
        this.kinhDo = kinhDo;
        this.geohash = geohash;
        this.diemDanhGia = diemDanhGia;
        this.trangThaiTrucTuyen = trangThaiTrucTuyen;
        this.ngayCapNhat = ngayCapNhat;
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

    public List<String> getKyNang() {
        return kyNang;
    }

    public void setKyNang(List<String> kyNang) {
        this.kyNang = kyNang != null ? new ArrayList<>(kyNang) : new ArrayList<>();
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

    public boolean isTrangThaiTrucTuyen() {
        return trangThaiTrucTuyen;
    }

    public void setTrangThaiTrucTuyen(boolean trangThaiTrucTuyen) {
        this.trangThaiTrucTuyen = trangThaiTrucTuyen;
    }

    public long getNgayCapNhat() {
        return ngayCapNhat;
    }

    public void setNgayCapNhat(long ngayCapNhat) {
        this.ngayCapNhat = ngayCapNhat;
    }
}
