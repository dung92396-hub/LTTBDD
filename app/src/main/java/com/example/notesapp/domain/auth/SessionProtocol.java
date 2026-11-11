package com.example.notesapp.domain.auth;

import com.example.notesapp.data.model.User;

/**
 * Hợp đồng phiên đăng nhập dùng chung giữa các màn hình.
 * Mọi màn hình đọc/ghi phiên qua interface này thay vì phụ thuộc lớp cụ thể.
 */
public interface SessionProtocol {

    void saveSession(User user);

    void saveSession(User user, boolean rememberMe);

    boolean isLoggedIn();

    boolean isRemembered();

    String getEmail();

    String getDisplayName();

    void logout();
}
