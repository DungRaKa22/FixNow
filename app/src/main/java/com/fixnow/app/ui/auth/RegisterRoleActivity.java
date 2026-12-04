package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityRegisterRoleBinding;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.RegisterRoleViewModel;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.GoogleSignInHelper;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

public class RegisterRoleActivity extends AppCompatActivity {

    public static final String EXTRA_GOOGLE_ONBOARDING = "extra_google_onboarding";
    public static final String EXTRA_GOOGLE_NAME = "extra_google_name";
    public static final String EXTRA_GOOGLE_EMAIL = "extra_google_email";
    public static final String EXTRA_GOOGLE_PHOTO_URL = "extra_google_photo_url";

    private ActivityRegisterRoleBinding binding;
    private RegisterRoleViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterRoleBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(RegisterRoleViewModel.class);

        Intent launchIntent = getIntent();
        boolean isGoogleOnboarding = launchIntent != null
                && launchIntent.getBooleanExtra(EXTRA_GOOGLE_ONBOARDING, false);
        String googleName = launchIntent != null ? launchIntent.getStringExtra(EXTRA_GOOGLE_NAME) : null;
        String googlePhotoUrl = launchIntent != null ? launchIntent.getStringExtra(EXTRA_GOOGLE_PHOTO_URL) : null;
        if (isGoogleOnboarding) {
            viewModel.enableGoogleOnboardingMode(googleName, googlePhotoUrl);
        }

        setupViews();
        observeViewModel();

