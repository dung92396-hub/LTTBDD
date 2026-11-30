package com.example.notesapp.data.local;

import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.data.model.Note;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Chuyển đổi giữa {@link Note} và JSON khi lưu/đọc kho ghi chú.
 */
final class NoteJson {

    private NoteJson() {
    }

    /**
     * Đọc danh sách ghi chú từ chuỗi JSON đã lưu; trả về {@code null} nếu hỏng.
     */
    static List<Note> parseList(String raw) {
        try {
            JSONArray array = new JSONArray(raw);
            List<Note> notes = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                notes.add(readNote(array.getJSONObject(i)));
            }
            return notes;
        } catch (JSONException ignored) {
            return null;
        }
    }

    /**
     * Chuyển toàn bộ danh sách ghi chú thành chuỗi JSON để lưu.
     */
    static String serializeList(List<Note> notes) {
        JSONArray array = new JSONArray();
        for (Note note : notes) {
            array.put(writeNote(note));
        }
        return array.toString();
    }

    private static Note readNote(JSONObject o) throws JSONException {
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
        note.setAttachments(readAttachments(o.optJSONArray("attachments")));
        note.setTags(readTags(o.optJSONArray("tags")));
        return note;
    }
    private static List<String> readTags(JSONArray array) {
        List<String> list = new ArrayList<>();
        if (array == null) {
            return list;
        }
        for (int i = 0; i < array.length(); i++){
            list.add(array.optString(i));
        }
        return list;
    }
    private static JSONArray writeTags(List<String> tags){
        JSONArray array = new JSONArray();
        if (tags == null){
            return array;
        }
        for (String tag : tags){
            array.put(tag);
        }
        return array;
    }

    private static List<Attachment> readAttachments(JSONArray array) {
        List<Attachment> list = new ArrayList<>();
        if (array == null) {
            return list;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject a = array.optJSONObject(i);
            if (a == null) {
                continue;
            }
            Attachment attachment = new Attachment();
            attachment.setId(a.optString("id"));
            attachment.setUri(a.optString("uri"));
            attachment.setName(a.optString("name"));
            attachment.setMimeType(a.optString("mimeType"));
            attachment.setSize(a.optLong("size"));
            attachment.setLocalPath(a.optString("localPath"));
            list.add(attachment);
        }
        return list;
    }

    private static JSONObject writeNote(Note note) {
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
            o.put("attachments", writeAttachments(note));
            o.put("tags", writeTags(note.getTags()));

        } catch (JSONException ignored) {
            // Không xảy ra với các khóa cố định.
        }
        return o;
    }

    private static JSONArray writeAttachments(Note note) throws JSONException {
        JSONArray attachments = new JSONArray();
        if (note.getAttachments() == null) {
            return attachments;
        }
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
        return attachments;
    }
}
