package com.example.notesapp.data.local.room;

import androidx.room.TypeConverter;

import com.example.notesapp.data.model.Attachment;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Chuyển đổi danh sách tệp đính kèm sang JSON để Room lưu trong một cột.
 */
public final class Converters {

    private Converters() {
    }

    @TypeConverter
    public static String fromAttachmentList(List<Attachment> attachments) {
        JSONArray array = new JSONArray();
        if (attachments == null) {
            return array.toString();
        }
        for (Attachment attachment : attachments) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", attachment.getId());
                o.put("uri", attachment.getUri());
                o.put("name", attachment.getName());
                o.put("mimeType", attachment.getMimeType());
                o.put("size", attachment.getSize());
                o.put("localPath", attachment.getLocalPath());
            } catch (JSONException ignored) {
                // Không xảy ra với các khóa cố định.
            }
            array.put(o);
        }
        return array.toString();
    }

    @TypeConverter
    public static List<Attachment> toAttachmentList(String raw) {
        List<Attachment> list = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return list;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Attachment attachment = new Attachment();
                attachment.setId(o.optString("id"));
                attachment.setUri(o.optString("uri"));
                attachment.setName(o.optString("name"));
                attachment.setMimeType(o.optString("mimeType"));
                attachment.setSize(o.optLong("size"));
                attachment.setLocalPath(o.optString("localPath"));
                list.add(attachment);
            }
        } catch (JSONException ignored) {
            return new ArrayList<>();
        }
        return list;
    }
}
