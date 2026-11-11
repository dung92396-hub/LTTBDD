package com.example.notesapp.domain.auth;

import com.example.notesapp.data.model.User;

/**
 * Hợp đồng truy cập danh bạ tài khoản (đăng ký, đăng nhập, cài đặt bảo mật).
 */
public interface UserDirectory {

    User findByEmail(String email);

    boolean exists(String email);

    void save(User user);
}
