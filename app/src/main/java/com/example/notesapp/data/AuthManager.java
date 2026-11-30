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

    private static AuthManager instance;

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

                    String fallbackName = fbUser.getDisplayName() != null ? fbUser.getDisplayName() : email;
                    userRepo.syncUserOnAuth(fbUser.getUid(), email, fallbackName, "password", (syncedUser, error) -> {
                        User finalUser = syncedUser != null ? syncedUser : new User(fbUser.getUid(), email, fallbackName, "password");
                        session.saveSession(finalUser);
                        callback.onResult(AuthResult.ok());
                    });
                });
    }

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

                    String email = fbUser.getEmail();
                    String googleName = fbUser.getDisplayName() != null ? fbUser.getDisplayName() : email;

                    userRepo.syncUserOnAuth(fbUser.getUid(), email, googleName, "google.com", (syncedUser, error) -> {
                        User finalUser = syncedUser != null ? syncedUser : new User(fbUser.getUid(), email, googleName, "google.com");

                        // Đồng bộ ngược lại Firebase Profile nếu tên trên Firestore khác với tên Google
                        if (finalUser.getDisplayName() != null && !finalUser.getDisplayName().equals(fbUser.getDisplayName())) {
                            UserProfileChangeRequest syncName = new UserProfileChangeRequest.Builder()
                                    .setDisplayName(finalUser.getDisplayName())
                                    .build();
                            fbUser.updateProfile(syncName);
                        }

                        session.saveSession(finalUser);
                        callback.onResult(AuthResult.ok());
                    });
                });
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
                        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                                .setDisplayName(normalizedName)
                                .build();
                        fbUser.updateProfile(profileUpdates).addOnCompleteListener(updateTask -> {
                            userRepo.syncUserOnAuth(fbUser.getUid(), normalizedEmail, normalizedName, "password", (user, error) -> {
                                firebaseAuth.signOut();
                                callback.onResult(AuthResult.ok());
                            });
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

            userRepo.updateDisplayName(fbUser.getUid(), currentEmail, normalizedName, (updatedUser, error) -> {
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
}