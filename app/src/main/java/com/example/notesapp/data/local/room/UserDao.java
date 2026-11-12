package com.example.notesapp.data.local.room;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.notesapp.data.model.User;

/**
 * Truy vấn bảng tài khoản.
 */
@Dao
public interface UserDao {

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    User findByEmail(String email);

    @Query("SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(:email)")
    int countByEmail(String email);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(User user);
}
