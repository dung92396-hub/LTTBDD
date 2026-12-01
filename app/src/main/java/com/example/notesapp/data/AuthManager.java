package com.example.notesapp.data;

import android.content.Context;
import android.util.Patterns;

import com.example.notesapp.R;
import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.AuthProtocol;
import com.example.notesapp.protocol.AuthResult;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.protocol.UserDirectory;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.auth.UserProfileChangeRequest;

public class AuthManager implements AuthProtocol {

    public static final int MIN_PASSWORD_LENGTH = 6;
    private static volatile AuthManager instance;

    private final FirebaseAuth firebaseAuth;
    private final UserStore store;
    private final SessionManager session;
    private final FirestoreUserRepository userRepo;

    private AuthManager(Context context) {
        firebaseAuth = FirebaseAuth.getInstance();
        store = new UserStore(context);
        session = new SessionManager(context);
        userRepo = new FirestoreUserRepository(store);
    }

    public static AuthManager get(Context context) {
        if (instance == null) {
            synchronized (AuthManager.class) {
                if (instance == null) {
                    instance = new AuthManager(context.getApplicationContext());
                }
            }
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
// Xử lý đăng nhập email/password
    @Override
    public void login(String email, String password, AuthCallback callback) {
        String normalizedEmail = email == null ? "" : email.trim();

        firebaseAuth.signInWithEmailAndPassword(normalizedEmail, password)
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

                    syncAndSaveSession(fbUser, normalizedEmail, "password", false, callback);
                });
    }
//Xử lý đăng nhập bằng google
    @Override
    public void loginWithGoogle(String idToken, AuthCallback callback) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        firebaseAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onResult(AuthResult.fail("Đăng nhập Google thất bại"));
                        return;
                    }

                    FirebaseUser fbUser = firebaseAuth.getCurrentUser();
                    if (fbUser == null || fbUser.getEmail() == null) {
                        callback.onResult(AuthResult.fail(R.string.auth_error_account_not_found));
                        return;
                    }

                    syncAndSaveSession(fbUser, fbUser.getEmail(), "google.com", true, callback);
                });
    }


     //Hàm dùng chung để đồng bộ thông tin User lên Firestore và lưu Session, tránh lặp lại logic giữa login thường và login Google.

    private void syncAndSaveSession(FirebaseUser fbUser, String email, String provider, boolean syncProfileBack, AuthCallback callback) {
        String fallbackName = (fbUser.getDisplayName() != null && !fbUser.getDisplayName().isEmpty())
                ? fbUser.getDisplayName()
                : email;

        userRepo.syncUserOnAuth(fbUser.getUid(), email, fallbackName, provider, (syncedUser, error) -> {
            User finalUser = syncedUser != null ? syncedUser : new User(fbUser.getUid(), email, fallbackName, provider);

            if (syncProfileBack && finalUser.getDisplayName() != null
                    && !finalUser.getDisplayName().equals(fbUser.getDisplayName())) {
                UserProfileChangeRequest syncName = new UserProfileChangeRequest.Builder()
                        .setDisplayName(finalUser.getDisplayName())
                        .build();
                fbUser.updateProfile(syncName);
            }

            session.saveSession(finalUser);
            callback.onResult(AuthResult.ok());
        });
    }
//Xử lý đăng ký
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
                    if (fbUser == null) {
                        callback.onResult(AuthResult.fail(R.string.auth_error_account_not_found));
                        return;
                    }

                    UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                            .setDisplayName(normalizedName)
                            .build();

                    fbUser.updateProfile(profileUpdates).addOnCompleteListener(updateTask ->
                            userRepo.syncUserOnAuth(fbUser.getUid(), normalizedEmail, normalizedName, "password", (user, error) -> {
                                firebaseAuth.signOut();
                                callback.onResult(AuthResult.ok());
                            })
                    );
                });
    }
//Xử lý quên mật khẩu
    @Override
    public void requestPasswordReset(String email, AuthCallback callback) {
        String normalizedEmail = email == null ? "" : email.trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onResult(AuthResult.fail(R.string.auth_error_invalid_email));
            return;
        }

        firebaseAuth.sendPasswordResetEmail(normalizedEmail)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onResult(AuthResult.ok());
                    } else {
                        callback.onResult(AuthResult.fail(getErrorMessage(task.getException(), "Không thể gửi email khôi phục")));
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
        if (fbUser == null || fbUser.getEmail() == null) {
            callback.onResult(AuthResult.fail(R.string.auth_error_session_expired));
            return;
        }

        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(normalizedName)
                .build();

        fbUser.updateProfile(profileUpdates).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                callback.onResult(AuthResult.fail(getErrorMessage(task.getException(), "Không thể cập nhật tên hiển thị")));
                return;
            }

            userRepo.updateDisplayName(fbUser.getUid(), fbUser.getEmail(), normalizedName, (updatedUser, error) -> {
                if (updatedUser != null) {
                    session.saveSession(updatedUser, session.isRemembered());
                }
                callback.onResult(AuthResult.ok());
            });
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

        if (!isEmailPasswordUser(fbUser)) {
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
                    callback.onResult(AuthResult.fail(getErrorMessage(updateTask.getException(), "Không thể đổi mật khẩu")));
                }
            });
        });
    }

    private boolean isEmailPasswordUser(FirebaseUser fbUser) {
        for (UserInfo info : fbUser.getProviderData()) {
            if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) {
                return true;
            }
        }
        return false;
    }

    private String getErrorMessage(Exception e, String fallback) {
        return (e != null && e.getLocalizedMessage() != null) ? e.getLocalizedMessage() : fallback;
    }
}