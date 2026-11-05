package com.example.notesapp.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.UserStore;
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.ui.notes.NoteListActivity;
import com.example.notesapp.util.ThemeManager;

public class LoginActivity extends AppCompatActivity {

    private AuthProtocol auth;
    private SessionProtocol session;

    private EditText etEmail;
    private EditText etPassword;
    private CheckBox cbRemember;

    private final ActivityResultLauncher<Intent> registerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String email = result.getData().getStringExtra(RegisterActivity.EXTRA_EMAIL);
                    if (email != null) {
                        etEmail.setText(email);
                        etPassword.requestFocus();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = AuthManager.get(this);
        session = auth.session();

        if (session.isRemembered()) {
            openNotes();
            return;
        }

        setContentView(R.layout.activity_login);
        ThemeManager.applyStatusBar(this);
        bindViews();
        bindActions();
    }

    private void bindViews() {
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        cbRemember = findViewById(R.id.cb_remember);
    }

    private void bindActions() {
        Button btnLogin = findViewById(R.id.btn_login);
        Button btnDemo = findViewById(R.id.btn_demo_fill);
        Button btnGoogle = findViewById(R.id.btn_google);
        Button btnFacebook = findViewById(R.id.btn_facebook);
        TextView tvForgot = findViewById(R.id.tv_forgot);
        TextView tvRegister = findViewById(R.id.tv_register);

        ThemeManager.tintPrimaryButton(btnLogin);

        btnLogin.setOnClickListener(v -> attemptLogin());
        btnDemo.setOnClickListener(v -> fillDemoAccount());
        tvForgot.setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        tvRegister.setOnClickListener(v ->
                registerLauncher.launch(new Intent(this, RegisterActivity.class)));
        btnGoogle.setOnClickListener(v -> demoFeature());
        btnFacebook.setOnClickListener(v -> demoFeature());
    }

    private void attemptLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        AuthResult result = auth.login(email, password);
        if (!result.success) {
            Toast.makeText(this, result.messageRes, Toast.LENGTH_SHORT).show();
            return;
        }

        if (result.requiresTwoFactor) {
            Intent intent = new Intent(this, TwoFactorActivity.class);
            intent.putExtra(TwoFactorActivity.EXTRA_EMAIL, email);
            intent.putExtra(TwoFactorActivity.EXTRA_REMEMBER, cbRemember.isChecked());
            startActivity(intent);
            return;
        }

        User user = auth.users().findByEmail(email);
        if (user != null) {
            session.saveSession(user, cbRemember.isChecked());
        }
        Toast.makeText(this, R.string.toast_login_success, Toast.LENGTH_SHORT).show();
        openNotes();
    }

    private void fillDemoAccount() {
        etEmail.setText(UserStore.DEMO_EMAIL);
        etPassword.setText(UserStore.DEMO_PASSWORD);
        etPassword.requestFocus();
        Toast.makeText(this, R.string.toast_demo_filled, Toast.LENGTH_SHORT).show();
    }

    private void openNotes() {
        Intent intent = new Intent(this, NoteListActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void demoFeature() {
        Toast.makeText(this, R.string.toast_demo_feature, Toast.LENGTH_SHORT).show();
    }
}
