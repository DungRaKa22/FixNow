package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityLoginBinding;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthRepository authRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authRepository = AuthRepository.getInstance();

        // Kiểm tra phiên đăng nhập đã có sẵn
        if (authRepository.isUserLoggedIn()) {
            checkExistingSession();
        }

        setupViews();
    }

    private void setupViews() {
        binding.btnLogin.setOnClickListener(v -> performLogin());

        binding.tvGoToRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterRoleActivity.class);
            startActivity(intent);
        });
    }

    private void checkExistingSession() {
        setLoading(true);
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                setLoading(false);
                navigateToHome(user);
            }

            @Override
            public void onError(Exception exception) {
                setLoading(false);
                // Phiên cũ bị lỗi hoặc không có hồ sơ, tiếp tục hiển thị màn hình đăng nhập
            }
        });
    }

    private void performLogin() {
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";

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

        setLoading(true);

        authRepository.loginWithEmail(email, password, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                setLoading(false);
                Toast.makeText(LoginActivity.this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();
                navigateToHome(user);
            }

            @Override
            public void onError(Exception exception) {
                setLoading(false);
                String msg = exception.getMessage() != null ? exception.getMessage() : "Đăng nhập thất bại";
                Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void navigateToHome(NguoiDung user) {
        Class<?> targetClass = AuthRepository.resolveDestinationClass(user != null ? user.getVaiTro() : null);
        Intent intent = new Intent(LoginActivity.this, targetClass);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean isLoading) {
        binding.progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnLogin.setEnabled(!isLoading);
        binding.btnLogin.setText(isLoading ? "" : "ĐĂNG NHẬP");
    }
}
