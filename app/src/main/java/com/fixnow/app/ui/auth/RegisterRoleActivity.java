package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.NhaTro;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityRegisterRoleBinding;
import com.fixnow.app.utils.Constants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RegisterRoleActivity extends AppCompatActivity {

    private ActivityRegisterRoleBinding binding;
    private AuthRepository authRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterRoleBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authRepository = AuthRepository.getInstance();

        setupViews();
    }

    private void setupViews() {
        // Xử lý chuyển đổi vai trò
        binding.rgRole.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == binding.rbTho.getId()) {
                binding.layoutTechnicianSkills.setVisibility(View.VISIBLE);
                binding.layoutLandlord.setVisibility(View.GONE);
            } else if (checkedId == binding.rbChuTro.getId()) {
                binding.layoutLandlord.setVisibility(View.VISIBLE);
                binding.layoutTechnicianSkills.setVisibility(View.GONE);
            } else {
                binding.layoutTechnicianSkills.setVisibility(View.GONE);
                binding.layoutLandlord.setVisibility(View.GONE);
            }
        });

        binding.btnRegister.setOnClickListener(v -> performRegister());

        binding.tvGoToLogin.setOnClickListener(v -> finish());
    }

    private void performRegister() {
        String fullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
        String phone = binding.etPhone.getText() != null ? binding.etPhone.getText().toString().trim() : "";
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";

        if (fullName.isEmpty()) {
            binding.tilFullName.setError("Vui lòng nhập họ và tên");
            return;
        } else {
            binding.tilFullName.setError(null);
        }

        if (phone.isEmpty()) {
            binding.tilPhone.setError("Vui lòng nhập số điện thoại");
            return;
        } else {
            binding.tilPhone.setError(null);
        }

        if (!AuthRepository.isValidEmail(email)) {
            binding.tilEmail.setError("Vui lòng nhập email hợp lệ");
            return;
        } else {
            binding.tilEmail.setError(null);
        }

        if (!AuthRepository.isValidPassword(password)) {
            binding.tilPassword.setError("Mật khẩu phải từ 6 ký tự trở lên");
            return;
        } else {
            binding.tilPassword.setError(null);
        }

        NguoiDung profile = new NguoiDung();
        profile.setHoTen(fullName);
        profile.setSoDienThoai(phone);
        profile.setEmail(email);

        int checkedRoleId = binding.rgRole.getCheckedRadioButtonId();
        if (checkedRoleId == binding.rbTho.getId()) {
            profile.setVaiTro(Constants.ROLE_THO);
            profile.setTrangThaiTrucTuyen(true);

            List<String> skills = new ArrayList<>();
            if (binding.chipDien.isChecked()) skills.add(Constants.CAT_DIEN);
            if (binding.chipNuoc.isChecked()) skills.add(Constants.CAT_NUOC);
            if (binding.chipDieuHoa.isChecked()) skills.add(Constants.CAT_DIEU_HOA);
            if (binding.chipMayTinh.isChecked()) skills.add(Constants.CAT_MAY_TINH);
            if (binding.chipGiaDung.isChecked()) skills.add(Constants.CAT_GIA_DUNG);

            if (skills.isEmpty()) {
                Toast.makeText(this, "Thợ sửa chữa phải chọn ít nhất 1 chuyên môn kỹ năng", Toast.LENGTH_SHORT).show();
                return;
            }
            profile.setKyNang(skills);

        } else if (checkedRoleId == binding.rbChuTro.getId()) {
            profile.setVaiTro(Constants.ROLE_CHU_TRO);

            String propName = binding.etPropertyName.getText() != null ? binding.etPropertyName.getText().toString().trim() : "";
            String propAddr = binding.etPropertyAddress.getText() != null ? binding.etPropertyAddress.getText().toString().trim() : "";

            if (propName.isEmpty()) {
                binding.tilPropertyName.setError("Vui lòng nhập tên nhà trọ");
                return;
            } else {
                binding.tilPropertyName.setError(null);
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
                setLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Đăng ký thất bại";
                Toast.makeText(RegisterRoleActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean isLoading) {
        binding.progressBarRegister.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setEnabled(!isLoading);
        binding.btnRegister.setText(isLoading ? "" : "HOÀN TẤT ĐĂNG KÝ");
    }
}
