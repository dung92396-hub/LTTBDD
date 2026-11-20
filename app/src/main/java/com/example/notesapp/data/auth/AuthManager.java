package com.example.notesapp.data.auth;

import android.content.Context;
import android.text.TextUtils;
import android.util.Patterns;

import com.example.notesapp.R;
import com.example.notesapp.data.local.SessionManager;
import com.example.notesapp.data.local.UserStore;
import com.example.notesapp.data.model.User;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.domain.auth.AuthResult;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.domain.auth.UserDirectory;

/**
 * Xác thực giả lập: tài khoản lưu cục bộ, mật khẩu dạng plain text và mã 2FA cố định.
 * Thay bằng API/backend thật (JWT, OAuth2, Firebase Auth…) khi triển khai.
 *
 * <p>Đây là điểm nối của giao thức: Đăng ký → Đăng nhập → (2FA) → Phiên → Ghi chú.</p>
 */
public class AuthManager implements AuthProtocol {

    public static final String TWO_FACTOR_CODE = "123456";
    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final String SOCIAL_ACCOUNT_PASSWORD = "social-login";

    private static AuthManager instance;

    private final UserStore store;
    private final SessionManager session;
    private User pendingUser;
    private boolean pendingRememberMe;

    private AuthManager(Context context) {
        store = new UserStore(context);
        session = new SessionManager(context);
    }

    public static synchronized AuthManager get(Context context) {
        if (instance == null) {
            instance = new AuthManager(context.getApplicationContext());
        }
        return instance;
    }

    @Override
    public SessionProtocol session() {
        return session;
    }

    @Override
    public UserDirectory users() {
        return store;
    }

    @Override
    public AuthResult login(String email, String password, boolean rememberMe) {
        User user = store.findByEmail(email);
        if (user == null) {
            return AuthResult.fail(R.string.auth_error_account_not_found);
        }
        if (!TextUtils.equals(user.getPassword(), password)) {
            return AuthResult.fail(R.string.auth_error_wrong_password);
        }
        if (user.isTwoFactorEnabled()) {
            pendingUser = user;
            pendingRememberMe = rememberMe;
            return AuthResult.twoFactorRequired();
        }
        session.saveSession(user, rememberMe);
        return AuthResult.ok();
    }

    @Override
    public AuthResult loginWithProvider(String provider, String email, String displayName,
                                        boolean rememberMe) {
        if (!PROVIDER_GOOGLE.equals(provider) && !PROVIDER_FACEBOOK.equals(provider)) {
            return AuthResult.fail(R.string.auth_error_provider_unsupported);
        }
        String normalizedEmail = email == null ? "" : email.trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            return AuthResult.fail(R.string.auth_error_invalid_email);
        }
        User user = store.findByEmail(normalizedEmail);
        if (user == null) {
            String normalizedName = displayName == null ? "" : displayName.trim();
            if (normalizedName.isEmpty()) {
                normalizedName = normalizedEmail;
            }
            user = new User(normalizedEmail, normalizedName, SOCIAL_ACCOUNT_PASSWORD);
            store.save(user);
        }
        if (user.isTwoFactorEnabled()) {
            pendingUser = user;
            pendingRememberMe = rememberMe;
            return AuthResult.twoFactorRequired();
        }
        session.saveSession(user, rememberMe);
        return AuthResult.ok();
    }

    @Override
    public AuthResult verifyTwoFactor(String code) {
        if (pendingUser == null) {
            return AuthResult.fail(R.string.auth_error_session_expired);
        }
        if (!TWO_FACTOR_CODE.equals(code)) {
            return AuthResult.fail(R.string.auth_error_invalid_code);
        }
        session.saveSession(pendingUser, pendingRememberMe);
        clearPending();
        return AuthResult.ok();
    }

    @Override
    public AuthResult register(String displayName, String email, String password) {
        String normalizedEmail = email == null ? "" : email.trim();
        String normalizedName = displayName == null ? "" : displayName.trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            return AuthResult.fail(R.string.auth_error_invalid_email);
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            return AuthResult.fail(R.string.auth_error_short_password);
        }
        if (store.exists(normalizedEmail)) {
            return AuthResult.fail(R.string.auth_error_email_used);
        }
        User user = new User(normalizedEmail, normalizedName, password);
        store.save(user);
        return AuthResult.ok();
    }

    @Override
    public void requestPasswordReset(String email) {
        // Luôn trả về thành công để tránh dò email tồn tại.
    }

    @Override
    public void setTwoFactorEnabled(String email, boolean enabled) {
        User user = store.findByEmail(email);
        if (user == null) {
            return;
        }
        user.setTwoFactorEnabled(enabled);
        store.save(user);
    }

    @Override
    public void clearPending() {
        pendingUser = null;
        pendingRememberMe = false;
    }
}