        if (isGoogleOnboarding && savedInstanceState == null) {
            String trimmedGoogleName = googleName != null ? googleName.trim() : "";
            String currentFullName = binding.etFullName.getText() != null
                    ? binding.etFullName.getText().toString().trim()
                    : "";
            if (!trimmedGoogleName.isEmpty() && currentFullName.isEmpty()) {
                binding.etFullName.setText(trimmedGoogleName);
            }
        }
    }

    private void setupViews() {
        binding.toolbarRegister.setNavigationOnClickListener(v -> handleBackExit());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackExit();
            }
        });

        UiMotionHelper.attachPressScale(binding.cardRoleKhachHang);
        UiMotionHelper.attachPressScale(binding.cardRoleChuTro);
        UiMotionHelper.attachPressScale(binding.cardRoleTho);
        UiMotionHelper.attachPressScale(binding.btnRegister);

        binding.cardRoleKhachHang.setOnClickListener(v -> viewModel.selectRole(Constants.ROLE_KHACH_HANG));
        binding.cardRoleChuTro.setOnClickListener(v -> viewModel.selectRole(Constants.ROLE_CHU_TRO));
        binding.cardRoleTho.setOnClickListener(v -> viewModel.selectRole(Constants.ROLE_THO));

        binding.btnRegister.setOnClickListener(v -> performRegister());
        binding.tvGoToLogin.setOnClickListener(v -> {
            finish();
            UiMotionHelper.applyBackTransition(this);
        });
    }

    private void observeViewModel() {
        viewModel.getIsGoogleOnboardingMode().observe(this, googleMode ->
                applyGoogleOnboardingUi(Boolean.TRUE.equals(googleMode))
        );

        viewModel.getSelectedRole().observe(this, this::renderSelectedRole);

        viewModel.getMascotSpeech().observe(this, speech -> {
            if (speech != null) {
                binding.tvMascotSpeech.setText(speech);
            }
        });

        viewModel.getIsLoading().observe(this, isLoading -> setLoading(Boolean.TRUE.equals(isLoading)));

        bindFieldError(viewModel.getFullNameError(), binding.tilFullName, binding.etFullName);
        bindFieldError(viewModel.getPhoneError(), binding.tilPhone, binding.etPhone);
        bindFieldError(viewModel.getEmailError(), binding.tilEmail, binding.etEmail);
        bindFieldError(viewModel.getPasswordError(), binding.tilPassword, binding.etPassword);
        bindFieldError(viewModel.getPropertyNameError(), binding.tilPropertyName, binding.etPropertyName);

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                if ("Đăng ký thành công!".equals(message)) {
                    FixNowToast.showSuccess(RegisterRoleActivity.this, message);
                } else if ("Thợ sửa chữa phải chọn ít nhất 1 chuyên môn kỹ năng".equals(message)) {
                    FixNowToast.showWarning(RegisterRoleActivity.this, message);
                } else {
                    FixNowToast.showError(RegisterRoleActivity.this, message);
                }
                viewModel.clearToastMessage();
            }
        });

        viewModel.getRegisteredUser().observe(this, createdUser -> {
            if (createdUser != null) {
                viewModel.clearNavigationEvents();
                if (!isFinishing() && !isDestroyed()) {
                    navigateToHome(createdUser);
                }
            }
        });
    }

    private void bindFieldError(LiveData<String> errorLiveData, TextInputLayout inputLayout, View focusTarget) {
        errorLiveData.observe(this, error -> {
            inputLayout.setError(error);
            if (error != null) {
                focusTarget.requestFocus();
            }
        });
    }

    private void renderSelectedRole(String role) {
        String currentRole = role != null ? role : Constants.ROLE_KHACH_HANG;

        boolean isCustomer = Constants.ROLE_KHACH_HANG.equals(currentRole);
        boolean isLandlord = Constants.ROLE_CHU_TRO.equals(currentRole);
        boolean isTech = Constants.ROLE_THO.equals(currentRole);

        updateRoleCardStyle(
                binding.cardRoleKhachHang,
                binding.iconBoxKhachHang,
                binding.ivIconKhachHang,
                binding.tvTitleKhachHang,
                binding.rbRoleKhachHang,
                isCustomer,
                R.color.primary
        );
        updateRoleCardStyle(
                binding.cardRoleChuTro,
                binding.iconBoxChuTro,
                binding.ivIconChuTro,
                binding.tvTitleChuTro,
                binding.rbRoleChuTro,
                isLandlord,
                R.color.primary
        );
        updateRoleCardStyle(
                binding.cardRoleTho,
                binding.iconBoxTho,
                binding.ivIconTho,
                binding.tvTitleTho,
                binding.rbRoleTho,
                isTech,
                R.color.secondary_container
        );

        binding.layoutTechnicianSkills.setVisibility(isTech ? View.VISIBLE : View.GONE);
        binding.layoutLandlord.setVisibility(isLandlord ? View.VISIBLE : View.GONE);
    }

    private void updateRoleCardStyle(
            MaterialCardView card,
            MaterialCardView iconBox,
            ImageView iconView,
            TextView titleView,
            MaterialRadioButton radioButton,
            boolean isSelected,
            @ColorRes int unselectedIconTintColorRes) {
        int bgColor = ContextCompat.getColor(
                this,
                isSelected ? R.color.surface_container_low : R.color.surface_container_lowest
        );
        int strokeColor = ContextCompat.getColor(
                this,
                isSelected ? R.color.primary : R.color.outline_variant
        );
        int iconBoxColor = ContextCompat.getColor(
                this,
                isSelected ? R.color.primary : R.color.surface_container_high
        );
        int iconTint = ContextCompat.getColor(
                this,
                isSelected ? R.color.on_primary : unselectedIconTintColorRes
        );
        int titleColor = ContextCompat.getColor(
                this,
                isSelected ? R.color.primary : R.color.on_surface
        );

        card.setCardBackgroundColor(bgColor);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(dpToPx(isSelected ? 2 : 1));
        iconBox.setCardBackgroundColor(iconBoxColor);
        ImageViewCompat.setImageTintList(iconView, ColorStateList.valueOf(iconTint));
        titleView.setTextColor(titleColor);
        radioButton.setChecked(isSelected);
    }

    private int dpToPx(int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        ));
    }

    private void performRegister() {
        String fullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString() : "";
        String phone = binding.etPhone.getText() != null ? binding.etPhone.getText().toString() : "";
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
        String propName = binding.etPropertyName.getText() != null ? binding.etPropertyName.getText().toString() : "";
        String propAddr = binding.etPropertyAddress.getText() != null ? binding.etPropertyAddress.getText().toString() : "";
        List<String> skills = collectSelectedSkills();

        viewModel.register(fullName, phone, email, password, skills, propName, propAddr);
    }

    private void navigateToHome(NguoiDung createdUser) {
        Class<?> targetClass = AuthRepository.resolveDestinationClass(
                createdUser != null ? createdUser.getVaiTro() : null
        );
        Intent intent = new Intent(RegisterRoleActivity.this, targetClass);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        UiMotionHelper.applyForwardTransition(this);
        finish();
    }

    private List<String> collectSelectedSkills() {
        List<String> skills = new ArrayList<>();
        if (binding.chipDien.isChecked()) skills.add(Constants.CAT_DIEN);
        if (binding.chipNuoc.isChecked()) skills.add(Constants.CAT_NUOC);
        if (binding.chipDieuHoa.isChecked()) skills.add(Constants.CAT_DIEU_HOA);
        if (binding.chipMayTinh.isChecked()) skills.add(Constants.CAT_MAY_TINH);
        if (binding.chipGiaDung.isChecked()) skills.add(Constants.CAT_GIA_DUNG);
        return skills;
    }

    private void applyGoogleOnboardingUi(boolean googleMode) {
        if (googleMode) {
            binding.toolbarRegister.setTitle(R.string.toolbar_google_onboarding_title);
            binding.tvRegisterSubtitle.setText(R.string.google_onboarding_subtitle);
            binding.tilEmail.setVisibility(View.GONE);
            binding.tilPassword.setVisibility(View.GONE);
            binding.layoutLoginLink.setVisibility(View.GONE);
        } else {
            binding.toolbarRegister.setTitle(R.string.toolbar_register_title);
            binding.tvRegisterSubtitle.setText(R.string.register_subtitle);
            binding.tilEmail.setVisibility(View.VISIBLE);
            binding.tilPassword.setVisibility(View.VISIBLE);
            binding.layoutLoginLink.setVisibility(View.VISIBLE);
        }
        if (!Boolean.TRUE.equals(viewModel.getIsLoading().getValue())) {
            binding.btnRegister.setText(googleMode
                    ? R.string.btn_complete_google_profile
                    : R.string.btn_register);
        }
    }

    private void handleBackExit() {
        if (Boolean.TRUE.equals(viewModel.getIsGoogleOnboardingMode().getValue())) {
            viewModel.cancelGoogleOnboarding();
            GoogleSignInHelper.clearCredentialState(this);
            startActivity(new Intent(RegisterRoleActivity.this, LoginActivity.class));
            UiMotionHelper.applyBackTransition(this);
            finish();
            return;
        }
        finish();
        UiMotionHelper.applyBackTransition(this);
    }

    private void setLoading(boolean isLoading) {
        binding.progressBarRegister.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setEnabled(!isLoading);
        boolean googleMode = Boolean.TRUE.equals(viewModel.getIsGoogleOnboardingMode().getValue());
        binding.btnRegister.setText(isLoading
                ? ""
                : getString(googleMode ? R.string.btn_complete_google_profile : R.string.btn_register));
    }
}
