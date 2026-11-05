package com.example.notesapp.util;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.notesapp.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

public final class ThemeManager {

    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    private static final String PREFS = "theme_prefs";
    private static final String KEY_MODE = "theme_mode";
    private static final String KEY_ACCENT = "accent_color";

    public static final int DEFAULT_ACCENT = Color.parseColor("#6F4E37");

    private static final int DARK_TEXT = Color.parseColor("#3A2E25");
    private static final int LIGHT_TEXT = Color.parseColor("#FFFFFF");

    private static final int TOOLBAR_INSETS_KEY = R.id.insets_base_toolbar;
    private static final int ROOT_INSETS_KEY = R.id.insets_base_root;

    private ThemeManager() {
    }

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

    public static int toNightMode(String mode) {
        return MODE_DARK.equals(mode)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO;
    }

    public static int getAccent(Context context) {
        int stored = normalizeStoredAccent(prefs(context).getInt(KEY_ACCENT, DEFAULT_ACCENT));
        return isDarkMode(context) ? toNightAccent(stored) : stored;
    }

    public static void setAccent(Context context, int color) {
        prefs(context).edit().putInt(KEY_ACCENT, normalizeStoredAccent(color)).apply();
    }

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

    public static void applyStatusBar(Activity activity) {
        edgeToEdge(activity);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(
                activity.getWindow(), activity.getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(!isDarkMode(activity));
        applyRootInsets(activity, true);
    }

    public static void applyAccent(Activity activity, MaterialToolbar toolbar) {
        edgeToEdge(activity);
        int accent = getAccent(activity);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
        applyStatusBarIcons(activity, accent);
        if (toolbar != null) {
            toolbar.setBackgroundColor(accent);
            applyToolbarInsets(toolbar);
        }
        applyRootInsets(activity, false);
    }

    private static void edgeToEdge(Activity activity) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
    }

    private static void applyStatusBarIcons(Activity activity, int background) {
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(
                activity.getWindow(), activity.getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(
                contrastingTextColor(background) == DARK_TEXT);
    }

    private static void applyToolbarInsets(MaterialToolbar toolbar) {
        if (toolbar.getTag(TOOLBAR_INSETS_KEY) != null) {
            ViewCompat.requestApplyInsets(toolbar);
            return;
        }
        final int baseHeight = toolbar.getLayoutParams().height;
        final int basePaddingTop = toolbar.getPaddingTop();
        toolbar.setTag(TOOLBAR_INSETS_KEY, Boolean.TRUE);

        ViewCompat.setOnApplyWindowInsetsListener(toolbar, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (baseHeight > 0 && params.height != baseHeight + bars.top) {
                params.height = baseHeight + bars.top;
                view.setLayoutParams(params);
            }
            int paddingTop = basePaddingTop + bars.top;
            if (view.getPaddingTop() != paddingTop) {
                view.setPadding(view.getPaddingLeft(), paddingTop,
                        view.getPaddingRight(), view.getPaddingBottom());
            }
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(toolbar);
    }

    private static void applyRootInsets(Activity activity, boolean padTop) {
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup) || ((ViewGroup) content).getChildCount() == 0) {
            return;
        }
        View root = ((ViewGroup) content).getChildAt(0);
        if (root.getTag(ROOT_INSETS_KEY) != null) {
            ViewCompat.requestApplyInsets(root);
            return;
        }
        final int baseLeft = root.getPaddingLeft();
        final int baseTop = root.getPaddingTop();
        final int baseRight = root.getPaddingRight();
        final int baseBottom = root.getPaddingBottom();
        root.setTag(ROOT_INSETS_KEY, Boolean.TRUE);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int top = baseTop + (padTop ? bars.top : 0);
            int bottom = baseBottom + Math.max(bars.bottom, ime.bottom);
            view.setPadding(baseLeft + bars.left, top, baseRight + bars.right, bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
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

    public static void tintIcon(View view) {
        if (view == null) {
            return;
        }
        view.setBackgroundTintList(ColorStateList.valueOf(getAccent(view.getContext())));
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

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
