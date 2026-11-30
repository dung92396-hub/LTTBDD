package com.example.notesapp.protocol;

public interface AuthProtocol {
    interface AuthCallback {
        void onResult(AuthResult result);
    }

    void login(String email, String password, AuthCallback callback);
    void loginWithGoogle(String idToken, AuthCallback callback);

    void register(String displayName, String email, String password, AuthCallback callback);

    void requestPasswordReset(String email, AuthCallback callback);

    void updateDisplayName(String newDisplayName, AuthCallback callback);

    void changePassword(String currentPassword, String newPassword, AuthCallback callback);

    SessionProtocol session();

    UserDirectory users();
}