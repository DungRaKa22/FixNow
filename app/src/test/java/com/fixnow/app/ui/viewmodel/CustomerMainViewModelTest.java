package com.fixnow.app.ui.viewmodel;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.model.OnlineTechnician;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.data.repository.RepairRepository;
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

public class CustomerMainViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskRule = new InstantTaskExecutorRule();

    private static class FakeAuthRepository extends AuthRepository {
        String currentUid = "cust_01";
        int profileCalls = 0;
        int logoutCalls = 0;
        NguoiDung profileToReturn;
        Exception profileError;
        List<NhaTro> addPropertyResult;
        Exception addPropertyError;
        String lastBaseAddress;
        double lastBaseLat;
        double lastBaseLng;
        Exception baseAddressError;

        FakeAuthRepository() {
            super(null, null);
        }

        @Override
        public String getCurrentUserId() {
            return currentUid;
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
        public void addLandlordProperty(String uid, NhaTro nhaTro, Callback<List<NhaTro>> callback) {
            if (addPropertyError != null) {
                callback.onError(addPropertyError);
            } else {
                callback.onSuccess(addPropertyResult);
            }
        }

        @Override
        public void updateBaseAddress(String uid, String diaChiGoc, double viDo, double kinhDo, String geohash, Callback<Void> callback) {
            lastBaseAddress = diaChiGoc;
            lastBaseLat = viDo;
            lastBaseLng = kinhDo;
            if (baseAddressError != null) {
                callback.onError(baseAddressError);
            } else {
                callback.onSuccess(null);
            }
        }

        @Override
        public void logout() {
            logoutCalls++;
        }
    }

    private static class FakeRepairRepository extends RepairRepository {
        int listenCalls = 0;
        RequestListener lastListener;
        final List<AtomicBoolean> removedFlags = new ArrayList<>();

        FakeRepairRepository() {
            super(null);
        }

        @Override
        public ListenerRegistration listenToCustomerActiveRequest(String maKhachHang, RequestListener listener) {
            listenCalls++;
            lastListener = listener;
            AtomicBoolean removed = new AtomicBoolean(false);
            removedFlags.add(removed);
            return () -> removed.set(true);
        }
    }

    @Test
    public void testLoadUserProfileGuardsDuplicateCallsAndSelectsFirstLandlordProperty() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();

        NhaTro prop1 = new NhaTro("Trọ A", "10 Xuân Thủy", 21.0, 105.7, "");
        NhaTro prop2 = new NhaTro("Trọ B", "20 Cầu Giấy", 21.01, 105.79, "");
        NguoiDung landlord = new NguoiDung();
        landlord.setUid("cust_01");
        landlord.setHoTen("Chủ Trọ Nam");
        landlord.setVaiTro(Constants.ROLE_CHU_TRO);
        landlord.setDanhSachNhaTro(Arrays.asList(prop1, prop2));
        authRepo.profileToReturn = landlord;

        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo);
        vm.loadUserProfile();

        assertEquals(1, authRepo.profileCalls);
        assertEquals(landlord, vm.getUserProfile().getValue());
        assertEquals(2, vm.getLandlordProperties().getValue().size());
        assertEquals("Trọ A", vm.getSelectedProperty().getValue().getTenNhaTro());

        // Rotation / duplicate call should be ignored once profile is loaded
        vm.selectProperty(prop2);
        vm.loadUserProfile();
        assertEquals(1, authRepo.profileCalls);
        assertEquals("Trọ B", vm.getSelectedProperty().getValue().getTenNhaTro());
    }

    @Test
    public void testReloadUserProfileForcesRefreshAndReconcilesRemovedProperty() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();

        NhaTro prop1 = new NhaTro("Trọ A", "10 Xuân Thủy", 21.0, 105.7, "");
        NhaTro prop2 = new NhaTro("Trọ B", "20 Cầu Giấy", 21.01, 105.79, "");
        NguoiDung landlord = new NguoiDung();
        landlord.setUid("cust_01");
        landlord.setHoTen("Chủ Trọ Nam");
        landlord.setVaiTro(Constants.ROLE_CHU_TRO);
        landlord.setDanhSachNhaTro(Arrays.asList(prop1, prop2));
        authRepo.profileToReturn = landlord;

        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo);
        vm.loadUserProfile();
        vm.selectProperty(prop2);

        NguoiDung updated = new NguoiDung();
        updated.setUid("cust_01");
        updated.setHoTen("Chủ Trọ Nam Mới");
        updated.setAnhDaiDien("https://res.cloudinary.com/xquu0iex/new.jpg");
        updated.setVaiTro(Constants.ROLE_CHU_TRO);
        updated.setDanhSachNhaTro(Collections.singletonList(new NhaTro("Trọ A Mới", "10 Xuân Thủy", 21.0, 105.7, "")));
        authRepo.profileToReturn = updated;

        vm.reloadUserProfile();

        assertEquals(2, authRepo.profileCalls);
        assertEquals("Chủ Trọ Nam Mới", vm.getUserProfile().getValue().getHoTen());
        assertEquals("https://res.cloudinary.com/xquu0iex/new.jpg", vm.getUserProfile().getValue().getAnhDaiDien());
        assertEquals(1, vm.getLandlordProperties().getValue().size());
        assertEquals("Trọ A Mới", vm.getSelectedProperty().getValue().getTenNhaTro());
    }

    @Test
    public void testCustomerProfileClearsPropertiesAndSelection() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        NguoiDung customer = new NguoiDung();
        customer.setUid("cust_02");
        customer.setVaiTro(Constants.ROLE_KHACH_HANG);
        authRepo.profileToReturn = customer;

        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo);
        vm.loadUserProfile();

        assertEquals(customer, vm.getUserProfile().getValue());
        assertTrue(vm.getLandlordProperties().getValue().isEmpty());
        assertNull(vm.getSelectedProperty().getValue());
    }

    @Test
    public void testAddLandlordPropertySuccessAndFailure() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        NhaTro prop1 = new NhaTro("Trọ Cũ", "1 Đường A", 0, 0, "");
        NhaTro prop2 = new NhaTro("Trọ Mới", "2 Đường B", 21.03, 105.79, "");
        authRepo.addPropertyResult = Arrays.asList(prop1, prop2);

        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo);
        vm.addLandlordProperty("Trọ Mới", "2 Đường B", 21.03, 105.79);

        assertFalse(Boolean.TRUE.equals(vm.getIsSavingProperty().getValue()));
        assertTrue(Boolean.TRUE.equals(vm.getPropertyAddedEvent().getValue()));
        assertEquals(2, vm.getLandlordProperties().getValue().size());
        assertEquals("Trọ Mới", vm.getSelectedProperty().getValue().getTenNhaTro());
        assertNotNull(vm.getToastMessage().getValue());

        // Failure resets saving flag and emits error message
        authRepo.addPropertyError = new Exception("Lỗi mạng");
        vm.clearPropertyAddedEvent();
        vm.addLandlordProperty("Trọ 3", "3 Đường C", 0, 0);
        assertFalse(Boolean.TRUE.equals(vm.getIsSavingProperty().getValue()));
        assertNull(vm.getPropertyAddedEvent().getValue());
        assertEquals("Lỗi mạng", vm.getToastMessage().getValue());
    }

    @Test
    public void testActiveRequestListenerRemovedOnStopAndOnCleared() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo);

        vm.startListeningActiveRequest();
        assertEquals(1, repairRepo.listenCalls);

        YeuCauSuaChua req = new YeuCauSuaChua();
        req.setMaYeuCau("req_active");
        req.setTrangThai(Constants.STATUS_CHO_BAO_GIA);
        repairRepo.lastListener.onUpdate(req);
        assertEquals("req_active", vm.getActiveRequest().getValue().getMaYeuCau());

        // Emitting null clears active request
        repairRepo.lastListener.onUpdate(null);
        assertNull(vm.getActiveRequest().getValue());

        // stopListeningActiveRequest removes first listener
        vm.stopListeningActiveRequest();
        assertTrue(repairRepo.removedFlags.get(0).get());

        // Re-start and verify onCleared removes second listener
        vm.startListeningActiveRequest();
        assertEquals(2, repairRepo.listenCalls);
        vm.onCleared();
        assertTrue(repairRepo.removedFlags.get(1).get());
    }

    private static class FakeGeoTechnicianRepository extends GeoTechnicianRepository {
        int nearbyOnlineCalls = 0;
        double lastLat;
        double lastLng;
        double lastRadiusKm;
        boolean deferCallbacks = false;
        final List<Callback<List<OnlineTechnician>>> pendingCallbacks = new ArrayList<>();
        List<OnlineTechnician> onlineTechsToReturn = Collections.emptyList();
        Exception onlineTechError;

        FakeGeoTechnicianRepository() {
            super(null);
        }

        @Override
        public void getNearbyOnlineTechnicians(
                double centerLat,
                double centerLng,
                double radiusKm,
                Callback<List<OnlineTechnician>> callback) {
            nearbyOnlineCalls++;
            lastLat = centerLat;
            lastLng = centerLng;
            lastRadiusKm = radiusKm;
            if (deferCallbacks) {
                pendingCallbacks.add(callback);
                return;
            }
            if (onlineTechError != null) {
                callback.onError(onlineTechError);
            } else {
                callback.onSuccess(onlineTechsToReturn);
            }
        }
    }

    @Test
    public void testLoadNearbyOnlineTechniciansUpdatesLiveDataAndIgnoresStaleResponses() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();

        OnlineTechnician tech1 = new OnlineTechnician(
                "t1", "Nguyễn Văn A", Collections.singletonList(Constants.CAT_DIEN),
                21.038, 105.791, "w7er", 4.9, true, 1_700_000_000_000L
        );
        OnlineTechnician tech2 = new OnlineTechnician(
                "t2", "Trần Văn B", Collections.singletonList(Constants.CAT_NUOC),
                21.040, 105.795, "w7er", 4.7, true, 1_700_000_000_000L
        );

        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo, geoRepo);
        geoRepo.onlineTechsToReturn = Arrays.asList(tech1, tech2);

        vm.loadNearbyOnlineTechnicians(21.036237, 105.790583);
        assertEquals(1, geoRepo.nearbyOnlineCalls);
        assertEquals(Constants.DEFAULT_SEARCH_RADIUS_KM, geoRepo.lastRadiusKm, 0.001);
        assertEquals(2, vm.getNearbyOnlineTechnicians().getValue().size());
        assertEquals("t1", vm.getNearbyOnlineTechnicians().getValue().get(0).getUid());

        // Out-of-order response guard (generation token)
        geoRepo.deferCallbacks = true;
        vm.loadNearbyOnlineTechnicians(21.01, 105.78); // request #1 (stale)
        vm.loadNearbyOnlineTechnicians(21.05, 105.81); // request #2 (latest)
        assertEquals(2, geoRepo.pendingCallbacks.size());

        // Latest completes first
        geoRepo.pendingCallbacks.get(1).onSuccess(Collections.singletonList(tech2));
        assertEquals(1, vm.getNearbyOnlineTechnicians().getValue().size());
        assertEquals("t2", vm.getNearbyOnlineTechnicians().getValue().get(0).getUid());

        // Stale completes second -> MUST be ignored
        geoRepo.pendingCallbacks.get(0).onSuccess(Arrays.asList(tech1, tech2));
        assertEquals(1, vm.getNearbyOnlineTechnicians().getValue().size());
        assertEquals("t2", vm.getNearbyOnlineTechnicians().getValue().get(0).getUid());

        // Error clears list cleanly without crashing
        geoRepo.deferCallbacks = false;
        geoRepo.onlineTechError = new Exception("Mạng không ổn định");
        vm.loadNearbyOnlineTechnicians(21.05, 105.81);
        assertTrue(vm.getNearbyOnlineTechnicians().getValue().isEmpty());
    }

    @Test
    public void testLogoutCallsAuthRepositoryAndRemovesListener() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo);

        vm.startListeningActiveRequest();
        assertEquals("cust_01", vm.getCurrentUserId());
        vm.logout();

        assertEquals(1, authRepo.logoutCalls);
        assertTrue(repairRepo.removedFlags.get(0).get());
    }

    @Test
    public void testUpdateBaseAddressUpdatesProfileAndTriggersOnlineTechScan() {
        FakeAuthRepository authRepo = new FakeAuthRepository();
        FakeRepairRepository repairRepo = new FakeRepairRepository();
        FakeGeoTechnicianRepository geoRepo = new FakeGeoTechnicianRepository();

        NguoiDung customer = new NguoiDung();
        customer.setUid("cust_01");
        customer.setVaiTro(Constants.ROLE_KHACH_HANG);
        authRepo.profileToReturn = customer;

        CustomerMainViewModel vm = new CustomerMainViewModel(authRepo, repairRepo, geoRepo);
        vm.loadUserProfile();

        vm.updateBaseAddress("  144 Xuân Thủy, Cầu Giấy  ", 21.0368, 105.7825, "w7er");
        assertEquals("144 Xuân Thủy, Cầu Giấy", authRepo.lastBaseAddress);
        assertEquals("144 Xuân Thủy, Cầu Giấy", vm.getUserProfile().getValue().getDiaChiGoc());
        assertEquals(21.0368, vm.getUserProfile().getValue().getViDo(), 0.0001);
        assertEquals(1, geoRepo.nearbyOnlineCalls);
        assertEquals("Đã cập nhật địa chỉ gốc", vm.getToastMessage().getValue());
    }
}
