package com.example.notesapp.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;

public class ForgotPasswordActivity extends AppCompatActivity {

    private AuthProtocol auth;
    private EditText etEmail;
    private TextView tvStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        auth = AuthManager.get(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        WindowChrome.applyAccent(this, toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        etEmail = findViewById(R.id.et_email);
        tvStatus = findViewById(R.id.tv_status);
        Button btnSend = findViewById(R.id.btn_send);
        TextView tvBackLogin = findViewById(R.id.tv_back_login);

        ThemeManager.tintPrimaryButton(btnSend);

        btnSend.setOnClickListener(v -> sendResetLink());
        tvBackLogin.setOnClickListener(v -> finish());
    }

    private void sendResetLink() {
        String email = etEmail.getText().toString().trim();
        if (TextUtils.isEmpty(email)) {
            Toast.makeText(this, R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        auth.requestPasswordReset(email);
        tvStatus.setVisibility(TextView.VISIBLE);
        tvStatus.setText(R.string.toast_reset_sent);
        Toast.makeText(this, R.string.toast_reset_sent, Toast.LENGTH_SHORT).show();
    }
}
