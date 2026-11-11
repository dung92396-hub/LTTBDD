package com.example.notesapp.domain.auth;

import androidx.annotation.StringRes;

/**
 * Kết quả của một bước trong giao thức xác thực.
 */
public final class AuthResult {

    public final boolean success;
    public final boolean requiresTwoFactor;
    @StringRes
    public final int messageRes;

    private AuthResult(boolean success, boolean requiresTwoFactor, @StringRes int messageRes) {
        this.success = success;
        this.requiresTwoFactor = requiresTwoFactor;
        this.messageRes = messageRes;
    }

    public static AuthResult ok() {
        return new AuthResult(true, false, 0);
    }

    public static AuthResult fail(@StringRes int messageRes) {
        return new AuthResult(false, false, messageRes);
    }

    public static AuthResult twoFactorRequired() {
        return new AuthResult(true, true, 0);
    }
}
