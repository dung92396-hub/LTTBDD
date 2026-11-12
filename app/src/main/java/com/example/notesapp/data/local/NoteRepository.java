package com.example.notesapp.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.notesapp.data.local.room.AppDatabase;
import com.example.notesapp.data.local.room.NoteDao;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.domain.note.NoteProtocol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Kho ghi chú cục bộ dùng Room, có migrate dữ liệu JSON cũ từ SharedPreferences.
 * Ghi chú được gắn với tài khoản qua ownerEmail => dữ liệu liên kết trực tiếp
 * với phiên đăng nhập do {@link com.example.notesapp.domain.auth.SessionProtocol} quản lý.
 */
public class NoteRepository implements NoteProtocol {

    private static final String PREFS = "notes_store";
    private static final String KEY_NOTES = "notes";
    private static final String KEY_ROOM_MIGRATED = "room_migrated";
    private static final String KEY_ROOM_INITIALIZED = "room_initialized";

    private static NoteRepository instance;

    private final SharedPreferences prefs;
    private final NoteDao noteDao;

    private NoteRepository(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        noteDao = AppDatabase.get(app).noteDao();
        migrateLegacyNotes();
        if (!prefs.getBoolean(KEY_ROOM_INITIALIZED, false)) {
            if (noteDao.count() == 0) {
                seedDemoNotes();
            }
            prefs.edit().putBoolean(KEY_ROOM_INITIALIZED, true).apply();
        }
    }

    public static synchronized NoteRepository get(Context context) {
        if (instance == null) {
            instance = new NoteRepository(context.getApplicationContext());
        }
        return instance;
    }

    private void seedDemoNotes() {
        Note welcome = new Note(UserStore.DEMO_EMAIL, "Chào mừng đến Sổ Tay Nâu",
                "Đây là ghi chú mẫu.\n\n"
                        + "• Nhấn + để tạo ghi chú mới\n"
                        + "• Nhấn biểu tượng đính kèm để thêm tập\n"
                        + "• Vào Cài đặt để đổi giao diện");
        welcome.setPinned(true);
        welcome.setColor("#FFFBF5");
        noteDao.upsert(welcome);

        Note ideas = new Note(UserStore.DEMO_EMAIL, "Ý tưởng",
                "1. Đồng bộ đám mây\n"
                        + "2. Nhắc nhở theo thời gian\n"
                        + "3. Chia sẻ ghi chú");
        ideas.setColor("#F7E9C9");
        noteDao.upsert(ideas);
    }

    /**
     * Chuyển kho ghi chú từ SharedPreferences + JSON sang Room (chỉ một lần).
     */
    private void migrateLegacyNotes() {
        if (prefs.getBoolean(KEY_ROOM_MIGRATED, false)) {
            return;
        }
        String raw = prefs.getString(KEY_NOTES, null);
        if (raw != null) {
            List<Note> stored = NoteJson.parseList(raw);
            if (stored != null) {
                for (Note note : stored) {
                    noteDao.upsert(note);
                }
            }
        }
        prefs.edit().putBoolean(KEY_ROOM_MIGRATED, true).apply();
    }

    @Override
    public List<Note> getNotes(String ownerEmail, Sort sort) {
        List<Note> owned = noteDao.getByOwner(ownerEmail);
        sortNotes(owned, sort);
        return owned;
    }

    @Override
    public List<Note> search(String ownerEmail, String query, Sort sort) {
        List<Note> all = getNotes(ownerEmail, sort);
        if (query == null || query.trim().isEmpty()) {
            return all;
        }
        String keyword = query.trim().toLowerCase(Locale.ROOT);
        List<Note> matched = new ArrayList<>();
        for (Note note : all) {
            if (matchesKeyword(note, keyword)) {
                matched.add(note);
            }
        }
        return matched;
    }

    private boolean matchesKeyword(Note note, String keyword) {
        String title = note.getTitle() == null ? "" : note.getTitle().toLowerCase(Locale.ROOT);
        String content = note.getContent() == null ? "" : note.getContent().toLowerCase(Locale.ROOT);
        return title.contains(keyword) || content.contains(keyword);
    }

    private void sortNotes(List<Note> list, Sort sort) {
        Comparator<Note> byOrder;
        if (sort == Sort.TITLE) {
            byOrder = Comparator.comparing(n -> n.getTitle() == null
                    ? "" : n.getTitle().toLowerCase(Locale.ROOT));
        } else {
            byOrder = (a, b) -> Long.compare(b.getUpdatedAt(), a.getUpdatedAt());
        }
        Comparator<Note> pinnedFirst = (a, b) -> Boolean.compare(b.isPinned(), a.isPinned());
        Collections.sort(list, pinnedFirst.thenComparing(byOrder));
    }

    @Override
    public Note findById(String ownerEmail, String id) {
        Note note = id == null ? null : noteDao.findById(id);
        return isOwnedBy(note, ownerEmail) ? note : null;
    }

    @Override
    public void upsert(Note note) {
        note.touch();
        noteDao.upsert(note);
    }

    @Override
    public void delete(String ownerEmail, String id) {
        if (id == null || ownerEmail == null) {
            return;
        }
        noteDao.deleteOwned(id, ownerEmail);
    }

    private boolean isOwnedBy(Note note, String ownerEmail) {
        return note != null
                && ownerEmail != null
                && ownerEmail.equalsIgnoreCase(note.getOwnerEmail());
    }
}
