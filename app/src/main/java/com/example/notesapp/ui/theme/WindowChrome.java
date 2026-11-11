package com.example.notesapp.ui.theme;

import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.notesapp.R;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Phần "khung cửa sổ" của giao diện: edge-to-edge, thanh trạng thái,
 * và tự padding theo system bar cho toolbar / nội dung gốc.
 */
public final class WindowChrome {

    private static final int TOOLBAR_INSETS_KEY = R.id.insets_base_toolbar;
    private static final int ROOT_INSETS_KEY = R.id.insets_base_root;

    private WindowChrome() {
    }

    /**
     * Màn hình không có toolbar (đăng nhập): thanh trạng thái trong suốt,
     * biểu tượng sáng/tối theo chế độ giao diện, nội dung tự padding trên.
     */
    public static void applyStatusBar(Activity activity) {
        edgeToEdge(activity);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(
                activity.getWindow(), activity.getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(!ThemeManager.isDarkMode(activity));
        applyRootInsets(activity, true);
    }

    /**
     * Màn hình có toolbar: thanh trạng thái trong suốt, biểu tượng tương phản
     * với màu nhấn, toolbar tô màu nhấn và tự padding theo system bar.
     */
    public static void applyAccent(Activity activity, MaterialToolbar toolbar) {
        edgeToEdge(activity);
        int accent = ThemeManager.getAccent(activity);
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
                ThemeManager.contrastingTextColor(background) == ThemeManager.DARK_TEXT);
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
}
