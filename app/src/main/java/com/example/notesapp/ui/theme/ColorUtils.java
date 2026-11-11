package com.example.notesapp.ui.theme;

import android.graphics.Color;

/**
 * Tiện ích pha trộn màu chữ trên nền màu ghi chú.
 */
public final class ColorUtils {

    private ColorUtils() {
    }

    /**
     * Giữ nguyên RGB của {@code color} nhưng nhân độ trong suốt với {@code alpha}.
     */
    public static int withAlpha(int color, float alpha) {
        int a = Math.round(Color.alpha(color) * alpha);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }
}
