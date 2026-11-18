package com.fixnow.app.ui.customer;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.RepairRepository;
import com.fixnow.app.databinding.ActivityCustomerMainBinding;
import com.fixnow.app.ui.auth.LoginActivity;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class CustomerMainActivity extends AppCompatActivity {

    private ActivityCustomerMainBinding binding;
    private AuthRepository authRepo;
    private FirebaseFirestore firestore;

    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;
    private boolean hasDeviceLocation = false;

    private ListenerRegistration activeRequestListener;
    private String activeRequestId;
    private NguoiDung currentUser;
    private NhaTro selectedProperty;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (LocationHelper.hasLocationPermission(this)) {
                    refreshDeviceLocationOnMap();
                }
            });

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
    }

    @Override
    protected void onStart() {
        super.onStart();
        listenToActiveRequest();
    }

    @Override
    protected void onStop() {
        super.onStop();
        RepairRepository.safeRemoveListener(activeRequestListener);
        activeRequestListener = null;
    }

    private void setupUI() {
        // 5 Category Quick-Action Cards
        binding.cardCatDien.setOnClickListener(v -> openCreateRequest(Constants.CAT_DIEN));
        binding.cardCatNuoc.setOnClickListener(v -> openCreateRequest(Constants.CAT_NUOC));
        binding.cardCatDieuHoa.setOnClickListener(v -> openCreateRequest(Constants.CAT_DIEU_HOA));
        binding.cardCatMayTinh.setOnClickListener(v -> openCreateRequest(Constants.CAT_MAY_TINH));
        binding.cardCatGiaDung.setOnClickListener(v -> openCreateRequest(Constants.CAT_GIA_DUNG));

        // Hero AI Scan CTA
        binding.btnQuickAiScan.setOnClickListener(v -> openCreateRequest(null));

        // Add landlord property CTA
        binding.btnAddProperty.setOnClickListener(v -> showAddPropertyDialog());

        // Active request tracking navigation
        binding.btnViewActiveRequest.setOnClickListener(v -> openActiveTrackingScreen());

        // Bottom Navigation
        binding.bottomNavCustomer.setSelectedItemId(R.id.nav_home);
        binding.bottomNavCustomer.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                binding.scrollCustomerHome.smoothScrollTo(0, 0);
                return true;
            } else if (itemId == R.id.nav_active_order) {
                if (activeRequestId != null && !activeRequestId.isEmpty()) {
                    openActiveTrackingScreen();
                } else {
                    Snackbar.make(binding.getRoot(), R.string.no_active_order_hint, Snackbar.LENGTH_LONG)
                            .setAnchorView(binding.bottomNavCustomer)
                            .setAction("Tạo đơn", v -> openCreateRequest(null))
                            .show();
                }
                return false;
            } else if (itemId == R.id.nav_warranty) {
                startActivity(new Intent(CustomerMainActivity.this, WarrantyHistoryActivity.class));
                return false;
            } else if (itemId == R.id.nav_logout) {
                showLogoutConfirmationDialog();
                return false;
            }
            return false;
        });
    }

    private void openActiveTrackingScreen() {
        if (activeRequestId != null && !activeRequestId.isEmpty()) {
            Intent intent = new Intent(CustomerMainActivity.this, RequestTrackingActivity.class);
            intent.putExtra(RequestTrackingActivity.EXTRA_REQUEST_ID, activeRequestId);
            startActivity(intent);
        }
    }

    private void openCreateRequest(String category) {
        Intent intent = new Intent(CustomerMainActivity.this, CreateRequestActivity.class);
        if (category != null && !category.isEmpty()) {
            intent.putExtra(CreateRequestActivity.EXTRA_CATEGORY, category);
        }

        if (selectedProperty != null) {
            String formattedAddress = formatPropertyAddress(selectedProperty);
            if (!formattedAddress.isEmpty()) {
                intent.putExtra(CreateRequestActivity.EXTRA_ADDRESS, formattedAddress);
            }
            if (selectedProperty.getViDo() != 0.0 && selectedProperty.getKinhDo() != 0.0) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, selectedProperty.getViDo());
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, selectedProperty.getKinhDo());
            } else if (hasDeviceLocation) {
                intent.putExtra(CreateRequestActivity.EXTRA_LAT, currentLat);
                intent.putExtra(CreateRequestActivity.EXTRA_LNG, currentLng);
            }
        } else if (hasDeviceLocation) {
            intent.putExtra(CreateRequestActivity.EXTRA_LAT, currentLat);
            intent.putExtra(CreateRequestActivity.EXTRA_LNG, currentLng);
        }

        startActivity(intent);
    }

    private void initLocationAndMap() {
        renderMapAt(currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
        if (LocationHelper.hasLocationPermission(this)) {
            refreshDeviceLocationOnMap();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void refreshDeviceLocationOnMap() {
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            this.currentLat = latitude;
            this.currentLng = longitude;
            this.hasDeviceLocation = !isFallback;

            if (selectedProperty == null || selectedProperty.getViDo() == 0.0 || selectedProperty.getKinhDo() == 0.0) {
                renderMapAt(currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
            }
        });
    }

    private void renderMapAt(double lat, double lng, String title, String snippet) {
        if (binding == null || binding.mapViewCustomer == null) {
            return;
        }
        OsmMapHelper.clearOverlays(binding.mapViewCustomer);
        OsmMapHelper.setupMapView(binding.mapViewCustomer, lat, lng, 14.5);
        OsmMapHelper.addRadiusCircle(binding.mapViewCustomer, lat, lng, Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0);
        OsmMapHelper.addMarker(binding.mapViewCustomer, lat, lng, title, snippet);
    }

    private void loadUserProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (isFinishing() || isDestroyed() || user == null) {
                    return;
                }
                currentUser = user;
                String fullName = user.getHoTen() != null ? user.getHoTen().trim() : "";
                if (!fullName.isEmpty()) {
                    binding.tvCustomerGreeting.setText("Xin chào, " + fullName + "!");
                    binding.tvUserAvatarInitial.setText(fullName.substring(0, 1).toUpperCase(Locale.getDefault()));
                } else {
                    binding.tvUserAvatarInitial.setText("K");
                }

                if (Constants.ROLE_CHU_TRO.equals(user.getVaiTro())) {
                    binding.cardLandlordProperties.setVisibility(View.VISIBLE);
                    renderLandlordProperties(user.getDanhSachNhaTro(), 0);
                } else {
                    binding.cardLandlordProperties.setVisibility(View.GONE);
                    selectedProperty = null;
                }
            }

            @Override
            public void onError(Exception exception) {
                // Giữ nguyên giao diện mặc định khi lỗi tải hồ sơ
            }
        });
    }

    private void renderLandlordProperties(List<NhaTro> properties, int preferredSelectIndex) {
        binding.chipGroupProperties.setOnCheckedStateChangeListener(null);
        binding.chipGroupProperties.removeAllViews();

        if (properties == null || properties.isEmpty()) {
            selectedProperty = null;
            binding.chipGroupProperties.setVisibility(View.GONE);
            binding.tvLandlordEmpty.setVisibility(View.VISIBLE);
            return;
        }

        binding.tvLandlordEmpty.setVisibility(View.GONE);
        binding.chipGroupProperties.setVisibility(View.VISIBLE);

        int firstValidChipId = View.NO_ID;
        int targetSelectChipId = View.NO_ID;
        int validIndex = 0;

        for (NhaTro property : properties) {
            if (property == null || property.getTenNhaTro() == null || property.getTenNhaTro().trim().isEmpty()) {
                continue;
            }
            Chip chip = new Chip(this);
            int chipId = View.generateViewId();
            chip.setId(chipId);
            chip.setText(property.getTenNhaTro().trim());
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setChipIconResource(R.drawable.ic_apartment);
            chip.setChipIconVisible(true);
            chip.setTag(property);

            binding.chipGroupProperties.addView(chip);

            if (firstValidChipId == View.NO_ID) {
                firstValidChipId = chipId;
            }
            if (validIndex == preferredSelectIndex) {
                targetSelectChipId = chipId;
            }
            validIndex++;
        }

        if (firstValidChipId == View.NO_ID) {
            selectedProperty = null;
            binding.chipGroupProperties.setVisibility(View.GONE);
            binding.tvLandlordEmpty.setVisibility(View.VISIBLE);
            return;
        }

        binding.chipGroupProperties.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) {
                selectedProperty = null;
                binding.tvCurrentAddress.setText("Xuân Thủy, Cầu Giấy, Hà Nội");
                renderMapAt(currentLat, currentLng, "Vị trí của bạn", "Khách hàng");
                return;
            }
            int checkedId = checkedIds.get(0);
            Chip selectedChip = group.findViewById(checkedId);
            if (selectedChip != null && selectedChip.getTag() instanceof NhaTro) {
                applySelectedProperty((NhaTro) selectedChip.getTag());
            }
        });

        int initialCheckId = targetSelectChipId != View.NO_ID ? targetSelectChipId : firstValidChipId;
        binding.chipGroupProperties.check(initialCheckId);
    }

    private void applySelectedProperty(NhaTro property) {
        selectedProperty = property;
        String displayAddress = formatPropertyAddress(property);
        if (!displayAddress.isEmpty()) {
            binding.tvCurrentAddress.setText(displayAddress);
        }
        if (property.getViDo() != 0.0 && property.getKinhDo() != 0.0) {
            renderMapAt(
                    property.getViDo(),
                    property.getKinhDo(),
                    property.getTenNhaTro(),
                    property.getDiaChi()
            );
        } else {
            renderMapAt(currentLat, currentLng, property.getTenNhaTro(), displayAddress);
        }
    }

    private String formatPropertyAddress(NhaTro property) {
        if (property == null) {
            return "";
        }
        String name = property.getTenNhaTro() != null ? property.getTenNhaTro().trim() : "";
        String address = property.getDiaChi() != null ? property.getDiaChi().trim() : "";
        if (!name.isEmpty() && !address.isEmpty()) {
            return name + " - " + address;
        }
        return !address.isEmpty() ? address : name;
    }

    private void showAddPropertyDialog() {
        int horizontalPadding = dpToPx(20);
        int topPadding = dpToPx(8);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(horizontalPadding, topPadding, horizontalPadding, 0);

        TextInputLayout tilName = new TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        tilName.setHint(getString(R.string.landlord_property_name_label));
        tilName.setBoxCornerRadii(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        TextInputEditText etName = new TextInputEditText(tilName.getContext());
        etName.setHint(getString(R.string.landlord_property_name_hint));
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        tilName.addView(etName);
        container.addView(tilName, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextInputLayout tilAddress = new TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        tilAddress.setHint(getString(R.string.landlord_property_address_label));
        tilAddress.setBoxCornerRadii(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addressParams.topMargin = dpToPx(12);
        TextInputEditText etAddress = new TextInputEditText(tilAddress.getContext());
        etAddress.setHint(getString(R.string.landlord_property_address_hint));
        etAddress.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        tilAddress.addView(etAddress);
        container.addView(tilAddress, addressParams);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.landlord_dialog_title)
                .setView(container)
                .setPositiveButton("Lưu khu trọ", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String propName = etName.getText() != null ? etName.getText().toString().trim() : "";
            String propAddress = etAddress.getText() != null ? etAddress.getText().toString().trim() : "";

            if (propName.isEmpty()) {
                tilName.setError("Vui lòng nhập tên nhà trọ");
                return;
            }
            tilName.setError(null);

            if (propAddress.isEmpty()) {
                tilAddress.setError("Vui lòng nhập địa chỉ khu trọ");
                return;
            }
            tilAddress.setError(null);

            String uid = authRepo.getCurrentUserId();
            if (uid == null) {
                Toast.makeText(this, "Phiên đăng nhập không hợp lệ", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            double propLat = hasDeviceLocation ? currentLat : 0.0;
            double propLng = hasDeviceLocation ? currentLng : 0.0;
            NhaTro newProperty = new NhaTro(propName, propAddress, propLat, propLng, "");

            authRepo.addLandlordProperty(uid, newProperty, new AuthRepository.Callback<List<NhaTro>>() {
                @Override
                public void onSuccess(List<NhaTro> updatedList) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    dialog.dismiss();
                    if (currentUser != null) {
                        currentUser.setDanhSachNhaTro(updatedList);
                    }
                    int selectIndex = updatedList != null && !updatedList.isEmpty() ? updatedList.size() - 1 : 0;
                    renderLandlordProperties(updatedList, selectIndex);
                    Toast.makeText(CustomerMainActivity.this, R.string.landlord_property_added, Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(Exception exception) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    String msg = exception.getMessage() != null ? exception.getMessage() : "Không thể lưu khu trọ";
                    Toast.makeText(CustomerMainActivity.this, msg, Toast.LENGTH_LONG).show();
                }
            });
        }));

        dialog.show();
    }

    private void showLogoutConfirmationDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.action_logout, (dialog, which) -> {
                    authRepo.logout();
                    Intent intent = new Intent(CustomerMainActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void listenToActiveRequest() {
        String uid = authRepo.getCurrentUserId();
        if (uid == null) {
            return;
        }

        RepairRepository.safeRemoveListener(activeRequestListener);
        activeRequestListener = firestore.collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("maKhachHang", uid)
                .whereIn("trangThai", Arrays.asList(
                        Constants.STATUS_CHO_BAO_GIA,
                        Constants.STATUS_DA_CHOT,
                        Constants.STATUS_DANG_SUA,
                        Constants.STATUS_CHO_NGHIEM_THU
                ))
                .orderBy("ngayTao", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (snapshots != null && !snapshots.isEmpty()) {
                        YeuCauSuaChua req = snapshots.getDocuments().get(0).toObject(YeuCauSuaChua.class);
                        if (req != null) {
                            String docId = req.getMaYeuCau() != null && !req.getMaYeuCau().isEmpty()
                                    ? req.getMaYeuCau()
                                    : snapshots.getDocuments().get(0).getId();
                            activeRequestId = docId;
                            showActiveRequestBanner(req);
                            return;
                        }
                    }
                    activeRequestId = null;
                    binding.cardActiveRequest.setVisibility(View.GONE);
                });
    }

    private void showActiveRequestBanner(YeuCauSuaChua req) {
        binding.cardActiveRequest.setVisibility(View.VISIBLE);
        String desc = req.getMoTaSuCo();
        if (req.getChanDoanAi() != null && req.getChanDoanAi().getDetectedIssue() != null) {
            desc = req.getChanDoanAi().getDetectedIssue() + (desc != null && !desc.isEmpty() ? " - " + desc : "");
        }
        binding.tvActiveRequestDesc.setText(desc != null && !desc.isEmpty() ? desc : "Yêu cầu sửa chữa đang được tìm thợ");

        String status = req.getTrangThai();
        if (Constants.STATUS_CHO_NGHIEM_THU.equals(status)) {
            binding.tvActiveRequestStatus.setText("CHỜ NGHIỆM THU");
            binding.tvActiveRequestStatus.setBackgroundResource(R.drawable.bg_pill_success);
            binding.tvActiveRequestStatus.setTextColor(getColor(R.color.pill_success_fg));
            binding.btnViewActiveRequest.setText(R.string.cta_complete_warranty);
            binding.btnViewActiveRequest.setBackgroundTintList(getColorStateList(R.color.tertiary_container));
        } else {
            binding.tvActiveRequestStatus.setBackgroundResource(R.drawable.bg_pill_primary_tonal);
            binding.tvActiveRequestStatus.setTextColor(getColor(R.color.primary));
            binding.btnViewActiveRequest.setText("THEO DÕI BÁO GIÁ & TIẾN ĐỘ");
            binding.btnViewActiveRequest.setBackgroundTintList(getColorStateList(R.color.primary));

            if (Constants.STATUS_CHO_BAO_GIA.equals(status)) {
                binding.tvActiveRequestStatus.setText("ĐANG CHỜ BÁO GIÁ");
            } else if (Constants.STATUS_DA_CHOT.equals(status)) {
                binding.tvActiveRequestStatus.setText("ĐÃ CHỐT THỢ");
            } else if (Constants.STATUS_DANG_SUA.equals(status)) {
                binding.tvActiveRequestStatus.setText("ĐANG TIẾN HÀNH SỬA");
            }
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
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
        if (binding != null && binding.mapViewCustomer != null) {
            binding.mapViewCustomer.onDetach();
        }
    }
}
