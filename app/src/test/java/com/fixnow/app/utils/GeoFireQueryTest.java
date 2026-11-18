package com.fixnow.app.utils;

import com.firebase.geofire.GeoFireUtils;
import com.firebase.geofire.GeoLocation;
import com.firebase.geofire.GeoQueryBounds;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.GeoTechnicianRepository;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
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
}
