package com.example.notesapp.data.local;

import com.example.notesapp.data.model.User;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Chuyển đổi giữa {@link User} và JSON khi lưu/đọc danh bạ tài khoản.
 */
final class UserJson {

    private UserJson() {
    }

    /**
     * Đọc danh sách tài khoản từ chuỗi JSON đã lưu; trả về {@code null} nếu hỏng.
     */
    static List<User> parseList(String raw) {
        try {
            JSONArray array = new JSONArray(raw);
            List<User> users = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                User user = readUser(array.getJSONObject(i));
                if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                    users.add(user);
                }
            }
            return users;
        } catch (JSONException ignored) {
            return null;
        }
    }

    /**
     * Chuyển toàn bộ danh sách tài khoản thành chuỗi JSON để lưu.
     */
    static String serializeList(List<User> users) {
        JSONArray array = new JSONArray();
        for (User user : users) {
            array.put(writeUser(user));
        }
        return array.toString();
    }

    private static User readUser(JSONObject o) {
        User user = new User();
        user.setEmail(o.optString("email"));
        user.setDisplayName(o.optString("displayName"));
        user.setPassword(o.optString("password"));
        user.setTwoFactorEnabled(o.optBoolean("twoFactorEnabled"));
        return user;
    }

    private static JSONObject writeUser(User user) {
        JSONObject o = new JSONObject();
        try {
            o.put("email", user.getEmail());
            o.put("displayName", user.getDisplayName());
            o.put("password", user.getPassword());
            o.put("twoFactorEnabled", user.isTwoFactorEnabled());
        } catch (JSONException ignored) {
            // Không xảy ra với các khóa cố định.
        }
        return o;
    }
}
