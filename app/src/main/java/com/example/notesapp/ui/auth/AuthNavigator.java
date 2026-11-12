package com.example.notesapp.ui.auth;

/**
 * Hợp đồng điều hướng nội bộ giữa các màn hình xác thực.
 * Nhờ đó các fragment không phụ thuộc trực tiếp vào {@link AuthActivity}.
 */
public interface AuthNavigator {

    void showRegister();

    void showForgotPassword();

    void showTwoFactor();
}
