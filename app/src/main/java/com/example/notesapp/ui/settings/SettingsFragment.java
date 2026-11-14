package com.example.notesapp.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.notesapp.R;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Fragment cài đặt (giao diện, màu nhấn, bảo mật, tài khoản). Được host trong
 * {@link com.example.notesapp.ui.MainActivity} như một tab riêng.
 */
public class SettingsFragment extends Fragment {

    private MaterialToolbar toolbar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        toolbar = view.findViewById(R.id.toolbar);
        WindowChrome.applyAccent(requireActivity(), toolbar);
        toolbar.setNavigationIcon(null);

        setupTheme(view);
        setupAccent(view);
    }

    private void setupTheme(View view) {
        RadioGroup group = view.findViewById(R.id.rg_theme);
        String mode = ThemeManager.getMode(requireContext());

        group.check(ThemeManager.MODE_DARK.equals(mode) ? R.id.rb_dark : R.id.rb_light);

        group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
            ThemeManager.setMode(requireContext(),
                    checkedId == R.id.rb_dark ? ThemeManager.MODE_DARK : ThemeManager.MODE_LIGHT);
            requireActivity().recreate();
        });
    }

    private void setupAccent(View view) {
        bindSwatch(view, R.id.swatch_brown, R.color.accent_brown, R.string.accent_brown_label);
        bindSwatch(view, R.id.swatch_caramel, R.color.accent_caramel,
                R.string.accent_caramel_label);
        bindSwatch(view, R.id.swatch_olive, R.color.accent_olive, R.string.accent_olive_label);
        bindSwatch(view, R.id.swatch_terracotta, R.color.accent_terracotta,
                R.string.accent_terracotta_label);

        WindowChrome.applyAccent(requireActivity(), toolbar);
    }

    private void bindSwatch(View root, int viewId, int colorRes, int labelRes) {
        View swatch = root.findViewById(viewId);
        final int color = ContextCompat.getColor(requireContext(), colorRes);
        swatch.setOnClickListener(v -> {
            ThemeManager.setAccent(requireContext(), color);
            WindowChrome.applyAccent(requireActivity(), toolbar);
            Toast.makeText(requireContext(), labelRes, Toast.LENGTH_SHORT).show();
        });
    }
}
