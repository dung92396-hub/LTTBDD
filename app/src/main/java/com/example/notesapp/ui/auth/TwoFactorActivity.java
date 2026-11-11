package com.example.notesapp.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.domain.auth.AuthResult;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;

public class TwoFactorActivity extends AppCompatActivity {

    private AuthProtocol auth;
    private EditText etCode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_two_factor);

        auth = AuthManager.get(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        WindowChrome.applyAccent(this, toolbar);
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

        Navigation.openNotes(this);
    }
}
