package com.fixnow.app.utils;

import android.app.Activity;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException;
import androidx.credentials.exceptions.GetCredentialUnsupportedException;
import androidx.credentials.exceptions.NoCredentialException;

import com.fixnow.app.BuildConfig;
import com.google.android.gms.tasks.Task;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.OAuthProvider;

import java.util.Locale;

/**
 * Điều phối đăng nhập Google thông qua Android {@link CredentialManager} (1 chạm)
 * và tự động dự phòng sang {@link FirebaseAuth#startActivityForSignInWithProvider}
 * với {@link OAuthProvider} ({@code google.com}) trên thiết bị/máy ảo chưa đăng nhập Gmail hệ thống
 * hoặc khi cấu hình chưa cung cấp {@code default_web_client_id}.
 */
public final class GoogleSignInHelper {

    public interface Listener {
        void onIdTokenReceived(@NonNull String idToken);

        void onProviderAuthenticated();

        void onCancelled();

        void onError(@NonNull String message);
    }

    private GoogleSignInHelper() {
    }

    public static void launchGoogleSignIn(@NonNull Activity activity, @NonNull Listener listener) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            listener.onCancelled();
            return;
        }

        String webClientId = resolveWebClientId(activity);
        if (webClientId.isEmpty()) {
            launchWebOAuthFallback(activity, listener);
            return;
        }

        try {
            GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build();

            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build();

            CredentialManager credentialManager = CredentialManager.create(activity);
            credentialManager.getCredentialAsync(
                    activity,
                    request,
                    null,
                    ContextCompat.getMainExecutor(activity),
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override
                        public void onResult(GetCredentialResponse response) {
                            handleCredentialResponse(response, listener);
                        }

                        @Override
                        public void onError(@NonNull GetCredentialException exception) {
                            if (isUserCancellation(exception)) {
                                listener.onCancelled();
                                return;
                            }
                            if (shouldFallbackToWebOAuth(exception)) {
                                launchWebOAuthFallback(activity, listener);
                                return;
                            }
                            listener.onError(extractErrorMessage(exception, "Đăng nhập Google thất bại"));
                        }
                    }
            );
        } catch (Exception syncException) {
            if (isUserCancellation(syncException)) {
                listener.onCancelled();
            } else {
                launchWebOAuthFallback(activity, listener);
            }
        }
    }

    public static void clearCredentialState(@Nullable Context context) {
        if (context == null) {
            return;
        }
        try {
            Context appContext = context.getApplicationContext() != null
                    ? context.getApplicationContext()
                    : context;
            CredentialManager credentialManager = CredentialManager.create(appContext);
            credentialManager.clearCredentialStateAsync(
                    new ClearCredentialStateRequest(),
                    null,
                    ContextCompat.getMainExecutor(appContext),
                    new CredentialManagerCallback<Void, ClearCredentialException>() {
                        @Override
                        public void onResult(Void result) {
                            // Trạng thái phiên CredentialManager đã được xóa
                        }

                        @Override
                        public void onError(@NonNull ClearCredentialException exception) {
                            // Bỏ qua lỗi dọn dẹp phiên phụ trên thiết bị không hỗ trợ Play Services
                        }
                    }
            );
        } catch (Throwable ignored) {
            // Đảm bảo đăng xuất không bao giờ văng lỗi trên máy ảo hoặc môi trường test
        }
    }

    @NonNull
    static String resolveWebClientId(@NonNull Context context) {
        try {
            int resId = context.getResources().getIdentifier(
                    "default_web_client_id",
                    "string",
                    context.getPackageName()
            );
            if (resId != 0) {
                String fromRes = context.getString(resId).trim();
                if (!fromRes.isEmpty() && !fromRes.startsWith("YOUR_")) {
                    return fromRes;
                }
            }
        } catch (Exception ignored) {
        }

        return BuildConfig.GOOGLE_WEB_CLIENT_ID != null
                ? BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
                : "";
    }

    private static void handleCredentialResponse(@Nullable GetCredentialResponse response,
                                                 @NonNull Listener listener) {
        if (response == null) {
            listener.onError("Không nhận được phản hồi xác thực từ Google");
            return;
        }
        try {
            Credential credential = response.getCredential();
            GoogleIdTokenCredential googleCredential = GoogleIdTokenCredential.createFrom(credential.getData());
            String idToken = googleCredential.getIdToken();
            if (idToken == null || idToken.trim().isEmpty()) {
                listener.onError("Không nhận được mã xác thực Google hợp lệ");
                return;
            }
            listener.onIdTokenReceived(idToken.trim());
        } catch (Exception unexpected) {
            if (unexpected instanceof GoogleIdTokenParsingException) {
                listener.onError("Dữ liệu xác thực Google không hợp lệ");
            } else {
                listener.onError(extractErrorMessage(unexpected, "Không thể xử lý thông tin đăng nhập Google"));
            }
        }
    }

    private static void launchWebOAuthFallback(@NonNull Activity activity, @NonNull Listener listener) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            listener.onCancelled();
            return;
        }
        try {
            FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
            Task<AuthResult> authTask = firebaseAuth.getPendingAuthResult();
            if (authTask == null) {
                OAuthProvider.Builder providerBuilder = OAuthProvider.newBuilder("google.com");
                providerBuilder.addCustomParameter("prompt", "select_account");
                authTask = firebaseAuth.startActivityForSignInWithProvider(activity, providerBuilder.build());
            }
            authTask.addOnSuccessListener(authResult -> listener.onProviderAuthenticated())
                    .addOnFailureListener(exception -> {
                        if (isUserCancellation(exception)) {
                            listener.onCancelled();
                        } else {
                            listener.onError(extractErrorMessage(exception, "Đăng nhập Google thất bại"));
                        }
                    });
        } catch (Exception exception) {
            if (isUserCancellation(exception)) {
                listener.onCancelled();
            } else {
                listener.onError(extractErrorMessage(exception, "Không thể mở trình duyệt đăng nhập Google"));
            }
        }
    }

    static boolean shouldFallbackToWebOAuth(@Nullable GetCredentialException exception) {
        if (exception == null) {
            return false;
        }
        if (exception instanceof GetCredentialCancellationException) {
            return false;
        }
        if (exception instanceof NoCredentialException
                || exception instanceof GetCredentialProviderConfigurationException
                || exception instanceof GetCredentialUnsupportedException) {
            return true;
        }
        String type = exception.getType();
        if (type != null) {
            String normalizedType = type.toLowerCase(Locale.ROOT);
            if (normalizedType.contains("no_credential")
                    || normalizedType.contains("provider_configuration")
                    || normalizedType.contains("unsupported")
                    || normalizedType.contains("interrupted")
                    || normalizedType.contains("unknown")) {
                return true;
            }
        }
        return false;
    }

    static boolean isUserCancellation(@Nullable Throwable throwable) {
        if (throwable == null) {
            return false;
        }
        if (throwable instanceof GetCredentialCancellationException) {
            return true;
        }
        if (throwable instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) throwable).getErrorCode();
            if ("ERROR_WEB_CONTEXT_CANCELED".equalsIgnoreCase(code)) {
                return true;
            }
        }
        String className = throwable.getClass().getSimpleName();
        String message = throwable.getMessage();
        String lowerMsg = message != null ? message.toLowerCase(Locale.ROOT) : "";
        if ("FirebaseAuthWebException".equals(className) && lowerMsg.contains("cancel")) {
            return true;
        }
        return lowerMsg.contains("web operation was canceled")
                || lowerMsg.contains("canceled by the user")
                || lowerMsg.contains("cancelled by the user")
                || lowerMsg.contains("user canceled")
                || lowerMsg.contains("user cancelled");
    }

    @NonNull
    private static String extractErrorMessage(@Nullable Throwable throwable, @NonNull String fallback) {
        if (throwable != null && throwable.getMessage() != null && !throwable.getMessage().trim().isEmpty()) {
            return throwable.getMessage().trim();
        }
        return fallback;
    }
}
