package com.example.notesapp.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.data.local.UserStore;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.domain.auth.AuthResult;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.theme.ThemeManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Fragment đăng nhập, được host trong {@link AuthActivity}.
 */
public class LoginFragment extends Fragment {

    private AuthProtocol auth;
    private SessionProtocol session;

    private EditText etEmail;
    private EditText etPassword;
    private CheckBox cbRemember;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        auth = AuthManager.get(requireContext());
        session = auth.session();

        bindViews(view);
        bindActions(view);

        getParentFragmentManager().setFragmentResultListener(
                RegisterFragment.REQUEST_KEY, getViewLifecycleOwner(),
                (requestKey, result) -> {
                    String email = result.getString(RegisterFragment.RESULT_EMAIL);
                    if (email != null) {
                        etEmail.setText(email);
                        etPassword.requestFocus();
                    }
                });
    }

    private void bindViews(View view) {
        etEmail = view.findViewById(R.id.et_email);
        etPassword = view.findViewById(R.id.et_password);
        cbRemember = view.findViewById(R.id.cb_remember);
    }

    private void bindActions(View view) {
        Button btnLogin = view.findViewById(R.id.btn_login);
        Button btnDemo = view.findViewById(R.id.btn_demo_fill);
        Button btnGoogle = view.findViewById(R.id.btn_google);
        Button btnFacebook = view.findViewById(R.id.btn_facebook);
        TextView tvForgot = view.findViewById(R.id.tv_forgot);
        TextView tvRegister = view.findViewById(R.id.tv_register);

        ThemeManager.tintPrimaryButton(btnLogin);

        btnLogin.setOnClickListener(v -> attemptLogin());
        btnDemo.setOnClickListener(v -> fillDemoAccount());
        tvForgot.setOnClickListener(v -> navigator().showForgotPassword());
        tvRegister.setOnClickListener(v -> navigator().showRegister());
        btnGoogle.setOnClickListener(v -> confirmProviderLogin(
                AuthProtocol.PROVIDER_GOOGLE,
                getString(R.string.social_google_email),
                getString(R.string.social_google_account_name),
                R.string.social_google_title,
                R.string.social_google_message));
        btnFacebook.setOnClickListener(v -> confirmProviderLogin(
                AuthProtocol.PROVIDER_FACEBOOK,
                getString(R.string.social_facebook_email),
                getString(R.string.social_facebook_account_name),
                R.string.social_facebook_title,
                R.string.social_facebook_message));
    }

    private void attemptLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(requireContext(), R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        AuthResult result = auth.login(email, password, cbRemember.isChecked());
        if (!result.success) {
            Toast.makeText(requireContext(), result.messageRes, Toast.LENGTH_SHORT).show();
            return;
        }

        if (result.requiresTwoFactor) {
            navigator().showTwoFactor();
            return;
        }

        Toast.makeText(requireContext(), R.string.toast_login_success, Toast.LENGTH_SHORT).show();
        Navigation.openNotes(requireActivity());
    }

    private void fillDemoAccount() {
        etEmail.setText(UserStore.DEMO_EMAIL);
        etPassword.setText(UserStore.DEMO_PASSWORD);
        etPassword.requestFocus();
        Toast.makeText(requireContext(), R.string.toast_demo_filled, Toast.LENGTH_SHORT).show();
    }

    private void confirmProviderLogin(String provider, String email, String displayName,
                                      @StringRes int titleRes, @StringRes int messageRes) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(titleRes)
                .setMessage(getString(messageRes, email))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.social_continue, (dialog, which) ->
                        performProviderLogin(provider, email, displayName))
                .show();
    }

    private void performProviderLogin(String provider, String email, String displayName) {
        AuthResult result = auth.loginWithProvider(provider, email, displayName,
                cbRemember.isChecked());
        if (!result.success) {
            Toast.makeText(requireContext(), result.messageRes, Toast.LENGTH_SHORT).show();
            return;
        }

        if (result.requiresTwoFactor) {
            navigator().showTwoFactor();
            return;
        }

        Toast.makeText(requireContext(), R.string.toast_login_success, Toast.LENGTH_SHORT).show();
        Navigation.openNotes(requireActivity());
    }

    private AuthNavigator navigator() {
        return (AuthNavigator) requireActivity();
    }
}
