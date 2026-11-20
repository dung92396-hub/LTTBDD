package com.example.notesapp.domain.auth;

/**
 * Giao thức xác thực liên kết các màn hình:
 * Đăng ký → Đăng nhập → (2FA) → Phiên → Danh sách ghi chú.
 */
public interface AuthProtocol {

    String PROVIDER_GOOGLE = "google";
    String PROVIDER_FACEBOOK = "facebook";

    AuthResult login(String email, String password, boolean rememberMe);

    AuthResult loginWithProvider(String provider, String email, String displayName,
                                 boolean rememberMe);

    AuthResult verifyTwoFactor(String code);

    AuthResult register(String displayName, String email, String password);

    void requestPasswordReset(String email);

    void setTwoFactorEnabled(String email, boolean enabled);

    void clearPending();

    SessionProtocol session();

    UserDirectory users();
}
