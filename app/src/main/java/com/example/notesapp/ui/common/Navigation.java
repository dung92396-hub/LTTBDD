package com.example.notesapp.ui.common;

import android.app.Activity;
import android.content.Intent;

import com.example.notesapp.ui.MainActivity;

/**
 * Điều hướng giữa các màn hình chính, luôn xóa hết activity cũ trong stack.
 */
public final class Navigation {

    private Navigation() {
    }

    /**
     * Mở màn hình chính (chứa các fragment ghi chú / cài đặt).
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
