package com.example.notesapp.util;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.format.Formatter;

public final class FileUtils {

    private FileUtils() {
    }

    public static String getDisplayName(Context context, Uri uri) {
        String name = null;
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    name = cursor.getString(index);
                }
            }
        } catch (Exception ignored) {
            // Trả về fallback bên dưới.
        }
        return name != null ? name : uri.getLastPathSegment();
    }

    public static long getSize(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0 && !cursor.isNull(index)) {
                    return cursor.getLong(index);
                }
            }
        } catch (Exception ignored) {
            // Không xác định được kích thước.
        }
        return 0;
    }

    public static String formatSize(Context context, long size) {
        if (size <= 0) {
            return "";
        }
        return Formatter.formatShortFileSize(context, size);
    }
}
