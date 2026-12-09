package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.OnlineTechnician;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.utils.Constants;
import com.google.firebase.firestore.ListenerRegistration;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TechnicianMainViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String uid = "tech_01";
        int profileCalls = 0;
        int logoutCalls = 0;
        NguoiDung profileToReturn;
        Exception profileError;
        String lastBaseAddress;
        double lastBaseLat;
        double lastBaseLng;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public String getCurrentUserId() {
            return uid;
        }

        @Override
        public void getCurrentUserProfile(Callback<NguoiDung> callback) {
            profileCalls++;
            if (profileError != null) {
                callback.onError(profileError);
            } else {
                callback.onSuccess(profileToReturn);
            }
        }

        @Override
        public void updateBaseAddress(String uid, String diaChiGoc, double viDo, double kinhDo, String geohash, Callback<Void> callback) {
            lastBaseAddress = diaChiGoc;
            lastBaseLat = viDo;
            lastBaseLng = kinhDo;
            callback.onSuccess(null);
        }

        @Override
        public void logout() {
            logoutCalls++;
        }
    }

    private static class FakeGeoTechnicianRepository extends GeoTechnicianRepository {
        List<String> lastSkills;
        List<YeuCauSuaChua> jobsToReturn = Collections.emptyList();
        Exception radarErrorToReturn;
        Exception onlineStatusError;
        NguoiDung lastOnlineProfileSynced;
        Boolean lastOnlineFlagSynced;
        double lastOnlineLatSynced;
        double lastOnlineLngSynced;
        ActiveJobListener lastActiveJobListener;
        final List<AtomicBoolean> removedFlags = new ArrayList<>();

        FakeGeoTechnicianRepository() {
            super(null);
        }

        @Override
        public void getNearbyRequests(double techLat, double techLng, List<String> techSkills, Callback<List<YeuCauSuaChua>> callback) {
            lastSkills = techSkills;
            if (radarErrorToReturn != null) {
                callback.onError(radarErrorToReturn);
            } else {
                callback.onSuccess(jobsToReturn);
            }
        }

        @Override
        public void updateTechnicianOnlineStatus(String uid, boolean isOnline, double lat, double lng, Callback<Void> callback) {
            if (onlineStatusError != null) {
                callback.onError(onlineStatusError);
            } else {
                callback.onSuccess(null);
            }
        }

        @Override
        public void updateTechnicianOnlineStatus(NguoiDung techProfile, boolean isOnline, double lat, double lng, Callback<Void> callback) {
            lastOnlineProfileSynced = techProfile;
            lastOnlineFlagSynced = isOnline;
            lastOnlineLatSynced = lat;
            lastOnlineLngSynced = lng;
            super.updateTechnicianOnlineStatus(techProfile, isOnline, lat, lng, callback);
        }

        @Override
        public ListenerRegistration listenToTechnicianActiveJob(String maTho, ActiveJobListener listener) {
            lastActiveJobListener = listener;
            AtomicBoolean removed = new AtomicBoolean(false);
            removedFlags.add(removed);
            return () -> removed.set(true);
        }
    }

    @Test
    public void testLoadProfileGuardsDuplicatesAndScanNearbyJobsUsesTechSkills() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();

        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_01");
        tech.setHoTen("Nguyễn Văn Thợ");
        tech.setTrangThaiTrucTuyen(true);
        tech.setKyNang(Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC));
        authRepo.profileToReturn = tech;

        YeuCauSuaChua job = new YeuCauSuaChua();
        job.setMaYeuCau("job_1");
        geoRepo.jobsToReturn = Collections.singletonList(job);

        TechnicianMainViewModel vm = new TechnicianMainViewModel(authRepo, geoRepo);
        vm.loadTechnicianProfile();

        assertEquals(1, authRepo.profileCalls);
        assertEquals(tech, vm.getTechnicianProfile().getValue());
        assertEquals(Boolean.TRUE, vm.getOnlineStatusResult().getValue());

        // Duplicate load skipped on rotation
        vm.loadTechnicianProfile();
        assertEquals(1, authRepo.profileCalls);

        vm.scanNearbyJobs(21.036, 105.79);
        assertFalse(Boolean.TRUE.equals(vm.getIsScanningRadar().getValue()));
        assertNull(vm.getRadarError().getValue());
        assertEquals(2, geoRepo.lastSkills.size());
        assertEquals(1, vm.getNearbyJobs().getValue().size());

        geoRepo.radarErrorToReturn = new Exception("Timeout");
        vm.scanNearbyJobs(21.036, 105.79);
        assertFalse(Boolean.TRUE.equals(vm.getIsScanningRadar().getValue()));
        assertEquals("Timeout", vm.getRadarError().getValue());
    }

    @Test
    public void testReloadTechnicianProfileForcesRefreshWithUpdatedSkills() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();

        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_01");
        tech.setHoTen("Thợ Cũ");
        tech.setKyNang(Collections.singletonList(Constants.CAT_DIEN));
        authRepo.profileToReturn = tech;

        TechnicianMainViewModel vm = new TechnicianMainViewModel(authRepo, geoRepo);
        vm.loadTechnicianProfile();
        assertEquals(1, authRepo.profileCalls);

        NguoiDung updatedTech = new NguoiDung();
        updatedTech.setUid("tech_01");
        updatedTech.setHoTen("Thợ Mới");
        updatedTech.setAnhDaiDien("https://res.cloudinary.com/xquu0iex/tech.jpg");
        updatedTech.setKyNang(Arrays.asList(Constants.CAT_DIEN, Constants.CAT_DIEU_HOA));
        authRepo.profileToReturn = updatedTech;

        vm.reloadTechnicianProfile();

        assertEquals(2, authRepo.profileCalls);
        assertEquals("Thợ Mới", vm.getTechnicianProfile().getValue().getHoTen());
        vm.scanNearbyJobs(21.036, 105.79);
        assertEquals(Arrays.asList(Constants.CAT_DIEN, Constants.CAT_DIEU_HOA), geoRepo.lastSkills);
    }

    @Test
    public void testUpdateOnlineStatusSuccessAndRollbackOnErrorOrMissingProfile() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();

        TechnicianMainViewModel vm = new TechnicianMainViewModel(authRepo, geoRepo);

        // Profile not loaded yet -> reverts status to !isOnline and emits toast
        vm.updateOnlineStatus(true, 21.03, 105.79);
        assertEquals(Boolean.FALSE, vm.getOnlineStatusResult().getValue());
        assertNotNull(vm.getToastMessage().getValue());

        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_01");
        tech.setHoTen("Nguyễn Văn Thợ");
        tech.setKyNang(Arrays.asList(Constants.CAT_DIEN, Constants.CAT_NUOC));
        tech.setDiemDanhGia(4.8);
        tech.setTrangThaiTrucTuyen(false);
        authRepo.profileToReturn = tech;
        vm.loadTechnicianProfile();

        vm.updateOnlineStatus(true, 21.03, 105.79);
        assertEquals(Boolean.TRUE, vm.getOnlineStatusResult().getValue());
        assertTrue(tech.isTrangThaiTrucTuyen());
        assertEquals("Đang trực tuyến nhận đơn", vm.getToastMessage().getValue());
        assertEquals("Phải truyền đầy đủ NguoiDung để đồng bộ tho_truc_tuyen", tech, geoRepo.lastOnlineProfileSynced);
        assertEquals(Boolean.TRUE, geoRepo.lastOnlineFlagSynced);
        assertEquals(21.03, geoRepo.lastOnlineLatSynced, 0.0001);
        assertEquals(105.79, geoRepo.lastOnlineLngSynced, 0.0001);
        assertEquals(21.03, tech.getViDo(), 0.0001);
        assertEquals(105.79, tech.getKinhDo(), 0.0001);

        OnlineTechnician syncedPayload = GeoTechnicianRepository.buildOnlineTechnicianPayload(
                geoRepo.lastOnlineProfileSynced, true, geoRepo.lastOnlineLatSynced, geoRepo.lastOnlineLngSynced, 1_700_000_000_000L
        );
        assertEquals("tech_01", syncedPayload.getUid());
        assertEquals("Nguyễn Văn Thợ", syncedPayload.getHoTen());
        assertTrue(syncedPayload.isTrangThaiTrucTuyen());

        geoRepo.onlineStatusError = new Exception("Lỗi server");
        vm.updateOnlineStatus(false, 21.03, 105.79);
        // Reverts back to true
        assertEquals(Boolean.TRUE, vm.getOnlineStatusResult().getValue());
        assertEquals("Cập nhật trạng thái thất bại", vm.getToastMessage().getValue());
    }

    @Test
    public void testActiveAssignedJobListenerRemovedOnStopAndOnClearedAndLogout() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();
        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_01");
        authRepo.profileToReturn = tech;

        TechnicianMainViewModel vm = new TechnicianMainViewModel(authRepo, geoRepo);
        vm.loadTechnicianProfile();
        vm.startListeningActiveAssignedJob();

        YeuCauSuaChua active = new YeuCauSuaChua();
        active.setMaYeuCau("req_99");
        geoRepo.lastActiveJobListener.onUpdate(active);
        assertEquals("req_99", vm.getActiveAssignedJob().getValue().getMaYeuCau());

        vm.stopListeningActiveAssignedJob();
        assertTrue(geoRepo.removedFlags.get(0).get());

        vm.startListeningActiveAssignedJob();
        vm.onCleared();
        assertTrue(geoRepo.removedFlags.get(1).get());

        vm.logout();
        assertEquals(1, authRepo.logoutCalls);
    }

    @Test
    public void testUpdateBaseAddressSyncsOnlineTechnicianAndRescansRadar() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();

        NguoiDung tech = new NguoiDung();
        tech.setUid("tech_01");
        tech.setHoTen("Thợ Minh");
        tech.setTrangThaiTrucTuyen(true);
        tech.setKyNang(Collections.singletonList(Constants.CAT_DIEN));
        authRepo.profileToReturn = tech;

        TechnicianMainViewModel vm = new TechnicianMainViewModel(authRepo, geoRepo);
        vm.loadTechnicianProfile();

        vm.updateBaseAddress("  10 Trần Thái Tông  ", 21.031, 105.789, "w7er");
        assertEquals("10 Trần Thái Tông", authRepo.lastBaseAddress);
        assertEquals("10 Trần Thái Tông", vm.getTechnicianProfile().getValue().getDiaChiGoc());
        assertEquals(21.031, geoRepo.lastOnlineLatSynced, 0.0001);
        assertEquals(105.789, geoRepo.lastOnlineLngSynced, 0.0001);
        assertEquals(Boolean.TRUE, geoRepo.lastOnlineFlagSynced);
        assertEquals("Đã cập nhật địa chỉ gốc", vm.getToastMessage().getValue());
    }
}
