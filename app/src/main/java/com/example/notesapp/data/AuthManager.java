package com.example.notesapp.data;

import android.content.Context;
import android.util.Patterns;

import com.example.notesapp.R;
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.protocol.UserDirectory;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;

public class AuthManager implements AuthProtocol {

    public static final String TWO_FACTOR_CODE = "123456";
    private static final int MIN_PASSWORD_LENGTH = 6;

    private static AuthManager instance;

    private final FirebaseAuth firebaseAuth;
    private final UserStore store;
    private final SessionManager session;
    private User pendingUser;

    private AuthManager(Context context) {
        firebaseAuth = FirebaseAuth.getInstance();
        store = new UserStore(context);
        session = new SessionManager(context);
    }

    public static synchronized AuthManager get(Context context) {
        if (instance == null) {
            instance = new AuthManager(context.getApplicationContext());
        }
        return instance;
    }

    @Override
    public SessionProtocol session() {
        return session;
    }

    @Override
    public UserDirectory users() {
        return store;
    }

    @Override
    public void login(String email, String password, AuthCallback callback) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onResult(AuthResult.fail("Email hoặc mật khẩu không chính xác"));
                        return;
                    }

                    FirebaseUser fbUser = firebaseAuth.getCurrentUser();
                    if (fbUser == null) {
                        callback.onResult(AuthResult.fail(R.string.auth_error_account_not_found));
                        return;
                    }

                    // Đồng bộ hoặc lấy thông tin user từ store cục bộ (để giữ trạng thái 2FA)
                    User localUser = store.findByEmail(email);
                    if (localUser == null) {
                        String name = fbUser.getDisplayName() != null ? fbUser.getDisplayName() : email;
                        localUser = new User(email, name, ""); // Không lưu mật khẩu plain text
                        store.save(localUser);
                    }

                    if (localUser.isTwoFactorEnabled()) {
                        pendingUser = localUser;
                        callback.onResult(AuthResult.twoFactorRequired());
                        return;
                    }

                    session.saveSession(localUser);
                    callback.onResult(AuthResult.ok());
                });
    }
    @Override
    public void loginWithGoogle(String idToken, AuthCallback callback) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        firebaseAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onResult(AuthResult.fail("Email hoặc mật khẩu không chính xác"));
                        return;
                    }

                    FirebaseUser fbUser = firebaseAuth.getCurrentUser();
                    if (fbUser == null || fbUser.getEmail() == null) {
                        callback.onResult(AuthResult.fail(R.string.auth_error_account_not_found));
                        return;
                    }

                    String email = fbUser.getEmail();
                    String googleName = fbUser.getDisplayName() != null ? fbUser.getDisplayName() : email;

                    // Đồng bộ thông tin xuống UserStore cục bộ
                    User localUser = store.findByEmail(email);
                    if (localUser != null && localUser.getDisplayName() != null && !localUser.getDisplayName().trim().isEmpty()) {
                        // ĐÃ CÓ TÊN CŨ: Giữ nguyên tên đã đặt, không dùng tên Google ghi đè.
                        // Đồng thời cập nhật ngược lại tên cũ lên Firebase để tránh bị Google ghi đè trên server.
                        if (!localUser.getDisplayName().equals(fbUser.getDisplayName())) {
                            UserProfileChangeRequest syncName = new UserProfileChangeRequest.Builder()
                                    .setDisplayName(localUser.getDisplayName())
                                    .build();
                            fbUser.updateProfile(syncName);
                        }
                    } else {
                        // TÀI KHOẢN MỚI HOÀN TOÀN: Lấy tên từ Google
                        localUser = new User(email, googleName, "");
                        store.save(localUser);
                    }

                    session.saveSession(localUser);
                    callback.onResult(AuthResult.ok());
                });
    }
    @Override
    public AuthResult verifyTwoFactor(String code) {
        if (pendingUser == null) {
            return AuthResult.fail(R.string.auth_error_session_expired);
        }
        if (!TWO_FACTOR_CODE.equals(code)) {
            return AuthResult.fail(R.string.auth_error_invalid_code);
        }
        session.saveSession(pendingUser);
        pendingUser = null;
        return AuthResult.ok();
    }

    @Override
    public void register(String displayName, String email, String password, AuthCallback callback) {
        String normalizedEmail = email == null ? "" : email.trim();
        String normalizedName = displayName == null ? "" : displayName.trim();

        if (!Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onResult(AuthResult.fail(R.string.auth_error_invalid_email));
            return;
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            callback.onResult(AuthResult.fail(R.string.auth_error_short_password));
            return;
        }

        firebaseAuth.createUserWithEmailAndPassword(normalizedEmail, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onResult(AuthResult.fail("Email đã được đăng ký"));
                        return;
                    }

                    FirebaseUser fbUser = firebaseAuth.getCurrentUser();
                    if (fbUser != null) {
                        // Cập nhật Display Name lên Firebase Profile
                        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                                .setDisplayName(normalizedName)
                                .build();
                        fbUser.updateProfile(profileUpdates).addOnCompleteListener(updateTask -> {
                            User user = new User(normalizedEmail, normalizedName, "");
                            store.save(user);
                            firebaseAuth.signOut();
                            callback.onResult(AuthResult.ok());
                        });
                    } else {
                        User user = new User(normalizedEmail, normalizedName, "");
                        store.save(user);
                        firebaseAuth.signOut();
                        callback.onResult(AuthResult.ok());
                    }
                });
    }


    @Override
    public void requestPasswordReset(String email, AuthCallback callback) {
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onResult(AuthResult.ok());
                    } else {
                        String msg = task.getException() != null
                                ? task.getException().getLocalizedMessage()
                                : "Không thể gửi email khôi phục";
                        callback.onResult(AuthResult.fail(msg));
                    }
                });
    }
    @Override
    public void updateDisplayName(String newDisplayName, AuthCallback callback) {
        String normalizedName = newDisplayName == null ? "" : newDisplayName.trim();
        if (normalizedName.isEmpty()) {
            callback.onResult(AuthResult.fail(R.string.error_empty_display_name));
            return;
        }

        FirebaseUser fbUser = firebaseAuth.getCurrentUser();
        String currentEmail = session.getEmail();
        if (fbUser == null || currentEmail == null) {
            callback.onResult(AuthResult.fail(R.string.auth_error_session_expired));
            return;
        }

        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(normalizedName)
                .build();

        fbUser.updateProfile(profileUpdates).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                String msg = task.getException() != null
                        ? task.getException().getLocalizedMessage()
                        : "Không thể cập nhật tên hiển thị";
                callback.onResult(AuthResult.fail(msg));
                return;
            }

            User localUser = store.findByEmail(currentEmail);
            if (localUser == null) {
                localUser = new User(currentEmail, normalizedName, "");
            } else {
                localUser.setDisplayName(normalizedName);
            }
            store.save(localUser);
            session.saveSession(localUser, session.isRemembered());
            callback.onResult(AuthResult.ok());
        });
    }

    @Override
    public void changePassword(String currentPassword, String newPassword, AuthCallback callback) {
        if (currentPassword == null || currentPassword.isEmpty()
                || newPassword == null || newPassword.isEmpty()) {
            callback.onResult(AuthResult.fail(R.string.toast_fill_all));
            return;
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            callback.onResult(AuthResult.fail(R.string.auth_error_short_password));
            return;
        }

        FirebaseUser fbUser = firebaseAuth.getCurrentUser();
        if (fbUser == null || fbUser.getEmail() == null) {
            callback.onResult(AuthResult.fail(R.string.auth_error_session_expired));
            return;
        }

        boolean hasPasswordProvider = false;
        for (UserInfo info : fbUser.getProviderData()) {
            if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) {
                hasPasswordProvider = true;
                break;
            }
        }
        if (!hasPasswordProvider) {
            callback.onResult(AuthResult.fail(R.string.error_password_change_unsupported));
            return;
        }

        AuthCredential credential = EmailAuthProvider.getCredential(fbUser.getEmail(), currentPassword);
        fbUser.reauthenticate(credential).addOnCompleteListener(reauthTask -> {
            if (!reauthTask.isSuccessful()) {
                callback.onResult(AuthResult.fail(R.string.error_wrong_current_password));
                return;
            }

            fbUser.updatePassword(newPassword).addOnCompleteListener(updateTask -> {
                if (updateTask.isSuccessful()) {
                    callback.onResult(AuthResult.ok());
                } else {
                    String msg = updateTask.getException() != null
                            ? updateTask.getException().getLocalizedMessage()
                            : "Không thể đổi mật khẩu";
                    callback.onResult(AuthResult.fail(msg));
                }
            });
        });
    }
    @Override
    public void clearPending() {
        pendingUser = null;
        firebaseAuth.signOut();
    }
}