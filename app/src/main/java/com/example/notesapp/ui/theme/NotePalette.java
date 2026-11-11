package com.example.notesapp.ui.theme;

import android.content.Context;
import android.graphics.Color;

import com.example.notesapp.R;

/**
 * Bảng màu ghi chú dùng chung cho danh sách và trình soạn thảo.
 * Màu lưu trữ luôn ở bảng sáng; khi ở chế độ tối sẽ ánh xạ sang bảng tối.
 */
public final class NotePalette {

    public static final String[] COLORS = {
            "#FFFBF5", "#F7E9C9", "#E4E8D0", "#DDE4E6", "#F3DDD6", "#E7DDD0"
    };

    private static final int[] DARK_RES = {
            R.color.note_default, R.color.note_yellow, R.color.note_green,
            R.color.note_blue, R.color.note_pink, R.color.note_purple
    };

    private NotePalette() {
    }

    public static int indexOf(String color) {
        if (color == null) {
            return -1;
        }
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i].equalsIgnoreCase(color)) {
                return i;
            }
        }
        return -1;
    }

    public static String next(String current) {
        int index = indexOf(current);
        return COLORS[(index + 1) % COLORS.length];
    }

    public static int resolve(Context context, String color) {
        int index = indexOf(color);
        if (ThemeManager.isDarkMode(context) && index >= 0) {
            return context.getColor(DARK_RES[index]);
        }
        try {
            return Color.parseColor(color);
        } catch (IllegalArgumentException | NullPointerException ignored) {
            return context.getColor(R.color.note_default);
        }
    }
}
