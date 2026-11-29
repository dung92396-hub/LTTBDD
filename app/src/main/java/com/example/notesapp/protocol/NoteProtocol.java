package com.example.notesapp.protocol;

import com.example.notesapp.data.model.Note;

import java.util.List;

/**
 * Giao thức liên kết ghi chú với tài khoản đang đăng nhập.
 * Mọi ghi chú được lọc theo ownerEmail lấy từ {@link SessionProtocol#getEmail()}.
 */
public interface NoteProtocol {

    enum Sort { UPDATED, TITLE }

    List<Note> getNotes(String ownerEmail, Sort sort);

    List<Note> search(String ownerEmail, String query, Sort sort);

    Note findById(String id);

    void upsert(Note note);

    void delete(String id);
}
