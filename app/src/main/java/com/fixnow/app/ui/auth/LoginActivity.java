package com.fixnow.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;

import com.fixnow.app.R;
import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.databinding.ActivityLoginBinding;
import com.fixnow.app.ui.common.FixNowToast;
import com.fixnow.app.ui.viewmodel.LoginViewModel;
import com.fixnow.app.utils.GoogleSignInHelper;
import com.fixnow.app.utils.UiMotionHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private LoginViewModel viewModel;
    private AlertDialog forgotPasswordDialog;
    private TextInputLayout forgotEmailLayout;
    private Button forgotSubmitButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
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
        UiMotionHelper.attachPressScale(binding.btnLogin);
        UiMotionHelper.attachPressScale(binding.btnGoogleSignIn);
        UiMotionHelper.attachPressScale(binding.btnExploreOnboarding);

        binding.btnLogin.setOnClickListener(v -> performLogin());
        binding.btnGoogleSignIn.setOnClickListener(v -> launchGoogleSignIn());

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
        binding.tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        binding.btnExploreOnboarding.setOnClickListener(v ->
                OnboardingDialogFragment.showSafe(getSupportFragmentManager())
        );
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, isLoading -> setLoading(Boolean.TRUE.equals(isLoading)));

        bindFieldError(viewModel.getEmailError(), binding.tilEmail, binding.etEmail);
        bindFieldError(viewModel.getPasswordError(), binding.tilPassword, binding.etPassword);

        viewModel.getToastMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                if ("Đăng nhập thành công!".equals(message) || message.contains("Đã gửi email")) {
                    FixNowToast.showSuccess(LoginActivity.this, message);
                } else {
                    FixNowToast.showError(LoginActivity.this, message);
                }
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

        viewModel.getGoogleOnboardingEvent().observe(this, pendingUser -> {
            if (pendingUser != null) {
                viewModel.clearNavigationEvents();
                if (!isFinishing() && !isDestroyed()) {
                    navigateToGoogleOnboarding(pendingUser);
                }
            }
        });

        viewModel.getResetEmailError().observe(this, error -> {
            if (forgotEmailLayout != null) {
                forgotEmailLayout.setError(error);
            }
        });

        viewModel.getIsResettingPassword().observe(this, resetting -> {
            if (forgotSubmitButton != null) {
                boolean busy = Boolean.TRUE.equals(resetting);
                forgotSubmitButton.setEnabled(!busy);
                forgotSubmitButton.setText(busy ? "Đang gửi..." : getString(R.string.forgot_password_submit));
            }
        });

        viewModel.getResetEmailSent().observe(this, sent -> {
            if (Boolean.TRUE.equals(sent)) {
                dismissForgotPasswordDialog();
                viewModel.clearResetState();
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
        UiMotionHelper.applyForwardTransition(this);
    }

    private void performLogin() {
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
        viewModel.login(email, password);
    }

    private void launchGoogleSignIn() {
        viewModel.setExternalAuthLoading(true);
        GoogleSignInHelper.launchGoogleSignIn(this, new GoogleSignInHelper.Listener() {
            @Override
            public void onIdTokenReceived(@NonNull String idToken) {
                viewModel.loginWithGoogleIdToken(idToken);
            }

            @Override
            public void onProviderAuthenticated() {
                viewModel.onGoogleProviderSignInCompleted();
            }

            @Override
            public void onCancelled() {
                viewModel.onGoogleSignInCancelled();
            }

            @Override
            public void onError(@NonNull String message) {
                viewModel.onGoogleSignInFailed(message);
            }
        });
    }

    private void navigateToHome(NguoiDung user) {
        Class<?> targetClass = AuthRepository.resolveDestinationClass(user != null ? user.getVaiTro() : null);
        Intent intent = new Intent(LoginActivity.this, targetClass);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        UiMotionHelper.applyForwardTransition(this);
        finish();
    }

    private void navigateToGoogleOnboarding(AuthRepository.PendingGoogleUser pendingUser) {
        Intent intent = new Intent(LoginActivity.this, RegisterRoleActivity.class);
        intent.putExtra(RegisterRoleActivity.EXTRA_GOOGLE_ONBOARDING, true);
        intent.putExtra(RegisterRoleActivity.EXTRA_GOOGLE_NAME, pendingUser.getDisplayName());
        intent.putExtra(RegisterRoleActivity.EXTRA_GOOGLE_EMAIL, pendingUser.getEmail());
        intent.putExtra(RegisterRoleActivity.EXTRA_GOOGLE_PHOTO_URL, pendingUser.getPhotoUrl());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        UiMotionHelper.applyForwardTransition(this);
        finish();
    }

    private void showForgotPasswordDialog() {
        dismissForgotPasswordDialog();
        viewModel.clearResetState();

        int padH = Math.round(20 * getResources().getDisplayMetrics().density);
        int padTop = Math.round(8 * getResources().getDisplayMetrics().density);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padH, padTop, padH, 0);

        TextInputLayout tilResetEmail = new TextInputLayout(
                this,
                null,
                com.google.android.material.R.attr.textInputOutlinedStyle
        );
        tilResetEmail.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        tilResetEmail.setHint(getString(R.string.email_label));

        TextInputEditText etResetEmail = new TextInputEditText(tilResetEmail.getContext());
        etResetEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etResetEmail.setSingleLine(true);
        if (binding.etEmail.getText() != null) {
            etResetEmail.setText(binding.etEmail.getText().toString().trim());
        }
        tilResetEmail.addView(etResetEmail);
        container.addView(tilResetEmail);

        forgotEmailLayout = tilResetEmail;

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.forgot_password_title)
                .setMessage(R.string.forgot_password_message)
                .setView(container)
                .setNegativeButton(R.string.forgot_password_cancel, (d, which) -> viewModel.clearResetState())
                .setPositiveButton(R.string.forgot_password_submit, null)
                .create();

        dialog.setOnShowListener(d -> {
            forgotSubmitButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (forgotSubmitButton != null) {
                forgotSubmitButton.setOnClickListener(v -> {
                    String enteredEmail = etResetEmail.getText() != null ? etResetEmail.getText().toString() : "";
                    viewModel.sendPasswordReset(enteredEmail);
                });
            }
        });
        dialog.setOnDismissListener(d -> {
            forgotPasswordDialog = null;
            forgotEmailLayout = null;
            forgotSubmitButton = null;
        });

        forgotPasswordDialog = dialog;
        dialog.show();
    }

    private void dismissForgotPasswordDialog() {
        if (forgotPasswordDialog != null && forgotPasswordDialog.isShowing()) {
            forgotPasswordDialog.dismiss();
        }
        forgotPasswordDialog = null;
        forgotEmailLayout = null;
        forgotSubmitButton = null;
    }

    @Override
    protected void onDestroy() {
        dismissForgotPasswordDialog();
        super.onDestroy();
    }

    private void setLoading(boolean isLoading) {
        binding.progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnLogin.setEnabled(!isLoading);
        binding.btnGoogleSignIn.setEnabled(!isLoading);
        binding.tabRegister.setEnabled(!isLoading);
        binding.tvGoToRegister.setEnabled(!isLoading);
        binding.tvForgotPassword.setEnabled(!isLoading);
        binding.btnExploreOnboarding.setEnabled(!isLoading);
        binding.btnLogin.setText(isLoading ? "" : getString(R.string.btn_login));
    }
}
