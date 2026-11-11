package com.example.notesapp.domain.note;

import com.example.notesapp.data.model.Note;

import java.util.List;

/**
 * Giao thức liên kết ghi chú với tài khoản đang đăng nhập.
 * Mọi thao tác đều nhận {@code ownerEmail} lấy từ
 * {@link com.example.notesapp.domain.auth.SessionProtocol#getEmail()} để bảo đảm
 * người dùng chỉ đọc/sửa ghi chú của chính mình.
 */
public interface NoteProtocol {

    enum Sort { UPDATED, TITLE }

    List<Note> getNotes(String ownerEmail, Sort sort);

    List<Note> search(String ownerEmail, String query, Sort sort);

    Note findById(String ownerEmail, String id);

    void upsert(Note note);

    void delete(String ownerEmail, String id);
}
