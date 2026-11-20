package com.example.notesapp.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.domain.auth.AuthResult;
import com.example.notesapp.ui.theme.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Fragment đăng ký tài khoản. Khi thành công, trả email về {@link LoginFragment}
 * qua Fragment Result API rồi tự đóng.
 */
public class RegisterFragment extends Fragment {

    public static final String REQUEST_KEY = "register_request";
    public static final String RESULT_EMAIL = "result_email";

    private AuthProtocol auth;

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etConfirm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_register, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        auth = AuthManager.get(requireContext());

        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setBackgroundColor(ThemeManager.getAccent(requireContext()));
        toolbar.setNavigationOnClickListener(v -> close());

        etName = view.findViewById(R.id.et_name);
        etEmail = view.findViewById(R.id.et_email);
        etPassword = view.findViewById(R.id.et_password);
        etConfirm = view.findViewById(R.id.et_confirm_password);

        Button btnRegister = view.findViewById(R.id.btn_register);
        TextView tvLogin = view.findViewById(R.id.tv_login);
        ThemeManager.tintPrimaryButton(btnRegister);

        btnRegister.setOnClickListener(v -> attemptRegister());
        tvLogin.setOnClickListener(v -> close());
    }

    private void attemptRegister() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm = etConfirm.getText().toString();

        if (TextUtils.isEmpty(name) || TextUtils.isEmpty(email) || TextUtils.isEmpty(password)
                || TextUtils.isEmpty(confirm)) {
            Toast.makeText(requireContext(), R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!password.equals(confirm)) {
            Toast.makeText(requireContext(), R.string.toast_password_mismatch,
                    Toast.LENGTH_SHORT).show();
            return;
        }

        AuthResult result = auth.register(name, email, password);
        if (!result.success) {
            Toast.makeText(requireContext(), result.messageRes, Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(requireContext(), R.string.toast_register_success,
                Toast.LENGTH_SHORT).show();

        Bundle data = new Bundle();
        data.putString(RESULT_EMAIL, email);
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, data);
        close();
    }

    private void close() {
        getParentFragmentManager().popBackStack();
    }
}
