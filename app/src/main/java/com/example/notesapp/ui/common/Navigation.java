package com.example.notesapp.ui.common;

import android.app.Activity;
import android.content.Intent;

import com.example.notesapp.ui.auth.LoginActivity;
import com.example.notesapp.ui.notes.NoteListActivity;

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
        startActivity(from, LoginActivity.class);
    }

    /**
     * Đăng nhập thành công: mở danh sách ghi chú.
     */
    public static void openNotes(Activity from) {
        startActivity(from, NoteListActivity.class);
    }

    private static void startActivity(Activity from, Class<?> target) {
        Intent intent = new Intent(from, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(intent);
        from.finish();
    }
}
