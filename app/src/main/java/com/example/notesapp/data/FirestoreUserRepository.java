package com.example.notesapp.data;

import com.example.notesapp.data.model.User;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class FirestoreUserRepository {

    private static final String COLLECTION_USERS = "users";
    private final FirebaseFirestore db;
    private final UserStore localCache;

    public interface UserCallback {
        void onComplete(User user, Exception error);
    }

    public FirestoreUserRepository(UserStore localCache) {
        this.db = FirebaseFirestore.getInstance();
        this.localCache = localCache;
    }

    /**
     * Tạo mới hoặc đồng bộ hồ sơ User khi đăng nhập/đăng ký.
     * Nếu tài khoản đã tồn tại trên Firestore, giữ nguyên displayName đã lưu trước đó.
     */
    public void syncUserOnAuth(String uid, String email, String fallbackName, String provider, UserCallback callback) {
        DocumentReference docRef = db.collection(COLLECTION_USERS).document(uid);

        docRef.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                // Nếu mất mạng, fallback về dữ liệu cache cục bộ
                User cached = localCache.findByEmail(email);
                callback.onComplete(cached, task.getException());
                return;
            }

            if (task.getResult() != null && task.getResult().exists()) {
                User existingUser = task.getResult().toObject(User.class);
                if (existingUser != null) {
                    if (existingUser.getDisplayName() == null || existingUser.getDisplayName().trim().isEmpty()) {
                        existingUser.setDisplayName(fallbackName);
                    }
                    existingUser.setUid(uid);
                    localCache.save(existingUser);
                    callback.onComplete(existingUser, null);
                    return;
                }
            }

            // Chưa có document trên Firestore -> Tạo mới
            User newUser = new User(uid, email, fallbackName, provider);
            docRef.set(newUser).addOnCompleteListener(saveTask -> {
                if (saveTask.isSuccessful()) {
                    localCache.save(newUser);
                    callback.onComplete(newUser, null);
                } else {
                    callback.onComplete(null, saveTask.getException());
                }
            });
        });
    }

    /**
     * Cập nhật tên hiển thị mới lên cả Firestore và bộ nhớ đệm cục bộ.
     */
    public void updateDisplayName(String uid, String email, String newName, UserCallback callback) {
        long now = System.currentTimeMillis();
        Map<String, Object> updates = new HashMap<>();
        updates.put("displayName", newName);
        updates.put("updatedAt", now);

        db.collection(COLLECTION_USERS).document(uid)
                .set(updates, SetOptions.merge())
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        User cached = localCache.findByEmail(email);
                        if (cached == null) {
                            cached = new User(uid, email, newName, "password");
                        } else {
                            cached.setDisplayName(newName);
                            cached.setUpdatedAt(now);
                        }
                        localCache.save(cached);
                        callback.onComplete(cached, null);
                    } else {
                        callback.onComplete(null, task.getException());
                    }
                });
    }
}