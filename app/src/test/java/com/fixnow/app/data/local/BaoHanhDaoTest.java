package com.fixnow.app.data.local;

import com.fixnow.app.data.model.BaoHanhDanhGia;
import com.fixnow.app.utils.Constants;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class BaoHanhDaoTest {

    @Test
    public void testRoomGeneratedImplementationClasses() throws Exception {
        // Room compiler tạo ra FixNowDatabase_Impl và BaoHanhDao_Impl
        Class<?> dbImplClass = Class.forName("com.fixnow.app.data.local.FixNowDatabase_Impl");
        assertNotNull("FixNowDatabase_Impl phải được Room compiler sinh ra", dbImplClass);
        assertTrue("FixNowDatabase_Impl phải kế thừa FixNowDatabase", FixNowDatabase.class.isAssignableFrom(dbImplClass));

        Class<?> daoImplClass = Class.forName("com.fixnow.app.data.local.BaoHanhDao_Impl");
        assertNotNull("BaoHanhDao_Impl phải được Room compiler sinh ra", daoImplClass);
        assertTrue("BaoHanhDao_Impl phải hiện thực BaoHanhDao", BaoHanhDao.class.isAssignableFrom(daoImplClass));
    }

    @Test
    public void testConverters() {
        Converters converters = new Converters();
        List<String> images = new ArrayList<>();
        images.add("https://res.cloudinary.com/test1.jpg");
        images.add("https://res.cloudinary.com/test2.jpg");

        String json = Converters.fromStringList(images);
        assertNotNull(json);

        List<String> restored = Converters.toStringList(json);
        assertEquals(2, restored.size());
        assertEquals("https://res.cloudinary.com/test1.jpg", restored.get(0));

        // Test null handling
        assertEquals(null, Converters.fromStringList(null));
        assertTrue(Converters.toStringList(null).isEmpty());
    }

    @Test
    public void testBaoHanhDaoOperations() {
        // Test contract và thao tác thêm mới, truy vấn theo maKhachHang
        FakeBaoHanhDao dao = new FakeBaoHanhDao();

        BaoHanhDanhGia item1 = new BaoHanhDanhGia();
        item1.setMaHoSo("bh_001");
        item1.setMaKhachHang("kh_123");
        item1.setMaTho("tho_01");
        item1.setTenTho("Thợ A");
        item1.setChuyenMon(Constants.CAT_DIEN);
        item1.setGiaCuoiCung(250000);
        item1.setSoThangBaoHanh(6);
        item1.setNgayHoanThanh(1000L);

        BaoHanhDanhGia item2 = new BaoHanhDanhGia();
        item2.setMaHoSo("bh_002");
        item2.setMaKhachHang("kh_123");
        item2.setMaTho("tho_02");
        item2.setTenTho("Thợ B");
        item2.setChuyenMon(Constants.CAT_NUOC);
        item2.setGiaCuoiCung(150000);
        item2.setSoThangBaoHanh(3);
        item2.setNgayHoanThanh(2000L);

        BaoHanhDanhGia itemOther = new BaoHanhDanhGia();
        itemOther.setMaHoSo("bh_003");
        itemOther.setMaKhachHang("kh_999");
        itemOther.setNgayHoanThanh(1500L);

        dao.insert(item1);
        dao.insert(item2);
        dao.insert(itemOther);

        List<BaoHanhDanhGia> result = dao.getAllByKhachHang("kh_123");
        assertEquals(2, result.size());
        assertEquals("bh_002", result.get(0).getMaHoSo()); // Mới hơn
        assertEquals("bh_001", result.get(1).getMaHoSo());

        BaoHanhDanhGia byId = dao.getById("bh_001");
        assertNotNull(byId);
        assertEquals("Thợ A", byId.getTenTho());
    }

    private static class FakeBaoHanhDao implements BaoHanhDao {
        private final Map<String, BaoHanhDanhGia> storage = new HashMap<>();

        @Override
        public void insert(BaoHanhDanhGia baoHanh) {
            storage.put(baoHanh.getMaHoSo(), baoHanh);
        }

        @Override
        public void insertAll(List<BaoHanhDanhGia> list) {
            for (BaoHanhDanhGia item : list) {
                storage.put(item.getMaHoSo(), item);
            }
        }

        @Override
        public List<BaoHanhDanhGia> getAllByKhachHang(String maKhachHang) {
            List<BaoHanhDanhGia> list = new ArrayList<>();
            for (BaoHanhDanhGia item : storage.values()) {
                if (maKhachHang.equals(item.getMaKhachHang())) {
                    list.add(item);
                }
            }
            list.sort((a, b) -> Long.compare(b.getNgayHoanThanh(), a.getNgayHoanThanh()));
            return list;
        }

        @Override
        public BaoHanhDanhGia getById(String maHoSo) {
            return storage.get(maHoSo);
        }

        @Override
        public void deleteAll() {
            storage.clear();
        }
    }
}
