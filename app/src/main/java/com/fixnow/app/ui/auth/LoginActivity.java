package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityLoginBinding;
import com.fixnow.app.ui.viewmodel.LoginViewModel;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private LoginViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);

        setupViews();
        observeViewModel();

        // Kiểm tra phiên đăng nhập đã có sẵn ở lần khởi tạo đầu tiên
        if (savedInstanceState == null && viewModel.isUserLoggedIn()) {
            viewModel.checkExistingSession();
        }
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

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, isLoading -> setLoading(Boolean.TRUE.equals(isLoading)));

        bindFieldError(viewModel.getEmailError(), binding.tilEmail, binding.etEmail);
        bindFieldError(viewModel.getPasswordError(), binding.tilPassword, binding.etPassword);

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                int duration = "Đăng nhập thành công!".equals(message)
                        ? Toast.LENGTH_SHORT
                        : Toast.LENGTH_LONG;
                Toast.makeText(LoginActivity.this, message, duration).show();
                viewModel.clearToastMessage();
            }
        });

        viewModel.getLoginSuccessUser().observe(this, user -> {
            if (user != null) {
                viewModel.clearNavigationEvents();
                if (!isFinishing() && !isDestroyed()) {
                    navigateToHome(user);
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

    private void openRegisterScreen() {
        Intent intent = new Intent(LoginActivity.this, RegisterRoleActivity.class);
        startActivity(intent);
    }

    private void performLogin() {
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
        viewModel.login(email, password);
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
