package com.fixnow.app.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.fixnow.app.data.model.BaoHanhDanhGia;

import java.util.List;

@Dao
public interface BaoHanhDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(BaoHanhDanhGia baoHanh);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<BaoHanhDanhGia> list);

    @Query("SELECT * FROM bao_hanh_danh_gia WHERE maKhachHang = :maKhachHang ORDER BY ngayHoanThanh DESC")
    List<BaoHanhDanhGia> getAllByKhachHang(String maKhachHang);

    @Query("SELECT * FROM bao_hanh_danh_gia WHERE maHoSo = :maHoSo LIMIT 1")
    BaoHanhDanhGia getById(String maHoSo);

    @Query("DELETE FROM bao_hanh_danh_gia")
    void deleteAll();
}
