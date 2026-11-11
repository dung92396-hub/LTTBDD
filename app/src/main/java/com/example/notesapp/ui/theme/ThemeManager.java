package com.example.notesapp.ui.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.widget.Button;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

/**
 * Quyết định giao diện: chế độ sáng/tối, màu nhấn và màu chữ tương phản.
 * Việc áp lên cửa sổ/thanh trạng thái nằm ở {@link WindowChrome}.
 */
public final class ThemeManager {

    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    static final int DARK_TEXT = Color.parseColor("#3A2E25");
    private static final int LIGHT_TEXT = Color.parseColor("#FFFFFF");

    private static final String PREFS = "theme_prefs";
    private static final String KEY_MODE = "theme_mode";
    private static final String KEY_ACCENT = "accent_color";

    public static final int DEFAULT_ACCENT = Color.parseColor("#6F4E37");

    private ThemeManager() {
    }

    /**
     * Áp chế độ sáng/tối đã lưu ngay khi ứng dụng khởi động.
     */
    public static void applySavedTheme(Context context) {
        AppCompatDelegate.setDefaultNightMode(toNightMode(getMode(context)));
    }

    public static String getMode(Context context) {
        String mode = prefs(context).getString(KEY_MODE, MODE_LIGHT);
        return MODE_DARK.equals(mode) ? MODE_DARK : MODE_LIGHT;
    }

    public static void setMode(Context context, String mode) {
        prefs(context).edit().putString(KEY_MODE, mode).apply();
        AppCompatDelegate.setDefaultNightMode(toNightMode(mode));
    }

    private static int toNightMode(String mode) {
        return MODE_DARK.equals(mode)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO;
    }

    /**
     * Màu nhấn hiện tại (bản tối nếu đang ở chế độ tối).
     */
    public static int getAccent(Context context) {
        int stored = normalizeStoredAccent(prefs(context).getInt(KEY_ACCENT, DEFAULT_ACCENT));
        return isDarkMode(context) ? toNightAccent(stored) : stored;
    }

    public static void setAccent(Context context, int color) {
        prefs(context).edit().putInt(KEY_ACCENT, normalizeStoredAccent(color)).apply();
    }

    /**
     * Chuẩn hóa về bảng nhấn hiện hành, tránh các giá trị của bảng màu cũ.
     */
    private static int normalizeStoredAccent(int color) {
        if (color == 0xFFC9A987 || color == 0xFF4F46E5) {
            return 0xFF6F4E37;
        }
        if (color == 0xFFD9A273) {
            return 0xFFB8825A;
        }
        if (color == 0xFFA8A46A || color == 0xFF0D9488) {
            return 0xFF7C7A4E;
        }
        if (color == 0xFFC97862 || color == 0xFFE11D48) {
            return 0xFFA85B44;
        }
        return color;
    }

    /**
     * Màu nhấn tương ứng ở chế độ tối.
     */
    private static int toNightAccent(int color) {
        if (color == 0xFF6F4E37) {
            return 0xFFC9A987;
        }
        if (color == 0xFFB8825A) {
            return 0xFFD9A273;
        }
        if (color == 0xFF7C7A4E) {
            return 0xFFA8A46A;
        }
        if (color == 0xFFA85B44) {
            return 0xFFC97862;
        }
        return color;
    }

    public static boolean isDarkMode(Context context) {
        int nightMode = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return nightMode == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Trả về màu chữ có độ tương phản tốt trên nền {@code background}.
     */
    public static int contrastingTextColor(int background) {
        double luminance = (0.299 * Color.red(background)
                + 0.587 * Color.green(background)
                + 0.114 * Color.blue(background)) / 255.0;
        return luminance > 0.6 ? DARK_TEXT : LIGHT_TEXT;
    }

    public static void tintPrimaryButton(Button button) {
        if (button == null) {
            return;
        }
        button.setBackgroundTintList(ColorStateList.valueOf(getAccent(button.getContext())));
    }

    public static void tintFab(FloatingActionButton fab) {
        if (fab == null) {
            return;
        }
        fab.setBackgroundTintList(ColorStateList.valueOf(getAccent(fab.getContext())));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
