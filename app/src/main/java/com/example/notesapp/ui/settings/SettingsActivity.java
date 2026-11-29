package com.example.notesapp.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.ui.auth.LoginActivity;
import com.example.notesapp.util.ThemeManager;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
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
        ThemeManager.applyAccent(this, toolbar);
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
        bindSwatch(R.id.swatch_brown, R.color.accent_brown);
        bindSwatch(R.id.swatch_caramel, R.color.accent_caramel);
        bindSwatch(R.id.swatch_olive, R.color.accent_olive);
        bindSwatch(R.id.swatch_terracotta, R.color.accent_terracotta);

        ThemeManager.applyAccent(this, toolbar);
    }

    private void bindSwatch(int viewId, int colorRes) {
        View swatch = findViewById(viewId);
        final int color = ContextCompat.getColor(this, colorRes);
        swatch.setOnClickListener(v -> {
            ThemeManager.setAccent(this, color);
            ThemeManager.applyAccent(this, toolbar);
            Toast.makeText(this, R.string.accent_color, Toast.LENGTH_SHORT).show();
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
            auth.users().save(user);
        });
    }

    private void setupAccount() {
        TextView tvAccount = findViewById(R.id.tv_account);
        if (user != null) {
            tvAccount.setText(user.getDisplayName() + "\n" + user.getEmail());
        } else {
            tvAccount.setText(session.getEmail());
        }

        MaterialButton btnLogout = findViewById(R.id.btn_logout);
        btnLogout.setOnClickListener(v -> {
            // 1. Xóa phiên cục bộ và đăng xuất FirebaseAuth (đã tích hợp trong session.logout())
            session.logout();

            // 2. Đăng xuất Google Sign-In để lần sau hiện lại bảng chọn tài khoản Gmail
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build();
            GoogleSignIn.getClient(this, gso).signOut();

            // 3. Chuyển về LoginActivity và xóa sạch lịch sử các màn hình trước đó
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}
