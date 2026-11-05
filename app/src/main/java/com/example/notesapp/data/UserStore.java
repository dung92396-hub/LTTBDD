package com.example.notesapp.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.notesapp.data.model.User;
import com.example.notesapp.protocol.UserDirectory;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Lưu tài khoản cục bộ bằng SharedPreferences + JSON (phục vụ demo).
 * Tài khoản demo luôn sẵn sàng để đăng nhập ngay sau khi cài ứng dụng.
 */
public class UserStore implements UserDirectory {

    private static final String PREFS = "users_store";
    private static final String KEY_USERS = "users";
    private static final String KEY_SEED_VERSION = "seed_version";
    private static final int SEED_VERSION = 2;

    public static final String DEMO_EMAIL = "demo@notes.app";
    public static final String DEMO_PASSWORD = "123456";
    public static final String DEMO_NAME = "Người dùng Demo";

    private final SharedPreferences prefs;
    private final Map<String, User> users = new LinkedHashMap<>();

    public UserStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
        migrateDemoAccount();
        if (!users.containsKey(key(DEMO_EMAIL))) {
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
        User demo = users.get(key(DEMO_EMAIL));
        if (demo != null) {
            demo.setTwoFactorEnabled(false);
            save(demo);
        }
        prefs.edit().putInt(KEY_SEED_VERSION, SEED_VERSION).apply();
    }

    @Override
    public User findByEmail(String email) {
        if (email == null) {
            return null;
        }
        return users.get(key(email));
    }

    @Override
    public boolean exists(String email) {
        return findByEmail(email) != null;
    }

    @Override
    public void save(User user) {
        users.put(key(user.getEmail()), user);
        persist();
    }

    private String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private void load() {
        String raw = prefs.getString(KEY_USERS, null);
        if (raw == null) {
            return;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                User user = new User();
                user.setEmail(o.optString("email"));
                user.setDisplayName(o.optString("displayName"));
                user.setPassword(o.optString("password"));
                user.setTwoFactorEnabled(o.optBoolean("twoFactorEnabled"));
                if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                    users.put(key(user.getEmail()), user);
                }
            }
        } catch (JSONException ignored) {
            // Dữ liệu hỏng -> bỏ qua, tài khoản demo sẽ được tạo lại.
        }
    }

    private void persist() {
        JSONArray array = new JSONArray();
        for (User user : users.values()) {
            JSONObject o = new JSONObject();
            try {
                o.put("email", user.getEmail());
                o.put("displayName", user.getDisplayName());
                o.put("password", user.getPassword());
                o.put("twoFactorEnabled", user.isTwoFactorEnabled());
            } catch (JSONException ignored) {
                // Không xảy ra với các khóa cố định.
            }
            array.put(o);
        }
        prefs.edit().putString(KEY_USERS, array.toString()).apply();
    }
}
