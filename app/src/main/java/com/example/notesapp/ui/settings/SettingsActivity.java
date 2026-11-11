package com.example.notesapp.ui.settings;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.data.model.User;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

public class SettingsActivity extends AppCompatActivity {

    private AuthProtocol auth;
    private SessionProtocol session;
    private User user;
    private MaterialToolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = AuthManager.get(this);
        session = auth.session();
        String email = session.getEmail();
        user = email == null ? null : auth.users().findByEmail(email);

        setContentView(R.layout.activity_settings);

        toolbar = findViewById(R.id.toolbar);
        WindowChrome.applyAccent(this, toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        setupTheme();
        setupAccent();
        setupSecurity();
        setupAccount();
    }

    private void setupTheme() {
        RadioGroup group = findViewById(R.id.rg_theme);
        String mode = ThemeManager.getMode(this);

        group.check(ThemeManager.MODE_DARK.equals(mode) ? R.id.rb_dark : R.id.rb_light);

        group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
            ThemeManager.setMode(this,
                    checkedId == R.id.rb_dark ? ThemeManager.MODE_DARK : ThemeManager.MODE_LIGHT);
            recreate();
        });
    }

    private void setupAccent() {
        bindSwatch(R.id.swatch_brown, R.color.accent_brown, R.string.accent_brown_label);
        bindSwatch(R.id.swatch_caramel, R.color.accent_caramel, R.string.accent_caramel_label);
        bindSwatch(R.id.swatch_olive, R.color.accent_olive, R.string.accent_olive_label);
        bindSwatch(R.id.swatch_terracotta, R.color.accent_terracotta, R.string.accent_terracotta_label);

        WindowChrome.applyAccent(this, toolbar);
    }

    private void bindSwatch(int viewId, int colorRes, int labelRes) {
        View swatch = findViewById(viewId);
        final int color = ContextCompat.getColor(this, colorRes);
        swatch.setOnClickListener(v -> {
            ThemeManager.setAccent(this, color);
            WindowChrome.applyAccent(this, toolbar);
            Toast.makeText(this, labelRes, Toast.LENGTH_SHORT).show();
        });
    }

    private void setupSecurity() {
        MaterialSwitch swTwoFactor = findViewById(R.id.sw_two_factor);

        if (user == null) {
            swTwoFactor.setEnabled(false);
            return;
        }

        swTwoFactor.setChecked(user.isTwoFactorEnabled());
        swTwoFactor.setOnCheckedChangeListener((buttonView, isChecked) -> {
            user.setTwoFactorEnabled(isChecked);
            auth.setTwoFactorEnabled(user.getEmail(), isChecked);
        });
    }

    private void setupAccount() {
        TextView tvAccount = findViewById(R.id.tv_account);
        if (user != null) {
            tvAccount.setText(getString(
                    R.string.account_summary, user.getDisplayName(), user.getEmail()));
        } else {
            tvAccount.setText(session.getEmail());
        }

        MaterialButton btnLogout = findViewById(R.id.btn_logout);
        btnLogout.setOnClickListener(v -> {
            session.logout();
            Navigation.goToLogin(this);
        });
    }
}
