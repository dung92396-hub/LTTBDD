package com.example.notesapp.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.notesapp.data.model.Note;
import com.example.notesapp.domain.note.NoteProtocol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Kho ghi chú cục bộ, lưu bằng SharedPreferences + JSON (xem {@link NoteJson}).
 * Ghi chú được gắn với tài khoản qua ownerEmail => dữ liệu liên kết trực tiếp
 * với phiên đăng nhập do {@link com.example.notesapp.domain.auth.SessionProtocol} quản lý.
 */
public class NoteRepository implements NoteProtocol {

    private static final String PREFS = "notes_store";
    private static final String KEY_NOTES = "notes";

    private static NoteRepository instance;

    private final SharedPreferences prefs;
    private final Map<String, Note> notes = new LinkedHashMap<>();

    private NoteRepository(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!load()) {
            seedDemoNotes();
            persist();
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
        notes.put(welcome.getId(), welcome);

        Note ideas = new Note(UserStore.DEMO_EMAIL, "Ý tưởng",
                "1. Đồng bộ đám mây\n"
                        + "2. Nhắc nhở theo thời gian\n"
                        + "3. Chia sẻ ghi chú");
        ideas.setColor("#F7E9C9");
        notes.put(ideas.getId(), ideas);
    }

    private boolean load() {
        String raw = prefs.getString(KEY_NOTES, null);
        if (raw == null) {
            return false;
        }
        List<Note> stored = NoteJson.parseList(raw);
        if (stored == null) {
            return false;
        }
        for (Note note : stored) {
            notes.put(note.getId(), note);
        }
        return true;
    }

    private void persist() {
        prefs.edit()
                .putString(KEY_NOTES, NoteJson.serializeList(new ArrayList<>(notes.values())))
                .apply();
    }

    @Override
    public List<Note> getNotes(String ownerEmail, Sort sort) {
        List<Note> owned = new ArrayList<>();
        for (Note note : notes.values()) {
            if (ownerEmail != null && ownerEmail.equalsIgnoreCase(note.getOwnerEmail())) {
                owned.add(note);
            }
        }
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
        Note note = id == null ? null : notes.get(id);
        return isOwnedBy(note, ownerEmail) ? note : null;
    }

    @Override
    public void upsert(Note note) {
        note.touch();
        notes.put(note.getId(), note);
        persist();
    }

    @Override
    public void delete(String ownerEmail, String id) {
        Note note = id == null ? null : notes.get(id);
        if (!isOwnedBy(note, ownerEmail)) {
            return;
        }
        notes.remove(id);
        persist();
    }

    private boolean isOwnedBy(Note note, String ownerEmail) {
        return note != null
                && ownerEmail != null
                && ownerEmail.equalsIgnoreCase(note.getOwnerEmail());
    }
}
