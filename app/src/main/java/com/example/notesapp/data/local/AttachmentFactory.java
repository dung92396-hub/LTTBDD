package com.example.notesapp.data.local;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.util.FileUtils;

/**
 * Tạo {@link Attachment} từ {@link Uri} do người dùng chọn và xin quyền đọc lâu dài.
 * Toàn bộ phần đọc metadata tệp nằm ở đây, UI chỉ cần hiển thị kết quả.
 */
public final class AttachmentFactory {

    private AttachmentFactory() {
    }

    public static Attachment fromUri(Context context, Uri uri) {
        takePersistablePermission(context, uri);
        return new Attachment(
                uri.toString(),
                FileUtils.getDisplayName(context, uri),
                context.getContentResolver().getType(uri),
                FileUtils.getSize(context, uri));
    }

    private static void takePersistablePermission(Context context, Uri uri) {
        try {
            context.getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Một số nhà cung cấp không cấp quyền lâu dài.
        }
    }
}
