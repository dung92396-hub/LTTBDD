package com.example.notesapp.protocol;

/**
 * Giao thức xác thực liên kết các màn hình:
 * Đăng ký → Đăng nhập → (2FA) → Phiên → Danh sách ghi chú.
 */
public interface AuthProtocol {

    AuthResult login(String email, String password);

    AuthResult verifyTwoFactor(String code);

    AuthResult register(String displayName, String email, String password);

    void requestPasswordReset(String email);

    void clearPending();

    SessionProtocol session();

    UserDirectory users();
}
