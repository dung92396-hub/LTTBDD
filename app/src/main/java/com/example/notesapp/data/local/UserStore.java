package com.example.notesapp.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.notesapp.data.local.room.AppDatabase;
import com.example.notesapp.data.local.room.UserDao;
import com.example.notesapp.data.model.User;
import com.example.notesapp.domain.auth.UserDirectory;

import java.util.List;
import java.util.Locale;

/**
 * Lưu tài khoản cục bộ bằng Room, có migrate dữ liệu JSON cũ từ SharedPreferences.
 * Tài khoản demo luôn sẵn sàng để đăng nhập ngay sau khi cài ứng dụng.
 */
public class UserStore implements UserDirectory {

    private static final String PREFS = "users_store";
    private static final String KEY_USERS = "users";
    private static final String KEY_SEED_VERSION = "seed_version";
    private static final String KEY_ROOM_MIGRATED = "room_migrated";
    private static final int SEED_VERSION = 2;

    public static final String DEMO_EMAIL = "demo@notes.app";
    public static final String DEMO_PASSWORD = "123456";
    public static final String DEMO_NAME = "Người dùng Demo";

    private final SharedPreferences prefs;
    private final UserDao userDao;

    public UserStore(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        userDao = AppDatabase.get(app).userDao();
        migrateLegacyUsers();
        migrateDemoAccount();
        if (findByEmail(DEMO_EMAIL) == null) {
            seedDemoUser();
        }
    }

    private void seedDemoUser() {
        User demo = new User(DEMO_EMAIL, DEMO_NAME, DEMO_PASSWORD);
        demo.setTwoFactorEnabled(false);
        save(demo);
    }

    /**
     * Bản cũ bật 2FA mặc định khiến tài khoản demo không đăng nhập được ngay.
     * Tắt 2FA cho demo một lần duy nhất khi nâng cấp dữ liệu.
     */
    private void migrateDemoAccount() {
        if (prefs.getInt(KEY_SEED_VERSION, 1) >= SEED_VERSION) {
            return;
        }
        User demo = findByEmail(DEMO_EMAIL);
        if (demo != null) {
            demo.setTwoFactorEnabled(false);
            save(demo);
        }
        prefs.edit().putInt(KEY_SEED_VERSION, SEED_VERSION).apply();
    }

    /**
     * Chuyển danh bạ tài khoản từ SharedPreferences + JSON sang Room (chỉ một lần).
     */
    private void migrateLegacyUsers() {
        if (prefs.getBoolean(KEY_ROOM_MIGRATED, false)) {
            return;
        }
        String raw = prefs.getString(KEY_USERS, null);
        if (raw != null) {
            List<User> stored = UserJson.parseList(raw);
            if (stored != null) {
                for (User user : stored) {
                    String email = key(user.getEmail());
                    if (!email.isEmpty()) {
                        user.setEmail(email);
                        userDao.upsert(user);
                    }
                }
            }
        }
        prefs.edit().putBoolean(KEY_ROOM_MIGRATED, true).apply();
    }

    @Override
    public User findByEmail(String email) {
        if (email == null) {
            return null;
        }
        return userDao.findByEmail(key(email));
    }

    @Override
    public boolean exists(String email) {
        return userDao.countByEmail(key(email)) > 0;
    }

    @Override
    public void save(User user) {
        if (user == null) {
            return;
        }
        String email = key(user.getEmail());
        if (email.isEmpty()) {
            return;
        }
        user.setEmail(email);
        userDao.upsert(user);
    }

    private String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
