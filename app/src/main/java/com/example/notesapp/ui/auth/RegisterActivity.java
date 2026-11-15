package com.example.notesapp.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.util.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;

public class RegisterActivity extends AppCompatActivity {

    public static final String EXTRA_EMAIL = "extra_email";

    private AuthProtocol auth;

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = AuthManager.get(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        ThemeManager.applyAccent(this, toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm_password);

        Button btnRegister = findViewById(R.id.btn_register);
        TextView tvLogin = findViewById(R.id.tv_login);
        ThemeManager.tintPrimaryButton(btnRegister);

        btnRegister.setOnClickListener(v -> attemptRegister());
        tvLogin.setOnClickListener(v -> finish());
    }
    private void showAuthError(AuthResult result) {
        if (result.errorMessage != null) {
            Toast.makeText(this, result.errorMessage, Toast.LENGTH_LONG).show();
        } else if (result.messageRes != 0) {
            Toast.makeText(this, result.messageRes, Toast.LENGTH_SHORT).show();
        }
    }
    private void attemptRegister() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm = etConfirm.getText().toString();

        if (TextUtils.isEmpty(name) || TextUtils.isEmpty(email) || TextUtils.isEmpty(password)
                || TextUtils.isEmpty(confirm)) {
            Toast.makeText(this, R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!password.equals(confirm)) {
            Toast.makeText(this, R.string.toast_password_mismatch, Toast.LENGTH_SHORT).show();
            return;
        }

        auth.register(name, email, password, result -> {
            if (!result.success) {
                showAuthError(result);
                return;
            }

            Toast.makeText(this, R.string.toast_register_success, Toast.LENGTH_SHORT).show();
            Intent data = new Intent();
            data.putExtra(EXTRA_EMAIL, email);
            setResult(RESULT_OK, data);
            finish();
        });
}}
