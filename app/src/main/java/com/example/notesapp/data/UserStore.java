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
 * Lưu thông tin hồ sơ tài khoản cục bộ bằng SharedPreferences + JSON
 * để đồng bộ tên hiển thị và cài đặt bảo mật với Firebase Authentication.
 */
public class UserStore implements UserDirectory {

    private static final String PREFS = "users_store";
    private static final String KEY_USERS = "users";

    private final SharedPreferences prefs;
    private final Map<String, User> users = new LinkedHashMap<>();

    public UserStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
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
        if (user == null || user.getEmail() == null) {
            return;
        }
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
                user.setUid(o.optString("uid"));
                user.setEmail(o.optString("email"));
                user.setDisplayName(o.optString("displayName"));
                user.setAuthProvider(o.optString("authProvider"));
                user.setCreatedAt(o.optLong("createdAt"));
                user.setUpdatedAt(o.optLong("updatedAt"));
                if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                    users.put(key(user.getEmail()), user);
                }
            }
        } catch (JSONException ignored) {
            // Dữ liệu hỏng -> bỏ qua.
        }
    }

    private void persist() {
        JSONArray array = new JSONArray();
        for (User user : users.values()) {
            JSONObject o = new JSONObject();
            try {
                o.put("uid", user.getUid());
                o.put("email", user.getEmail());
                o.put("displayName", user.getDisplayName());
                o.put("authProvider", user.getAuthProvider());
                o.put("createdAt", user.getCreatedAt());
                o.put("updatedAt", user.getUpdatedAt());
            } catch (JSONException ignored) {
                // Không xảy ra với các khóa cố định.
            }
            array.put(o);
        }
        prefs.edit().putString(KEY_USERS, array.toString()).apply();
    }
}