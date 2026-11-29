package com.example.notesapp.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.protocol.NoteProtocol;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Kho ghi chú cục bộ, lưu bằng SharedPreferences + JSON.
 * Ghi chú được gắn với tài khoản qua ownerEmail => dữ liệu liên kết trực tiếp
 * với phiên đăng nhập do {@link com.example.notesapp.protocol.SessionProtocol} quản lý.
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

    @Override
    public List<Note> getNotes(String ownerEmail, Sort sort) {
        List<Note> result = new ArrayList<>();
        for (Note note : notes.values()) {
            if (ownerEmail != null && ownerEmail.equalsIgnoreCase(note.getOwnerEmail())) {
                result.add(note);
            }
        }
        Comparator<Note> comparator;
        if (sort == Sort.TITLE) {
            comparator = Comparator.comparing(n -> n.getTitle() == null
                    ? "" : n.getTitle().toLowerCase(Locale.ROOT));
        } else {
            comparator = (a, b) -> Long.compare(b.getUpdatedAt(), a.getUpdatedAt());
        }
        Comparator<Note> pinnedFirst = (a, b) -> Boolean.compare(b.isPinned(), a.isPinned());
        Collections.sort(result, pinnedFirst.thenComparing(comparator));
        return result;
    }

    @Override
    public List<Note> search(String ownerEmail, String query, Sort sort) {
        List<Note> all = getNotes(ownerEmail, sort);
        if (query == null || query.trim().isEmpty()) {
            return all;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Note> filtered = new ArrayList<>();
        for (Note note : all) {
            String title = note.getTitle() == null ? "" : note.getTitle().toLowerCase(Locale.ROOT);
            String content = note.getContent() == null ? "" : note.getContent().toLowerCase(Locale.ROOT);
            if (title.contains(q) || content.contains(q)) {
                filtered.add(note);
            }
        }
        return filtered;
    }

    @Override
    public Note findById(String id) {
        return id == null ? null : notes.get(id);
    }

    @Override
    public void upsert(Note note) {
        note.touch();
        notes.put(note.getId(), note);
        persist();
    }

    @Override
    public void delete(String id) {
        notes.remove(id);
        persist();
    }

    private boolean load() {
        String raw = prefs.getString(KEY_NOTES, null);
        if (raw == null) {
            return false;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                Note note = readNote(array.getJSONObject(i));
                notes.put(note.getId(), note);
            }
            return true;
        } catch (JSONException ignored) {
            return false;
        }
    }

    private Note readNote(JSONObject o) throws JSONException {
        Note note = new Note();
        note.setId(o.getString("id"));
        note.setOwnerEmail(o.optString("ownerEmail"));
        note.setTitle(o.optString("title"));
        note.setContent(o.optString("content"));
        note.setCreatedAt(o.optLong("createdAt", note.getCreatedAt()));
        note.setUpdatedAt(o.optLong("updatedAt", note.getCreatedAt()));
        note.setPinned(o.optBoolean("pinned"));
        note.setChecklist(o.optBoolean("checklist"));
        note.setColor(o.optString("color", "#FFFBF5"));
        note.setReminderTime(o.optLong("reminderTime", 0));

        JSONArray attachments = o.optJSONArray("attachments");
        List<Attachment> list = new ArrayList<>();
        if (attachments != null) {
            for (int j = 0; j < attachments.length(); j++) {
                JSONObject a = attachments.getJSONObject(j);
                Attachment attachment = new Attachment();
                attachment.setId(a.optString("id"));
                attachment.setUri(a.optString("uri"));
                attachment.setName(a.optString("name"));
                attachment.setMimeType(a.optString("mimeType"));
                attachment.setSize(a.optLong("size"));
                attachment.setLocalPath(a.optString("localPath"));
                list.add(attachment);
            }
        }
        note.setAttachments(list);
        return note;
    }

    private void persist() {
        JSONArray array = new JSONArray();
        for (Note note : notes.values()) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", note.getId());
                o.put("ownerEmail", note.getOwnerEmail());
                o.put("title", note.getTitle());
                o.put("content", note.getContent());
                o.put("createdAt", note.getCreatedAt());
                o.put("updatedAt", note.getUpdatedAt());
                o.put("pinned", note.isPinned());
                o.put("checklist", note.isChecklist());
                o.put("color", note.getColor());
                o.put("reminderTime", note.getReminderTime());

                JSONArray attachments = new JSONArray();
                if (note.getAttachments() != null) {
                    for (Attachment attachment : note.getAttachments()) {
                        JSONObject a = new JSONObject();
                        a.put("id", attachment.getId());
                        a.put("uri", attachment.getUri());
                        a.put("name", attachment.getName());
                        a.put("mimeType", attachment.getMimeType());
                        a.put("size", attachment.getSize());
                        a.put("localPath", attachment.getLocalPath());
                        attachments.put(a);
                    }
                }
                o.put("attachments", attachments);
            } catch (JSONException ignored) {
                // Không xảy ra với các khóa cố định.
            }
            array.put(o);
        }
        prefs.edit().putString(KEY_NOTES, array.toString()).apply();
    }
}
