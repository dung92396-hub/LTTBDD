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
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.ui.notes.NoteListActivity;
import com.example.notesapp.util.ThemeManager;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {

    private AuthProtocol auth;
    private SessionProtocol session;
    private GoogleSignInClient googleSignInClient;

    private EditText etEmail;
    private EditText etPassword;
    private CheckBox cbRemember;

    private static final String PREFS_AUTOFILL = "login_autofill_prefs";
    private static final String KEY_SAVED_EMAIL = "saved_email";
    private static final String KEY_SAVED_PASS = "saved_pass";
    private static final String KEY_IS_SAVED = "is_saved";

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

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    try {
                        GoogleSignInAccount account = GoogleSignIn.getSignedInAccountFromIntent(result.getData())
                                .getResult(ApiException.class);
                        if (account != null && account.getIdToken() != null) {
                            handleGoogleToken(account.getIdToken());
                        } else {
                            Toast.makeText(this, "Không lấy được Google ID Token", Toast.LENGTH_SHORT).show();
                        }
                    } catch (ApiException e) {
                        Toast.makeText(this, "Lỗi Google Sign-In (Mã: " + e.getStatusCode() + ")", Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = AuthManager.get(this);
        session = auth.session();

        // 1. Nếu có chọn "Ghi nhớ đăng nhập" và Firebase vẫn còn phiên -> vào thẳng màn hình ghi chú
        if (session.isRemembered()) {
            openNotes();
            return;
        }

        // 2. Nếu không chọn "Ghi nhớ đăng nhập" ở lần trước mà vẫn còn sót phiên -> dọn dẹp sạch
        if (FirebaseAuth.getInstance().getCurrentUser() != null || session.isLoggedIn()) {
            session.logout();
        }

        setContentView(R.layout.activity_login);
        ThemeManager.applyStatusBar(this);

        setupGoogleSignIn();
        bindViews();
        bindActions();
        loadAutofillCredentials();
    }

    private void setupGoogleSignIn() {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);
    }

    private void bindViews() {
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        cbRemember = findViewById(R.id.cb_remember);
    }

    private void bindActions() {
        Button btnLogin = findViewById(R.id.btn_login);
        Button btnGoogle = findViewById(R.id.btn_google);
        TextView tvForgot = findViewById(R.id.tv_forgot);
        TextView tvRegister = findViewById(R.id.tv_register);

        ThemeManager.tintPrimaryButton(btnLogin);

        btnLogin.setOnClickListener(v -> attemptLogin());
        tvForgot.setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        tvRegister.setOnClickListener(v ->
                registerLauncher.launch(new Intent(this, RegisterActivity.class)));
        btnGoogle.setOnClickListener(v -> {
            Intent signInIntent = googleSignInClient.getSignInIntent();
            googleSignInLauncher.launch(signInIntent);
        });
    }

    private void showAuthError(AuthResult result) {
        if (result.errorMessage != null) {
            Toast.makeText(this, result.errorMessage, Toast.LENGTH_LONG).show();
        } else if (result.messageRes != 0) {
            Toast.makeText(this, result.messageRes, Toast.LENGTH_SHORT).show();
        }
    }

    private void attemptLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        auth.login(email, password, result -> {
            if (!result.success) {
                showAuthError(result);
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
            saveAutofillCredentials(email, password, cbRemember.isChecked());
            Toast.makeText(this, R.string.toast_login_success, Toast.LENGTH_SHORT).show();
            openNotes();
        });
    }

    private void handleGoogleToken(String idToken) {
        auth.loginWithGoogle(idToken, result -> {
            if (!result.success) {
                showAuthError(result);
                return;
            }

            FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
            if (fbUser != null && fbUser.getEmail() != null) {
                User user = auth.users().findByEmail(fbUser.getEmail());
                if (user != null) {
                    session.saveSession(user, cbRemember.isChecked());
                }
            }

            Toast.makeText(this, R.string.toast_login_success, Toast.LENGTH_SHORT).show();
            openNotes();
        });
    }
    private void saveAutofillCredentials(String email, String password, boolean remember) {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_AUTOFILL, MODE_PRIVATE);
        if (remember) {
            prefs.edit()
                    .putString(KEY_SAVED_EMAIL, email)
                    .putString(KEY_SAVED_PASS, password)
                    .putBoolean(KEY_IS_SAVED, true)
                    .apply();
        } else {
            prefs.edit().clear().apply();
        }
    }

    private void loadAutofillCredentials() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_AUTOFILL, MODE_PRIVATE);
        if (prefs.getBoolean(KEY_IS_SAVED, false)) {
            etEmail.setText(prefs.getString(KEY_SAVED_EMAIL, ""));
            etPassword.setText(prefs.getString(KEY_SAVED_PASS, ""));
            cbRemember.setChecked(true);
        }
    }
    private void openNotes() {
        Intent intent = new Intent(this, NoteListActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}