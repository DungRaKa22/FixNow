package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityRegisterRoleBinding;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.FixBotFeedbackHelper;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RegisterRoleActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_ROLE = "state_selected_role";

    private ActivityRegisterRoleBinding binding;
    private AuthRepository authRepository;
    private String selectedRole = Constants.ROLE_KHACH_HANG;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterRoleBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            String restoredRole = savedInstanceState.getString(STATE_SELECTED_ROLE);
            if (restoredRole != null) {
                selectedRole = restoredRole;
            }
        }

        authRepository = AuthRepository.getInstance();
        setupViews();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SELECTED_ROLE, selectedRole);
    }

    private void setupViews() {
        binding.toolbarRegister.setNavigationOnClickListener(v -> finish());

        binding.cardRoleKhachHang.setOnClickListener(v -> selectRole(Constants.ROLE_KHACH_HANG));
        binding.cardRoleChuTro.setOnClickListener(v -> selectRole(Constants.ROLE_CHU_TRO));
        binding.cardRoleTho.setOnClickListener(v -> selectRole(Constants.ROLE_THO));

        selectRole(selectedRole);

        binding.btnRegister.setOnClickListener(v -> performRegister());
        binding.tvGoToLogin.setOnClickListener(v -> finish());
    }

    private void selectRole(String role) {
        selectedRole = role != null ? role : Constants.ROLE_KHACH_HANG;

        boolean isCustomer = Constants.ROLE_KHACH_HANG.equals(selectedRole);
        boolean isLandlord = Constants.ROLE_CHU_TRO.equals(selectedRole);
        boolean isTech = Constants.ROLE_THO.equals(selectedRole);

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
        if (!isLandlord) {
            binding.tilPropertyName.setError(null);
        }

        binding.tvMascotSpeech.setText(FixBotFeedbackHelper.getRoleWelcomeSpeech(selectedRole));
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
        String fullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
        String phone = binding.etPhone.getText() != null ? binding.etPhone.getText().toString().trim() : "";
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";

        binding.tilFullName.setError(null);
        binding.tilPhone.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tilPropertyName.setError(null);

        if (fullName.isEmpty()) {
            binding.tilFullName.setError("Vui lòng nhập họ và tên");
            binding.etFullName.requestFocus();
            return;
        }

        if (phone.isEmpty()) {
            binding.tilPhone.setError("Vui lòng nhập số điện thoại");
            binding.etPhone.requestFocus();
            return;
        }

        if (!AuthRepository.isValidEmail(email)) {
            binding.tilEmail.setError("Vui lòng nhập email hợp lệ");
            binding.etEmail.requestFocus();
            return;
        }

        if (!AuthRepository.isValidPassword(password)) {
            binding.tilPassword.setError("Mật khẩu phải từ 6 ký tự trở lên");
            binding.etPassword.requestFocus();
            return;
        }

        NguoiDung profile = new NguoiDung();
        profile.setHoTen(fullName);
        profile.setSoDienThoai(phone);
        profile.setEmail(email);

        if (Constants.ROLE_THO.equals(selectedRole)) {
            profile.setVaiTro(Constants.ROLE_THO);
            profile.setTrangThaiTrucTuyen(true);

            List<String> skills = collectSelectedSkills();
            if (skills.isEmpty()) {
                Toast.makeText(this, "Thợ sửa chữa phải chọn ít nhất 1 chuyên môn kỹ năng", Toast.LENGTH_SHORT).show();
                return;
            }
            profile.setKyNang(skills);

        } else if (Constants.ROLE_CHU_TRO.equals(selectedRole)) {
            profile.setVaiTro(Constants.ROLE_CHU_TRO);

            String propName = binding.etPropertyName.getText() != null ? binding.etPropertyName.getText().toString().trim() : "";
            String propAddr = binding.etPropertyAddress.getText() != null ? binding.etPropertyAddress.getText().toString().trim() : "";

            if (propName.isEmpty()) {
                binding.tilPropertyName.setError("Vui lòng nhập tên nhà trọ");
                binding.etPropertyName.requestFocus();
                return;
            }

            NhaTro nhaTro = new NhaTro(propName, propAddr, 0.0, 0.0, "");
            profile.setDanhSachNhaTro(Collections.singletonList(nhaTro));

        } else {
            profile.setVaiTro(Constants.ROLE_KHACH_HANG);
        }

        setLoading(true);

        authRepository.registerUser(email, password, profile, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung createdUser) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                Toast.makeText(RegisterRoleActivity.this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show();
                Class<?> targetClass = AuthRepository.resolveDestinationClass(createdUser.getVaiTro());
                Intent intent = new Intent(RegisterRoleActivity.this, targetClass);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Đăng ký thất bại";
                Toast.makeText(RegisterRoleActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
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

    private void setLoading(boolean isLoading) {
        binding.progressBarRegister.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setEnabled(!isLoading);
        binding.btnRegister.setText(isLoading ? "" : getString(R.string.btn_register));
    }
}
