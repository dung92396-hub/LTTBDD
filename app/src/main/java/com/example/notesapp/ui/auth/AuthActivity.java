package com.example.notesapp.ui.auth;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.theme.WindowChrome;

/**
 * Activity xác thực duy nhất, chứa nhiều fragment (đăng nhập, đăng ký,
 * quên mật khẩu, xác thực 2 bước) và chuyển đổi giữa chúng.
 */
public class AuthActivity extends AppCompatActivity implements AuthNavigator {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionProtocol session = AuthManager.get(this).session();
        if (session.isRemembered()) {
            Navigation.openNotes(this);
            return;
        }

        setContentView(R.layout.activity_auth);
        WindowChrome.applyStatusBar(this);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.auth_container, new LoginFragment(), "fragment_login")
                    .commit();
        }
    }

    @Override
    public void showRegister() {
        push(new RegisterFragment());
    }

    @Override
    public void showForgotPassword() {
        push(new ForgotPasswordFragment());
    }

    @Override
    public void showTwoFactor() {
        push(new TwoFactorFragment());
    }

    private void push(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.auth_container, fragment)
                .addToBackStack(null)
                .commit();
    }
}
