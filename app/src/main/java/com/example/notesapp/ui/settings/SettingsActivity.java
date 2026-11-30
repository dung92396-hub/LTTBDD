package com.example.notesapp.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.ui.auth.LoginActivity;
import com.example.notesapp.util.ThemeManager;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;

import java.util.Locale;

public class SettingsActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 6;

    private AuthProtocol auth;
    private SessionProtocol session;
    private User user;
    private MaterialToolbar toolbar;

    private TextView tvAvatarInitials;
    private TextView tvDisplayName;
    private TextView tvEmail;
    private MaterialButton btnEditName;
    private MaterialButton btnChangePassword;
    private TextView tvGooglePasswordNote;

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

        setupPersonalInfo();
        setupTheme();
        setupAccent();
        setupAccount();
    }

    private void setupPersonalInfo() {
        tvAvatarInitials = findViewById(R.id.tv_avatar_initials);
        tvDisplayName = findViewById(R.id.tv_display_name);
        tvEmail = findViewById(R.id.tv_email);
        btnEditName = findViewById(R.id.btn_edit_name);
        btnChangePassword = findViewById(R.id.btn_change_password);
        tvGooglePasswordNote = findViewById(R.id.tv_google_password_note);

        refreshProfileUI();

        btnEditName.setOnClickListener(v -> showEditDisplayNameDialog());

        boolean supportsPasswordChange = canChangePassword();
        btnChangePassword.setEnabled(supportsPasswordChange);
        btnChangePassword.setAlpha(supportsPasswordChange ? 1.0f : 0.55f);
        tvGooglePasswordNote.setVisibility(supportsPasswordChange ? View.GONE : View.VISIBLE);

        btnChangePassword.setOnClickListener(v -> showChangePasswordDialog());
    }

    private void refreshProfileUI() {
        String email = session.getEmail() != null ? session.getEmail() : "";
        if (!email.isEmpty()) {
            user = auth.users().findByEmail(email);
        }

        String displayName = "";
        if (user != null && !TextUtils.isEmpty(user.getDisplayName())) {
            displayName = user.getDisplayName().trim();
        } else if (!TextUtils.isEmpty(session.getDisplayName())) {
            displayName = session.getDisplayName().trim();
        } else {
            FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
            if (fbUser != null && !TextUtils.isEmpty(fbUser.getDisplayName())) {
                displayName = fbUser.getDisplayName().trim();
            } else {
                displayName = email;
            }
        }

        tvDisplayName.setText(displayName);
        tvEmail.setText(email);
        tvAvatarInitials.setText(extractInitials(displayName, email));
    }

    private String extractInitials(String name, String email) {
        String source = !TextUtils.isEmpty(name) ? name.trim() : email.trim();
        if (source.isEmpty()) {
            return "?";
        }
        String[] parts = source.split("\\s+");
        if (parts.length >= 2) {
            return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1))
                    .toUpperCase(Locale.ROOT);
        }
        return source.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    private boolean canChangePassword() {
        FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fbUser == null) {
            return false;
        }
        for (UserInfo info : fbUser.getProviderData()) {
            if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) {
                return true;
            }
        }
        return false;
    }

    private void showEditDisplayNameDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_display_name, null);
        TextInputLayout inputLayout = view.findViewById(R.id.input_display_name);
        TextInputEditText etDisplayName = view.findViewById(R.id.et_display_name);

        CharSequence currentName = tvDisplayName.getText();
        if (currentName != null) {
            etDisplayName.setText(currentName);
            etDisplayName.setSelection(currentName.length());
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_display_name_title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveButton.setOnClickListener(v -> {
                inputLayout.setError(null);
                String newName = etDisplayName.getText() != null
                        ? etDisplayName.getText().toString().trim()
                        : "";

                if (newName.isEmpty()) {
                    inputLayout.setError(getString(R.string.error_empty_display_name));
                    return;
                }

                positiveButton.setEnabled(false);
                auth.updateDisplayName(newName, result -> {
                    positiveButton.setEnabled(true);
                    if (result.success) {
                        refreshProfileUI();
                        Toast.makeText(this, R.string.toast_name_updated, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    } else {
                        showAuthError(result);
                    }
                });
            });
        });

        dialog.show();
    }

    private void showChangePasswordDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null);
        TextInputLayout inputCurrent = view.findViewById(R.id.input_current_password);
        TextInputLayout inputNew = view.findViewById(R.id.input_new_password);
        TextInputLayout inputConfirm = view.findViewById(R.id.input_confirm_new_password);

        TextInputEditText etCurrent = view.findViewById(R.id.et_current_password);
        TextInputEditText etNew = view.findViewById(R.id.et_new_password);
        TextInputEditText etConfirm = view.findViewById(R.id.et_confirm_new_password);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.change_password_title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveButton.setOnClickListener(v -> {
                inputCurrent.setError(null);
                inputNew.setError(null);
                inputConfirm.setError(null);

                String currentPass = etCurrent.getText() != null ? etCurrent.getText().toString() : "";
                String newPass = etNew.getText() != null ? etNew.getText().toString() : "";
                String confirmPass = etConfirm.getText() != null ? etConfirm.getText().toString() : "";

                boolean valid = true;
                if (currentPass.isEmpty()) {
                    inputCurrent.setError(getString(R.string.toast_fill_all));
                    valid = false;
                }
                if (newPass.length() < MIN_PASSWORD_LENGTH) {
                    inputNew.setError(getString(R.string.auth_error_short_password));
                    valid = false;
                } else if (newPass.equals(currentPass)) {
                    inputNew.setError(getString(R.string.error_same_password));
                    valid = false;
                }
                if (!newPass.equals(confirmPass)) {
                    inputConfirm.setError(getString(R.string.toast_password_mismatch));
                    valid = false;
                }
                if (!valid) {
                    return;
                }

                positiveButton.setEnabled(false);
                auth.changePassword(currentPass, newPass, result -> {
                    positiveButton.setEnabled(true);
                    if (result.success) {
                        syncAutofillPasswordIfSaved(newPass);
                        Toast.makeText(this, R.string.toast_password_changed, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    } else if (result.messageRes == R.string.error_wrong_current_password) {
                        inputCurrent.setError(getString(R.string.error_wrong_current_password));
                    } else {
                        showAuthError(result);
                    }
                });
            });
        });

        dialog.show();
    }

    private void syncAutofillPasswordIfSaved(String newPassword) {
        android.content.SharedPreferences prefs = getSharedPreferences("login_autofill_prefs", MODE_PRIVATE);
        if (prefs.getBoolean("is_saved", false)) {
            String savedEmail = prefs.getString("saved_email", "");
            String currentEmail = session.getEmail() != null ? session.getEmail() : "";
            if (savedEmail.equalsIgnoreCase(currentEmail)) {
                prefs.edit().putString("saved_pass", newPassword).apply();
            }
        }
    }

    private void showAuthError(AuthResult result) {
        if (result.errorMessage != null) {
            Toast.makeText(this, result.errorMessage, Toast.LENGTH_LONG).show();
        } else if (result.messageRes != 0) {
            Toast.makeText(this, result.messageRes, Toast.LENGTH_SHORT).show();
        }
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

    private void setupAccount() {
        MaterialButton btnLogout = findViewById(R.id.btn_logout);
        btnLogout.setOnClickListener(v -> {
            session.logout();
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build();
            GoogleSignIn.getClient(this, gso).signOut();

            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}