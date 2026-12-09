package com.fixnow.app.ui.profile;

import android.Manifest;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityProfileBinding;
import com.fixnow.app.ui.auth.LoginActivity;
import com.fixnow.app.ui.auth.OnboardingDialogFragment;
import com.fixnow.app.ui.common.FixNowConfirmBottomSheet;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.common.MapPickerActivity;
import com.fixnow.app.ui.viewmodel.ProfileViewModel;
import com.fixnow.app.utils.AddressGeocoderHelper;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.GoogleSignInHelper;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.ThemePreferenceHelper;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private ActivityProfileBinding binding;
    private ProfileViewModel viewModel;
    private boolean hasPopulatedForm = false;
    private AlertDialog propertyDialog;

    private double baseLat = 0.0;
    private double baseLng = 0.0;
    private String baseGeohash = "";
    private String lastGpsResolvedAddress = "";
    private boolean isGeocodingAddress = false;

    private final ActivityResultLauncher<String> avatarPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && !isFinishing() && !isDestroyed()) {
                    viewModel.uploadAvatar(this, uri);
                }
            });

    private final ActivityResultLauncher<String[]> gpsPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (LocationHelper.hasLocationPermission(this)) {
                    fetchBaseAddressFromGps();
                } else {
                    FixNowToast.showWarning(this, R.string.perm_location_denied);
                }
            });

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null
                        || isFinishing() || isDestroyed()) {
                    return;
                }
                Intent data = result.getData();
                String pickedAddr = data.getStringExtra(MapPickerActivity.RESULT_ADDRESS);
                double pickedLat = data.getDoubleExtra(MapPickerActivity.RESULT_LAT, 0.0);
                double pickedLng = data.getDoubleExtra(MapPickerActivity.RESULT_LNG, 0.0);
                String pickedHash = data.getStringExtra(MapPickerActivity.RESULT_GEOHASH);
                if (pickedAddr != null && !pickedAddr.trim().isEmpty()
                        && MapPickerActivity.isValidCoords(pickedLat, pickedLng)) {
                    String trimmed = pickedAddr.trim();
                    baseLat = pickedLat;
                    baseLng = pickedLng;
                    baseGeohash = pickedHash != null ? pickedHash.trim() : "";
                    lastGpsResolvedAddress = trimmed;
                    binding.etProfileBaseAddress.setText(trimmed);
                    binding.etProfileBaseAddress.setSelection(trimmed.length());
                    updateCoordStatusLabel();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);

        setupViews();
        observeViewModel();
        if (savedInstanceState == null) {
            viewModel.loadProfile();
        }
    }

    private void setupViews() {
        binding.toolbarProfile.setNavigationOnClickListener(v -> {
            finish();
            UiMotionHelper.applyBackTransition(this);
        });

        UiMotionHelper.attachPressScale(binding.btnSaveProfile);
        UiMotionHelper.attachPressScale(binding.cardOnboardingGuide);
        UiMotionHelper.attachPressScale(binding.cardProfileLogout);

        binding.btnChangeAvatar.setOnClickListener(v -> avatarPickerLauncher.launch("image/*"));
        binding.btnProfileUseGps.setOnClickListener(v -> handleUseGpsClicked());
        binding.btnProfilePickMap.setOnClickListener(v -> openMapPickerForBaseAddress());
        binding.btnProfileAddProperty.setOnClickListener(v -> showPropertyEditorDialog(-1, null));
        binding.btnSaveProfile.setOnClickListener(v -> submitProfileSave());

        setupAppearanceSelector();

        binding.cardOnboardingGuide.setOnClickListener(v ->
                OnboardingDialogFragment.showSafe(getSupportFragmentManager())
        );

        binding.cardProfileLogout.setOnClickListener(v -> showLogoutConfirmSheet());
    }

    private void setupAppearanceSelector() {
        int currentMode = ThemePreferenceHelper.getSavedMode(this);
        renderThemeModeSelection(currentMode);

        binding.btnThemeLight.setOnClickListener(v -> applyThemeMode(ThemePreferenceHelper.MODE_LIGHT));
        binding.btnThemeDark.setOnClickListener(v -> applyThemeMode(ThemePreferenceHelper.MODE_DARK));
        binding.btnThemeSystem.setOnClickListener(v -> applyThemeMode(ThemePreferenceHelper.MODE_SYSTEM));
    }

    private void applyThemeMode(int mode) {
        int previousMode = ThemePreferenceHelper.getSavedMode(this);
        renderThemeModeSelection(mode);
        if (previousMode != mode) {
            ThemePreferenceHelper.saveAndApplyMode(this, mode);
        }
    }

    private void renderThemeModeSelection(int selectedMode) {
        styleThemePill(binding.btnThemeLight, selectedMode == ThemePreferenceHelper.MODE_LIGHT);
        styleThemePill(binding.btnThemeDark, selectedMode == ThemePreferenceHelper.MODE_DARK);
        styleThemePill(binding.btnThemeSystem, selectedMode == ThemePreferenceHelper.MODE_SYSTEM);
    }

    private void styleThemePill(MaterialButton button, boolean selected) {
        int bgColor = selected
                ? ContextCompat.getColor(this, R.color.primary)
                : Color.TRANSPARENT;
        int textColor = ContextCompat.getColor(
                this,
                selected ? R.color.on_primary : R.color.on_surface_variant
        );
        button.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        button.setTextColor(textColor);
    }

    private void showLogoutConfirmSheet() {
        FixNowConfirmBottomSheet.show(
                this,
                getString(R.string.logout_confirm_title),
                getString(R.string.logout_confirm_message),
                getString(R.string.action_logout),
                getString(R.string.action_cancel),
                true,
                this::performLogout
        );
    }

    private void performLogout() {
        AuthRepository.getInstance().signOut();
        GoogleSignInHelper.clearCredentialState(this);
        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        UiMotionHelper.applyBackTransition(this);
        finish();
    }

    private void observeViewModel() {
        viewModel.getUserProfile().observe(this, user -> {
            bindUserProfile(user);
            updateActionButtonsState();
        });
        viewModel.getAvatarUrl().observe(this, this::renderAvatar);
        viewModel.getLandlordProperties().observe(this, this::renderLandlordPropertiesList);
        viewModel.getSelectedSkills().observe(this, this::applySelectedSkillChips);

        viewModel.getIsLoading().observe(this, loading -> updateActionButtonsState());

        viewModel.getIsUploadingAvatar().observe(this, uploading -> {
            boolean busy = Boolean.TRUE.equals(uploading);
            binding.progressAvatarUpload.setVisibility(busy ? View.VISIBLE : View.GONE);
            updateActionButtonsState();
        });

        viewModel.getIsSaving().observe(this, saving -> {
            boolean busy = Boolean.TRUE.equals(saving);
            binding.progressSaveProfile.setVisibility(busy ? View.VISIBLE : View.GONE);
            binding.btnSaveProfile.setText(busy ? "" : getString(R.string.profile_save_btn));
            updateActionButtonsState();
        });

        viewModel.getNameError().observe(this, err -> binding.tilProfileName.setError(err));
        viewModel.getPhoneError().observe(this, err -> binding.tilProfilePhone.setError(err));

        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                if (msg.contains("thành công") || msg.contains("Đã tải ảnh")) {
                    FixNowToast.showSuccess(this, msg);
                } else if (msg.contains("cần") || msg.contains("không được để trống") || msg.contains("Đang tải")) {
                    FixNowToast.showWarning(this, msg);
                } else {
                    FixNowToast.showError(this, msg);
                }
                viewModel.clearToastMessage();
            }
        });

        viewModel.getSaveSuccess().observe(this, success -> {
            if (Boolean.TRUE.equals(success)) {
                viewModel.clearSaveSuccess();
                setResult(RESULT_OK);
                finish();
                UiMotionHelper.applyBackTransition(this);
            }
        });
    }

    private void bindUserProfile(@Nullable NguoiDung user) {
        if (user == null) {
            return;
        }
        String role = user.getVaiTro();
        if (Constants.ROLE_THO.equals(role)) {
            binding.tvProfileRoleBadge.setText(R.string.role_tho);
            binding.cardProfileTechSkills.setVisibility(View.VISIBLE);
            binding.cardProfileLandlord.setVisibility(View.GONE);
        } else if (Constants.ROLE_CHU_TRO.equals(role)) {
            binding.tvProfileRoleBadge.setText(R.string.role_chu_tro);
            binding.cardProfileLandlord.setVisibility(View.VISIBLE);
            binding.cardProfileTechSkills.setVisibility(View.GONE);
        } else {
            binding.tvProfileRoleBadge.setText(R.string.role_khach_hang);
            binding.cardProfileLandlord.setVisibility(View.GONE);
            binding.cardProfileTechSkills.setVisibility(View.GONE);
        }

        binding.tvProfileEmail.setText(user.getEmail() != null ? user.getEmail() : "---");

        String name = user.getHoTen() != null ? user.getHoTen().trim() : "";
        binding.tvProfileAvatarInitial.setText(!name.isEmpty() ? name.substring(0, 1).toUpperCase(Locale.getDefault()) : "F");

        if (!hasPopulatedForm) {
            hasPopulatedForm = true;
            binding.etProfileName.setText(name);
            binding.etProfilePhone.setText(user.getSoDienThoai() != null ? user.getSoDienThoai() : "");
            binding.etProfileBio.setText(user.getGioiThieu() != null ? user.getGioiThieu() : "");

            String savedAddr = user.getDiaChiGoc() != null ? user.getDiaChiGoc().trim() : "";
            binding.etProfileBaseAddress.setText(savedAddr);
            baseLat = user.getViDo();
            baseLng = user.getKinhDo();
            baseGeohash = user.getGeohash() != null ? user.getGeohash().trim() : "";
            if (!savedAddr.isEmpty() && user.hasValidBaseCoordinates()) {
                lastGpsResolvedAddress = savedAddr;
            }
            updateCoordStatusLabel();
        }
    }

    private void renderAvatar(@Nullable String url) {
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))) {
            binding.ivProfileAvatar.setVisibility(View.VISIBLE);
            binding.tvProfileAvatarInitial.setVisibility(View.GONE);
            Glide.with(this)
                    .load(url)
                    .circleCrop()
                    .into(binding.ivProfileAvatar);
        } else {
            binding.ivProfileAvatar.setVisibility(View.GONE);
            binding.tvProfileAvatarInitial.setVisibility(View.VISIBLE);
        }
    }

    private void applySelectedSkillChips(@Nullable List<String> skills) {
        List<String> safe = skills != null ? skills : new ArrayList<>();
        binding.chipSkillDien.setChecked(safe.contains(Constants.CAT_DIEN));
        binding.chipSkillNuoc.setChecked(safe.contains(Constants.CAT_NUOC));
        binding.chipSkillDieuHoa.setChecked(safe.contains(Constants.CAT_DIEU_HOA));
        binding.chipSkillMayTinh.setChecked(safe.contains(Constants.CAT_MAY_TINH));
        binding.chipSkillGiaDung.setChecked(safe.contains(Constants.CAT_GIA_DUNG));
    }

    private List<String> collectCheckedSkills() {
        List<String> selected = new ArrayList<>();
        if (binding.chipSkillDien.isChecked()) selected.add(Constants.CAT_DIEN);
        if (binding.chipSkillNuoc.isChecked()) selected.add(Constants.CAT_NUOC);
        if (binding.chipSkillDieuHoa.isChecked()) selected.add(Constants.CAT_DIEU_HOA);
        if (binding.chipSkillMayTinh.isChecked()) selected.add(Constants.CAT_MAY_TINH);
        if (binding.chipSkillGiaDung.isChecked()) selected.add(Constants.CAT_GIA_DUNG);
        return selected;
    }

    private void renderLandlordPropertiesList(@Nullable List<NhaTro> properties) {
        binding.layoutProfilePropertiesList.removeAllViews();
        if (properties == null || properties.isEmpty()) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);
        int gap = Math.round(8 * density);
        int iconSize = Math.round(36 * density);

        for (int i = 0; i < properties.size(); i++) {
            final int idx = i;
            final NhaTro item = properties.get(i);
            if (item == null) {
                continue;
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_card_rounded_soft);
            row.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) {
                rowParams.topMargin = gap;
            }
            row.setLayoutParams(rowParams);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(this);
            tvName.setText(item.getTenNhaTro() != null ? item.getTenNhaTro() : "---");
            tvName.setTextColor(ContextCompat.getColor(this, R.color.on_surface));
            tvName.setTextSize(14f);
            tvName.setTypeface(null, android.graphics.Typeface.BOLD);
            textCol.addView(tvName);

            if (item.getDiaChi() != null && !item.getDiaChi().trim().isEmpty()) {
                TextView tvAddr = new TextView(this);
                tvAddr.setText(item.getDiaChi().trim());
                tvAddr.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                tvAddr.setTextSize(12f);
                textCol.addView(tvAddr);
            }

            ImageButton btnEdit = new ImageButton(this);
            btnEdit.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
            btnEdit.setBackgroundResource(android.R.color.transparent);
            btnEdit.setImageResource(R.drawable.ic_edit);
            btnEdit.setColorFilter(ContextCompat.getColor(this, R.color.primary));
            btnEdit.setContentDescription("Sửa cơ sở");
            btnEdit.setOnClickListener(v -> showPropertyEditorDialog(idx, item));

            ImageButton btnDelete = new ImageButton(this);
            btnDelete.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
            btnDelete.setBackgroundResource(android.R.color.transparent);
            btnDelete.setImageResource(R.drawable.ic_delete);
            btnDelete.setColorFilter(ContextCompat.getColor(this, R.color.error));
            btnDelete.setContentDescription("Xóa cơ sở");
            btnDelete.setOnClickListener(v -> viewModel.deleteProperty(idx));

            row.addView(textCol);
            row.addView(btnEdit);
            row.addView(btnDelete);
            binding.layoutProfilePropertiesList.addView(row);
        }
    }

    private void showPropertyEditorDialog(int editIndex, @Nullable NhaTro existing) {
        if (propertyDialog != null && propertyDialog.isShowing()) {
            propertyDialog.dismiss();
        }
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(20 * density);
        int padTop = Math.round(8 * density);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padH, padTop, padH, 0);

        TextInputLayout tilName = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        tilName.setHint(getString(R.string.landlord_property_name_label));
        TextInputEditText etName = new TextInputEditText(tilName.getContext());
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        etName.setSingleLine(true);
        if (existing != null && existing.getTenNhaTro() != null) {
            etName.setText(existing.getTenNhaTro());
        }
        tilName.addView(etName);
        container.addView(tilName);

        TextInputLayout tilAddress = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        LinearLayout.LayoutParams addrParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        addrParams.topMargin = Math.round(12 * density);
        tilAddress.setLayoutParams(addrParams);
        tilAddress.setHint(getString(R.string.landlord_property_address_label));
        TextInputEditText etAddress = new TextInputEditText(tilAddress.getContext());
        etAddress.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS);
        if (existing != null && existing.getDiaChi() != null) {
            etAddress.setText(existing.getDiaChi());
        }
        tilAddress.addView(etAddress);
        container.addView(tilAddress);

        int titleRes = editIndex >= 0 ? R.string.profile_edit_property_title : R.string.landlord_dialog_title;
        propertyDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(titleRes)
                .setView(container)
                .setNegativeButton(R.string.forgot_password_cancel, null)
                .setPositiveButton("Lưu", (d, which) -> {
                    String propName = etName.getText() != null ? etName.getText().toString().trim() : "";
                    String propAddr = etAddress.getText() != null ? etAddress.getText().toString().trim() : "";
                    double lat = existing != null ? existing.getViDo() : 0.0;
                    double lng = existing != null ? existing.getKinhDo() : 0.0;
                    String hash = existing != null && existing.getGeohash() != null ? existing.getGeohash() : "";
                    NhaTro updated = new NhaTro(propName, propAddr, lat, lng, hash);
                    if (editIndex >= 0) {
                        viewModel.editProperty(editIndex, updated);
                    } else {
                        viewModel.addProperty(updated);
                    }
                })
                .create();
        propertyDialog.show();
    }

    private void handleUseGpsClicked() {
        if (LocationHelper.hasLocationPermission(this)) {
            fetchBaseAddressFromGps();
        } else {
            gpsPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void openMapPickerForBaseAddress() {
        String currentText = binding.etProfileBaseAddress.getText() != null
                ? binding.etProfileBaseAddress.getText().toString().trim()
                : "";
        Intent intent = MapPickerActivity.createIntent(this, baseLat, baseLng, currentText);
        mapPickerLauncher.launch(intent);
        UiMotionHelper.applyForwardTransition(this);
    }

    private void fetchBaseAddressFromGps() {
        binding.btnProfileUseGps.setEnabled(false);
        binding.btnProfilePickMap.setEnabled(false);
        binding.tvProfileCoordStatus.setText(R.string.base_address_fetching_gps);
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            AddressGeocoderHelper.reverseGeocode(this, latitude, longitude, result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                updateActionButtonsState();
                baseLat = result.lat;
                baseLng = result.lng;
                baseGeohash = result.geohash;
                lastGpsResolvedAddress = result.addressText;
                binding.etProfileBaseAddress.setText(result.addressText);
                binding.etProfileBaseAddress.setSelection(result.addressText.length());
                updateCoordStatusLabel();
            });
        });
    }

    private void updateCoordStatusLabel() {
        if (baseLat != 0.0 || baseLng != 0.0) {
            binding.tvProfileCoordStatus.setText(String.format(
                    Locale.US,
                    getString(R.string.base_address_coord_ready),
                    baseLat,
                    baseLng
            ));
        } else {
            binding.tvProfileCoordStatus.setText(R.string.base_address_coord_pending);
        }
    }

    private void updateActionButtonsState() {
        boolean hasProfile = viewModel.getUserProfile().getValue() != null;
        boolean loading = Boolean.TRUE.equals(viewModel.getIsLoading().getValue());
        boolean uploading = Boolean.TRUE.equals(viewModel.getIsUploadingAvatar().getValue());
        boolean saving = Boolean.TRUE.equals(viewModel.getIsSaving().getValue()) || isGeocodingAddress;
        binding.btnChangeAvatar.setEnabled(hasProfile && !loading && !uploading && !saving);
        binding.btnProfileUseGps.setEnabled(hasProfile && !loading && !uploading && !saving);
        binding.btnProfilePickMap.setEnabled(hasProfile && !loading && !uploading && !saving);
        binding.btnSaveProfile.setEnabled(hasProfile && !loading && !uploading && !saving);
    }

    private void submitProfileSave() {
        if (isGeocodingAddress) {
            return;
        }
        NguoiDung user = viewModel.getUserProfile().getValue();
        if (user != null && Constants.ROLE_THO.equals(user.getVaiTro())) {
            viewModel.setSelectedSkills(collectCheckedSkills());
        }
        String name = binding.etProfileName.getText() != null ? binding.etProfileName.getText().toString() : "";
        String phone = binding.etProfilePhone.getText() != null ? binding.etProfilePhone.getText().toString() : "";
        String bio = binding.etProfileBio.getText() != null ? binding.etProfileBio.getText().toString() : "";
        String rawAddr = binding.etProfileBaseAddress.getText() != null
                ? binding.etProfileBaseAddress.getText().toString().trim()
                : "";

        if (rawAddr.isEmpty()) {
            baseLat = 0.0;
            baseLng = 0.0;
            baseGeohash = "";
            lastGpsResolvedAddress = "";
            viewModel.saveProfile(name, phone, bio, "", 0.0, 0.0, "");
            return;
        }

        boolean needsForwardGeocode = !rawAddr.equals(lastGpsResolvedAddress) || (baseLat == 0.0 && baseLng == 0.0);
        if (!needsForwardGeocode) {
            viewModel.saveProfile(name, phone, bio, rawAddr, baseLat, baseLng, baseGeohash);
            return;
        }

        isGeocodingAddress = true;
        binding.progressSaveProfile.setVisibility(View.VISIBLE);
        binding.btnSaveProfile.setText("");
        updateActionButtonsState();

        AddressGeocoderHelper.forwardGeocode(this, rawAddr, baseLat, baseLng, result -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            isGeocodingAddress = false;
            binding.progressSaveProfile.setVisibility(View.GONE);
            binding.btnSaveProfile.setText(R.string.profile_save_btn);
            updateActionButtonsState();

            baseLat = result.lat;
            baseLng = result.lng;
            baseGeohash = result.geohash;
            lastGpsResolvedAddress = result.addressText;
            updateCoordStatusLabel();

            viewModel.saveProfile(name, phone, bio, result.addressText, baseLat, baseLng, baseGeohash);
        });
    }

    @Override
    protected void onDestroy() {
        if (propertyDialog != null && propertyDialog.isShowing()) {
            propertyDialog.dismiss();
        }
        propertyDialog = null;
        super.onDestroy();
    }
}
