package com.example.notesapp.data.local.room;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.notesapp.data.model.Note;

import java.util.List;

/**
 * Truy vấn bảng ghi chú.
 */
@Dao
public interface NoteDao {

    @Query("SELECT * FROM notes WHERE LOWER(ownerEmail) = LOWER(:ownerEmail)")
    List<Note> getByOwner(String ownerEmail);

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    Note findById(String id);

    @Query("SELECT COUNT(*) FROM notes")
    int count();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(Note note);

    @Query("DELETE FROM notes WHERE id = :id AND LOWER(ownerEmail) = LOWER(:ownerEmail)")
    int deleteOwned(String id, String ownerEmail);
}
