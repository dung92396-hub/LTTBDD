package com.example.notesapp.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.ui.notes.NoteListActivity;
import com.example.notesapp.util.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;

public class TwoFactorActivity extends AppCompatActivity {

    public static final String EXTRA_EMAIL = "extra_email";
    public static final String EXTRA_REMEMBER = "extra_remember";

    private AuthProtocol auth;
    private EditText etCode;
    private String email;
    private boolean remember;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_two_factor);

        auth = AuthManager.get(this);
        email = getIntent().getStringExtra(EXTRA_EMAIL);
        remember = getIntent().getBooleanExtra(EXTRA_REMEMBER, false);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        ThemeManager.applyAccent(this, toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            auth.clearPending();
            finish();
        });

        etCode = findViewById(R.id.et_code);
        Button btnVerify = findViewById(R.id.btn_verify);
        ThemeManager.tintPrimaryButton(btnVerify);
        btnVerify.setOnClickListener(v -> verify());
    }

    private void verify() {
        String code = etCode.getText().toString().trim();
        if (TextUtils.isEmpty(code)) {
            Toast.makeText(this, R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        AuthResult result = auth.verifyTwoFactor(code);
        if (!result.success) {
            Toast.makeText(this, result.messageRes, Toast.LENGTH_SHORT).show();
            return;
        }

        if (remember && email != null) {
            User user = auth.users().findByEmail(email);
            if (user != null) {
                auth.session().saveSession(user, true);
            }
        }

        Intent intent = new Intent(this, NoteListActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
