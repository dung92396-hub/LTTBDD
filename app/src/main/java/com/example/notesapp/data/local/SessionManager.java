package com.example.notesapp.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.notesapp.data.model.User;
import com.example.notesapp.domain.auth.SessionProtocol;

/**
 * Lưu phiên đăng nhập hiện tại (email + tên hiển thị + cờ ghi nhớ).
 * Đây là mắt xích nối tài khoản với dữ liệu ghi chú của từng người dùng.
 */
public class SessionManager implements SessionProtocol {

    private static final String PREFS = "session_prefs";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_NAME = "display_name";
    private static final String KEY_REMEMBER = "remember_me";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public void saveSession(User user) {
        saveSession(user, false);
    }

    @Override
    public void saveSession(User user, boolean rememberMe) {
        prefs.edit()
                .putString(KEY_EMAIL, user.getEmail())
                .putString(KEY_NAME, user.getDisplayName())
                .putBoolean(KEY_REMEMBER, rememberMe)
                .apply();
    }

    @Override
    public boolean isLoggedIn() {
        return prefs.contains(KEY_EMAIL);
    }

    @Override
    public boolean isRemembered() {
        return prefs.getBoolean(KEY_REMEMBER, false);
    }

    @Override
    public String getEmail() {
        return prefs.getString(KEY_EMAIL, null);
    }

    @Override
    public String getDisplayName() {
        return prefs.getString(KEY_NAME, null);
    }

    @Override
    public void logout() {
        prefs.edit().clear().apply();
    }
}
