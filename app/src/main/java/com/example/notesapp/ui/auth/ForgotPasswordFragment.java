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
import com.example.notesapp.ui.theme.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Fragment khôi phục mật khẩu (giả lập), được host trong {@link AuthActivity}.
 */
public class ForgotPasswordFragment extends Fragment {

    private AuthProtocol auth;
    private EditText etEmail;
    private TextView tvStatus;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_forgot_password, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        auth = AuthManager.get(requireContext());

        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setBackgroundColor(ThemeManager.getAccent(requireContext()));
        toolbar.setNavigationOnClickListener(v -> close());

        etEmail = view.findViewById(R.id.et_email);
        tvStatus = view.findViewById(R.id.tv_status);
        Button btnSend = view.findViewById(R.id.btn_send);
        TextView tvBackLogin = view.findViewById(R.id.tv_back_login);

        ThemeManager.tintPrimaryButton(btnSend);

        btnSend.setOnClickListener(v -> sendResetLink());
        tvBackLogin.setOnClickListener(v -> close());
    }

    private void sendResetLink() {
        String email = etEmail.getText().toString().trim();
        if (TextUtils.isEmpty(email)) {
            Toast.makeText(requireContext(), R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        auth.requestPasswordReset(email);
        tvStatus.setVisibility(TextView.VISIBLE);
        tvStatus.setText(R.string.toast_reset_sent);
        Toast.makeText(requireContext(), R.string.toast_reset_sent, Toast.LENGTH_SHORT).show();
    }

    private void close() {
        getParentFragmentManager().popBackStack();
    }
}
