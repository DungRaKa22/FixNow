package com.fixnow.app.utils;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.firebase.geofire.GeoQueryBounds;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.OnlineTechnician;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.GeoTechnicianRepository;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class GeoFireQueryTest {

    @Test
    public void testDistanceCalculation() {
        // Tọa độ Cầu Giấy (21.036237, 105.790583) và Ba Đình (21.0341, 105.8152)
        GeoLocation loc1 = new GeoLocation(21.036237, 105.790583);
        GeoLocation loc2 = new GeoLocation(21.0341, 105.8152);

        double distanceMeters = GeoFireUtils.getDistanceBetween(loc1, loc2);
        double distanceKm = distanceMeters / 1000.0;

        // Khoảng cách giữa 2 điểm này khoảng 2.5km - 2.8km
        assertTrue("Khoảng cách phải > 2.0km", distanceKm > 2.0);
        assertTrue("Khoảng cách phải < 3.5km", distanceKm < 3.5);
    }

    @Test
    public void testGeoQueryBoundsGeneration() {
        // Bán kính 5000m (5km)
        GeoLocation center = new GeoLocation(21.036237, 105.790583);
        List<GeoQueryBounds> bounds = GeoFireUtils.getGeoHashQueryBounds(center, 5000.0);

        assertNotNull(bounds);
        assertTrue("Bán kính 5km phải sinh từ 1 đến 9 query bounds", bounds.size() >= 1 && bounds.size() <= 9);

        // Geohash của tâm phải nằm trong một trong các bounds
        String centerHash = GeoFireUtils.getGeoHashForLocation(center);
        boolean contained = false;
        for (GeoQueryBounds b : bounds) {
            if (centerHash.compareTo(b.startHash) >= 0 && centerHash.compareTo(b.endHash) <= 0) {
                contained = true;
                break;
            }
        }
        assertTrue("Tâm truy vấn phải nằm trong ít nhất 1 bound", contained);
    }

    @Test
    public void testMatchingScoreFormula() {
        // Công thức: S = 0.45*(1 - d/5) + 0.35*(rating/5) + 0.20*min(1.0, jobs/20)

        // Trường hợp hoàn hảo: d = 0km, rating = 5.0, jobs >= 20 -> S = 0.45 + 0.35 + 0.20 = 1.0
        double perfectScore = GeoTechnicianRepository.calculateMatchingScore(0.0, 5.0, 25);
        assertEquals(1.0, perfectScore, 0.001);

        // Trường hợp ở xa nhất: d = 5km, rating = 0, jobs = 0 -> S = 0.0
        double worstScore = GeoTechnicianRepository.calculateMatchingScore(5.0, 0.0, 0);
        assertEquals(0.0, worstScore, 0.001);

        // Trường hợp thực tế: Thợ A: d = 1.2km, rating = 4.9, jobs = 142
        // S = 0.45*(1 - 1.2/5) + 0.35*(4.9/5) + 0.20*(1.0)
        // S = 0.45*0.76 + 0.35*0.98 + 0.20 = 0.342 + 0.343 + 0.20 = 0.885
        double scoreA = GeoTechnicianRepository.calculateMatchingScore(1.2, 4.9, 142);
        assertEquals(0.885, scoreA, 0.005);

        // Thợ B: d = 0.6km, rating = 4.5, jobs = 10
        // S = 0.45*(1 - 0.6/5) + 0.35*(4.5/5) + 0.20*(10/20)
        // S = 0.45*0.88 + 0.35*0.90 + 0.10 = 0.396 + 0.315 + 0.10 = 0.811
        double scoreB = GeoTechnicianRepository.calculateMatchingScore(0.6, 4.5, 10);
        assertEquals(0.811, scoreB, 0.005);

        assertTrue("Thợ A điểm cao hơn thợ B nhờ thâm niên và rating", scoreA > scoreB);
    }

    @Test
    public void testFilterAndDeduplicateNearbyRequests() {
        double techLat = 21.036237;
        double techLng = 105.790583;
        List<String> techSkills = Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC);

        // Đơn hợp lệ ở xa hơn (~2.57 km tại Ba Đình)
        YeuCauSuaChua reqFarValid = new YeuCauSuaChua();
        reqFarValid.setMaYeuCau("req_far");
        reqFarValid.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        reqFarValid.setChuyenMon(Constants.CAT_NUOC);
        reqFarValid.setViDo(21.0341);
        reqFarValid.setKinhDo(105.8152);

        // Đơn hợp lệ ở gần hơn (~0.27 km)
        YeuCauSuaChua reqNearValid = new YeuCauSuaChua();
        reqNearValid.setMaYeuCau("req_near");
        reqNearValid.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        reqNearValid.setChuyenMon(Constants.CAT_DIEN);
        reqNearValid.setViDo(21.0385);
        reqNearValid.setKinhDo(105.7915);

        // Bản sao trùng lặp của req_near từ GeoQueryBounds lân cận
        YeuCauSuaChua reqNearDuplicate = new YeuCauSuaChua();
        reqNearDuplicate.setMaYeuCau("req_near");
        reqNearDuplicate.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        reqNearDuplicate.setChuyenMon(Constants.CAT_DIEN);
        reqNearDuplicate.setViDo(21.0385);
        reqNearDuplicate.setKinhDo(105.7915);

        // Đơn sai trạng thái (DA_CHOT) -> bị loại
        YeuCauSuaChua reqWrongStatus = new YeuCauSuaChua();
        reqWrongStatus.setMaYeuCau("req_wrong_status");
        reqWrongStatus.setTrangThai(Constants.STATUS_DA_CHOT);
        reqWrongStatus.setChuyenMon(Constants.CAT_DIEN);
        reqWrongStatus.setViDo(21.0370);
        reqWrongStatus.setKinhDo(105.7910);

        // Đơn vượt bán kính 5km (> 10 km) -> bị loại
        YeuCauSuaChua reqTooFar = new YeuCauSuaChua();
        reqTooFar.setMaYeuCau("req_too_far");
        reqTooFar.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        reqTooFar.setChuyenMon(Constants.CAT_DIEN);
        reqTooFar.setViDo(21.1200);
        reqTooFar.setKinhDo(105.8500);

        // Đơn sai chuyên môn -> bị loại
        YeuCauSuaChua reqWrongSkill = new YeuCauSuaChua();
        reqWrongSkill.setMaYeuCau("req_wrong_skill");
        reqWrongSkill.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        reqWrongSkill.setChuyenMon(Constants.CAT_DIEU_HOA);
        reqWrongSkill.setViDo(21.0368);
        reqWrongSkill.setKinhDo(105.7908);

        List<YeuCauSuaChua> rawRequests = Arrays.asList(
                reqFarValid,
                reqWrongStatus,
                reqNearValid,
                reqTooFar,
                reqNearDuplicate,
                reqWrongSkill
        );

        List<YeuCauSuaChua> filtered = GeoTechnicianRepository.filterAndDeduplicateNearbyRequests(
                rawRequests, techLat, techLng, Constants.DEFAULT_SEARCH_RADIUS_KM, techSkills
        );

        assertEquals("Chỉ giữ 2 đơn hợp lệ sau khi khử trùng và lọc", 2, filtered.size());
        assertEquals("Đơn gần nhất phải đứng đầu", "req_near", filtered.get(0).getMaYeuCau());
        assertEquals("Đơn xa hơn đứng thứ hai", "req_far", filtered.get(1).getMaYeuCau());

        // Kiểm tra null/empty list không ném ngoại lệ
        assertTrue(GeoTechnicianRepository.filterAndDeduplicateNearbyRequests(
                null, techLat, techLng, 5.0, Collections.emptyList()).isEmpty());
    }

    @Test
    public void testFilterAndDeduplicateOnlineTechnicians() {
        double centerLat = 21.036237;
        double centerLng = 105.790583;
        long now = 1_700_000_000_000L;

        // Thợ hợp lệ ở xa hơn (~2.57 km tại Ba Đình), cập nhật 1 giờ trước
        OnlineTechnician techFar = new OnlineTechnician(
                "tech_far", "Trần Văn Xa", Collections.singletonList(Constants.CAT_NUOC),
                21.0341, 105.8152, "w7er", 4.7, true, now - 60L * 60L * 1000L
        );

        // Thợ hợp lệ ở gần hơn (~0.27 km), cập nhật 5 phút trước
        OnlineTechnician techNear = new OnlineTechnician(
                "tech_near", "Nguyễn Văn Gần", Arrays.asList(Constants.CAT_DIEN, Constants.CAT_DIEU_HOA),
                21.0385, 105.7915, "w7er", 4.9, true, now - 5L * 60L * 1000L
        );

        // Bản sao trùng lặp uid của tech_near từ GeoQueryBounds lân cận -> bị khử trùng
        OnlineTechnician techNearDuplicate = new OnlineTechnician(
                "tech_near", "Nguyễn Văn Gần", Collections.singletonList(Constants.CAT_DIEN),
                21.0385, 105.7915, "w7er", 4.9, true, now - 5L * 60L * 1000L
        );

        // Thợ đang ngoại tuyến -> bị loại
        OnlineTechnician techOffline = new OnlineTechnician(
                "tech_offline", "Thợ Ngoại Tuyến", Collections.singletonList(Constants.CAT_DIEN),
                21.0370, 105.7910, "w7er", 4.5, false, now - 1000L
        );

        // Thợ cũ quá 24 giờ (> ONLINE_FRESHNESS_WINDOW_MS) -> bị loại
        OnlineTechnician techStale = new OnlineTechnician(
                "tech_stale", "Thợ Quá Hạn", Collections.singletonList(Constants.CAT_DIEN),
                21.0370, 105.7910, "w7er", 4.8, true, now - GeoTechnicianRepository.ONLINE_FRESHNESS_WINDOW_MS - 1L
        );

        // Thợ vượt bán kính 5km (> 10 km) -> bị loại
        OnlineTechnician techTooFar = new OnlineTechnician(
                "tech_too_far", "Thợ Ngoài Bán Kính", Collections.singletonList(Constants.CAT_DIEN),
                21.1200, 105.8500, "w7es", 5.0, true, now - 1000L
        );

        // Thợ tọa độ không hợp lệ (0, 0) -> bị loại
        OnlineTechnician techZeroCoords = new OnlineTechnician(
                "tech_zero", "Thợ Chưa Có GPS", Collections.singletonList(Constants.CAT_DIEN),
                0.0, 0.0, "", 4.0, true, now - 1000L
        );

        List<OnlineTechnician> raw = Arrays.asList(
                techFar,
                techOffline,
                techStale,
                techNear,
                techTooFar,
                techNearDuplicate,
                techZeroCoords,
                null
        );

        List<OnlineTechnician> filtered = GeoTechnicianRepository.filterAndDeduplicateOnlineTechnicians(
                raw, centerLat, centerLng, Constants.DEFAULT_SEARCH_RADIUS_KM, now
        );

        assertEquals("Chỉ giữ 2 thợ hợp lệ sau khi khử trùng và lọc", 2, filtered.size());
        assertEquals("Thợ gần nhất phải đứng đầu", "tech_near", filtered.get(0).getUid());
        assertEquals("Thợ xa hơn đứng thứ hai", "tech_far", filtered.get(1).getUid());

        // Kiểm tra null/empty/radius <= 0 an toàn
        assertTrue(GeoTechnicianRepository.filterAndDeduplicateOnlineTechnicians(
                null, centerLat, centerLng, 5.0, now).isEmpty());
        assertTrue(GeoTechnicianRepository.filterAndDeduplicateOnlineTechnicians(
                raw, centerLat, centerLng, 0.0, now).isEmpty());
    }

    @Test
    public void testBuildOnlineTechnicianPayloadCompleteAndNonPii() {
        NguoiDung techProfile = new NguoiDung();
        techProfile.setUid("tech_sync_01");
        techProfile.setHoTen("Lê Văn Thợ");
        techProfile.setEmail("secret@example.com");
        techProfile.setSoDienThoai("0999888777");
        techProfile.setKyNang(Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC));
        techProfile.setDiemDanhGia(4.85);
        techProfile.setViDo(21.036237);
        techProfile.setKinhDo(105.790583);

        long now = 1_700_000_123_456L;
        OnlineTechnician online = GeoTechnicianRepository.buildOnlineTechnicianPayload(
                techProfile, true, 21.0385, 105.7915, now
        );
        assertEquals("tech_sync_01", online.getUid());
        assertEquals("Lê Văn Thợ", online.getHoTen());
        assertEquals(2, online.getKyNang().size());
        assertEquals(21.0385, online.getViDo(), 0.0001);
        assertEquals(105.7915, online.getKinhDo(), 0.0001);
        assertNotNull(online.getGeohash());
        assertFalse(online.getGeohash().isEmpty());
        assertEquals(4.85, online.getDiemDanhGia(), 0.001);
        assertTrue(online.isTrangThaiTrucTuyen());
        assertEquals(now, online.getNgayCapNhat());

        // Khi offline vẫn giữ đủ toàn bộ trường bắt buộc với trangThaiTrucTuyen = false
        OnlineTechnician offline = GeoTechnicianRepository.buildOnlineTechnicianPayload(
                techProfile, false, 0.0, 0.0, now + 5000L
        );
        assertEquals("tech_sync_01", offline.getUid());
        assertEquals("Lê Văn Thợ", offline.getHoTen());
        assertEquals(21.036237, offline.getViDo(), 0.0001);
        assertEquals(105.790583, offline.getKinhDo(), 0.0001);
        assertFalse(offline.isTrangThaiTrucTuyen());
        assertEquals(now + 5000L, offline.getNgayCapNhat());
    }
}
