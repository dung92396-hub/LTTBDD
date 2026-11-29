package com.example.notesapp.protocol;

import androidx.annotation.StringRes;

/**
 * Kết quả của một bước trong giao thức xác thực.
 */
public final class AuthResult {
    public final boolean success;
    public final boolean requiresTwoFactor;
    @StringRes
    public final int messageRes;
    public final String errorMessage; // Thêm để hiển thị lỗi chi tiết từ Firebase

    private AuthResult(boolean success, boolean requiresTwoFactor, @StringRes int messageRes, String errorMessage) {
        this.success = success;
        this.requiresTwoFactor = requiresTwoFactor;
        this.messageRes = messageRes;
        this.errorMessage = errorMessage;
    }

    public static AuthResult ok() {
        return new AuthResult(true, false, 0, null);
    }

    public static AuthResult fail(@StringRes int messageRes) {
        return new AuthResult(false, false, messageRes, null);
    }

    public static AuthResult fail(String errorMessage) {
        return new AuthResult(false, false, 0, errorMessage);
    }

    public static AuthResult twoFactorRequired() {
        return new AuthResult(true, true, 0, null);
    }
}
