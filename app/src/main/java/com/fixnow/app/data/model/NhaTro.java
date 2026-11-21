package com.fixnow.app.data.model;

import androidx.annotation.Keep;

import java.io.Serializable;

@Keep
public class NhaTro implements Serializable {
    private String tenNhaTro;
    private String diaChi;
    private double viDo;
    private double kinhDo;
    private String geohash;

    public NhaTro() {
        // No-arg constructor for Firestore deserialization
    }

    public NhaTro(String tenNhaTro, String diaChi, double viDo, double kinhDo, String geohash) {
        this.tenNhaTro = tenNhaTro;
        this.diaChi = diaChi;
        this.viDo = viDo;
        this.kinhDo = kinhDo;
        this.geohash = geohash;
    }

    public String getTenNhaTro() {
        return tenNhaTro;
    }

    public void setTenNhaTro(String tenNhaTro) {
        this.tenNhaTro = tenNhaTro;
    }

    public String getDiaChi() {
        return diaChi;
    }

    public void setDiaChi(String diaChi) {
        this.diaChi = diaChi;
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
}
