package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.fixnow.app.R;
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

        binding.etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                performLogin();
                return true;
            }
            return false;
        });

        binding.tabLogin.setOnClickListener(v -> binding.etEmail.requestFocus());
        binding.tabRegister.setOnClickListener(v -> openRegisterScreen());
        binding.tvGoToRegister.setOnClickListener(v -> openRegisterScreen());
    }

    private void openRegisterScreen() {
        Intent intent = new Intent(LoginActivity.this, RegisterRoleActivity.class);
        startActivity(intent);
    }

    private void checkExistingSession() {
        setLoading(true);
        authRepository.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                navigateToHome(user);
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                // Phiên cũ bị lỗi hoặc không có hồ sơ, tiếp tục hiển thị màn hình đăng nhập
            }
        });
    }

    private void performLogin() {
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";

        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);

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

        setLoading(true);

        authRepository.loginWithEmail(email, password, new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                Toast.makeText(LoginActivity.this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();
                navigateToHome(user);
            }

            @Override
            public void onError(Exception exception) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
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
        binding.tabRegister.setEnabled(!isLoading);
        binding.tvGoToRegister.setEnabled(!isLoading);
        binding.btnLogin.setText(isLoading ? "" : getString(R.string.btn_login));
    }
}
