package com.example.notesapp.ui.common;

import android.app.Activity;
import android.content.Intent;

import com.example.notesapp.ui.MainActivity;
import com.example.notesapp.ui.auth.AuthActivity;

/**
 * Điều hướng giữa các màn hình chính, luôn xóa hết activity cũ trong stack.
 */
public final class Navigation {

    private Navigation() {
    }

    /**
     * Đăng xuất / hết phiên: quay về màn hình đăng nhập.
     */
    public static void goToLogin(Activity from) {
        startActivity(from, AuthActivity.class);
    }

    /**
     * Đăng nhập thành công: mở màn hình chính (chứa các fragment ghi chú / cài đặt).
     */
    public static void openNotes(Activity from) {
        startActivity(from, MainActivity.class);
    }

    private static void startActivity(Activity from, Class<?> target) {
        Intent intent = new Intent(from, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(intent);
        from.finish();
    }
}
