package com.example.notesapp.data.model;

import java.io.Serializable;

public class User implements Serializable {

    private String uid;
    private String email;
    private String displayName;
    private String authProvider;
    private long createdAt;
    private long updatedAt;

    public User() {
        // Constructor rỗng bắt buộc cho Cloud Firestore
    }

    public User(String email, String displayName, String unusedPassword) {
        this.email = email;
        this.displayName = displayName;
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
    }

    public User(String uid, String email, String displayName, String authProvider) {
        this.uid = uid;
        this.email = email;
        this.displayName = displayName;
        this.authProvider = authProvider;
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getAuthProvider() { return authProvider; }
    public void setAuthProvider(String authProvider) { this.authProvider = authProvider; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}