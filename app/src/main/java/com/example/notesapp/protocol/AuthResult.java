package com.example.notesapp.protocol;

import androidx.annotation.StringRes;

public final class AuthResult {

    public final boolean success;
    @StringRes
    public final int messageRes;
    public final String errorMessage;

    private AuthResult(boolean success, @StringRes int messageRes, String errorMessage) {
        this.success = success;
        this.messageRes = messageRes;
        this.errorMessage = errorMessage;
    }

    public static AuthResult ok() {
        return new AuthResult(true, 0, null);
    }

    public static AuthResult fail(@StringRes int messageRes) {
        return new AuthResult(false, messageRes, null);
    }

    public static AuthResult fail(String errorMessage) {
        return new AuthResult(false, 0, errorMessage);
    }
}