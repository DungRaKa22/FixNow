package com.fixnow.app.ui.customer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityCustomerMainBinding;
import com.fixnow.app.ui.auth.LoginActivity;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.Arrays;

public class CustomerMainActivity extends AppCompatActivity {

    private ActivityCustomerMainBinding binding;
    private AuthRepository authRepo;
    private FirebaseFirestore firestore;

    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;

    private ListenerRegistration activeRequestListener;
    private String activeRequestId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCustomerMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authRepo = AuthRepository.getInstance();
        firestore = FirebaseFirestore.getInstance();

        setupUI();
        initLocationAndMap();
        loadUserProfile();
        listenToActiveRequest();
    }

    private void setupUI() {
        binding.btnLogout.setOnClickListener(v -> {
            authRepo.logout();
            Intent intent = new Intent(CustomerMainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        binding.btnWarrantyHistory.setOnClickListener(v -> {
            try {
                Class<?> warrantyClass = Class.forName("com.fixnow.app.ui.customer.WarrantyHistoryActivity");
                Intent intent = new Intent(CustomerMainActivity.this, warrantyClass);
                startActivity(intent);
            } catch (ClassNotFoundException e) {
                Toast.makeText(CustomerMainActivity.this, "Sổ bảo hành điện tử đang được cập nhật", Toast.LENGTH_SHORT).show();
            }
        });

        // 5 Category Quick-Action Cards
        binding.cardCatDien.setOnClickListener(v -> openCreateRequestWithCategory(Constants.CAT_DIEN));
        binding.cardCatNuoc.setOnClickListener(v -> openCreateRequestWithCategory(Constants.CAT_NUOC));
        binding.cardCatDieuHoa.setOnClickListener(v -> openCreateRequestWithCategory(Constants.CAT_DIEU_HOA));
        binding.cardCatMayTinh.setOnClickListener(v -> openCreateRequestWithCategory(Constants.CAT_MAY_TINH));
        binding.cardCatGiaDung.setOnClickListener(v -> openCreateRequestWithCategory(Constants.CAT_GIA_DUNG));

        // Floating Action Button & AI Quick Scan Banner
        binding.fabCreateRequest.setOnClickListener(v -> {
            Intent intent = new Intent(CustomerMainActivity.this, CreateRequestActivity.class);
            startActivity(intent);
        });

        binding.btnQuickAiScan.setOnClickListener(v -> {
            Intent intent = new Intent(CustomerMainActivity.this, CreateRequestActivity.class);
            startActivity(intent);
        });

        // Active request tracking navigation
        binding.btnViewActiveRequest.setOnClickListener(v -> {
            if (activeRequestId != null) {
                Intent intent = new Intent(CustomerMainActivity.this, RequestTrackingActivity.class);
                intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, activeRequestId);
                startActivity(intent);
            }
        });
    }

    private void openCreateRequestWithCategory(String category) {
        Intent intent = new Intent(CustomerMainActivity.this, CreateRequestActivity.class);
        intent.putExtra(CreateRequestActivity.EXTRA_CATEGORY, category);
        startActivity(intent);
    }

    private void initLocationAndMap() {
        OsmMapHelper.setupMapView(binding.mapViewCustomer, currentLat, currentLng, 14.5);
        OsmMapHelper.addRadiusCircle(binding.mapViewCustomer, currentLat, currentLng, Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0);
        OsmMapHelper.addMarker(binding.mapViewCustomer, currentLat, currentLng, "Vị trí của bạn", "Khách hàng");

        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            this.currentLat = latitude;
            this.currentLng = longitude;
            OsmMapHelper.clearOverlays(binding.mapViewCustomer);
            OsmMapHelper.setupMapView(binding.mapViewCustomer, currentLat, currentLng, 14.5);
            OsmMapHelper.addRadiusCircle(binding.mapViewCustomer, currentLat, currentLng, Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0);
            OsmMapHelper.addMarker(binding.mapViewCustomer, currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
        });
    }

    private void loadUserProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (user != null && user.getHoTen() != null && !user.getHoTen().isEmpty()) {
                    binding.tvCustomerGreeting.setText("Xin chào, " + user.getHoTen() + "!");
                }
            }

            @Override
            public void onError(Exception exception) {
                // Giữ nguyên greeting mặc định
            }
        });
    }

    private void listenToActiveRequest() {
        String uid = authRepo.getCurrentUserId();
        if (uid == null) return;

        activeRequestListener = firestore.collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("maKhachHang", uid)
                .whereIn("trangThai", Arrays.asList(
                        Constants.STATUS_CHO_BAO_GIA,
                        Constants.STATUS_DA_CHOT,
                        Constants.STATUS_DANG_SUA
                ))
                .orderBy("ngayTao", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || isFinishing() || isDestroyed()) return;

                    if (snapshots != null && !snapshots.isEmpty()) {
                        YeuCauSuaChua req = snapshots.getDocuments().get(0).toObject(YeuCauSuaChua.class);
                        if (req != null) {
                            activeRequestId = req.getMaYeuCau();
                            showActiveRequestBanner(req);
                            return;
                        }
                    }
                    binding.cardActiveRequest.setVisibility(View.GONE);
                });
    }

    private void showActiveRequestBanner(YeuCauSuaChua req) {
        binding.cardActiveRequest.setVisibility(View.VISIBLE);
        String desc = req.getMoTaSuCo();
        if (req.getChanDoanAi() != null && req.getChanDoanAi().getDetectedIssue() != null) {
            desc = req.getChanDoanAi().getDetectedIssue() + " - " + (desc != null ? desc : "");
        }
        binding.tvActiveRequestDesc.setText(desc != null && !desc.isEmpty() ? desc : "Yêu cầu sửa chữa đang được tìm thợ");

        String status = req.getTrangThai();
        if (Constants.STATUS_CHO_BAO_GIA.equals(status)) {
            binding.tvActiveRequestStatus.setText("ĐANG CHỜ BÁO GIÁ");
        } else if (Constants.STATUS_DA_CHOT.equals(status)) {
            binding.tvActiveRequestStatus.setText("ĐÃ CHỐT THỢ");
        } else if (Constants.STATUS_DANG_SUA.equals(status)) {
            binding.tvActiveRequestStatus.setText("ĐANG TIẾN HÀNH SỬA");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding.mapViewCustomer != null) {
            binding.mapViewCustomer.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding.mapViewCustomer != null) {
            binding.mapViewCustomer.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (activeRequestListener != null) {
            activeRequestListener.remove();
        }
    }
}
