package com.example.notesapp.data.local;

import android.content.Context;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import androidx.core.content.FileProvider;

import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.util.FileUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Kho tệp đính kèm trong bộ nhớ riêng của app ({@code filesDir/attachments}).
 * <p>
 * Tệp người dùng chọn được <b>sao chép</b> vào đây (không giữ URI của trình chọn tệp) nên
 * vẫn đọc được khi tệp gốc bị xóa/di chuyển. Việc sao chép có thể chậm với tệp lớn, vì vậy
 * {@link #importFrom} phải được gọi ở luồng nền.
 */
public final class AttachmentStorage {

    /** Dung lượng tối đa mỗi tệp đính kèm. */
    public static final long MAX_SIZE_BYTES = 25L * 1024 * 1024;

    /** Các loại tệp trình chọn cho phép: ảnh, PDF, Word. */
    public static final String[] PICKER_MIME_TYPES = {
            "image/*",
            Attachment.MIME_PDF,
            Attachment.MIME_DOC,
            Attachment.MIME_DOCX
    };

    private static final String DIR = "attachments";
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final long ORPHAN_MIN_AGE_MS = 24L * 60 * 60 * 1000;

    private AttachmentStorage() {
    }

    public static final class ImportException extends Exception {

        public enum Reason { UNSUPPORTED, TOO_LARGE, FAILED }

        private final Reason reason;

        ImportException(Reason reason, Throwable cause) {
            super(reason.name(), cause);
            this.reason = reason;
        }

        public Reason getReason() {
            return reason;
        }
    }

    /**
     * Sao chép tệp từ {@code source} vào kho riêng và trả về {@link Attachment} tương ứng.
     * Gọi ở luồng nền.
     */
    public static Attachment importFrom(Context context, Uri source) throws ImportException {
        Context app = context.getApplicationContext();
        String name = FileUtils.getDisplayName(app, source);
        String mime = resolveMime(app, source, name);

        if (Attachment.kindOf(mime, name) == Attachment.Kind.OTHER) {
            throw new ImportException(ImportException.Reason.UNSUPPORTED, null);
        }
        if (FileUtils.getSize(app, source) > MAX_SIZE_BYTES) {
            throw new ImportException(ImportException.Reason.TOO_LARGE, null);
        }

        File dir = new File(app.getFilesDir(), DIR);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new ImportException(ImportException.Reason.FAILED, null);
        }
        File target = new File(dir, UUID.randomUUID() + "_" + safeFileName(name));

        long total;
        try (InputStream in = app.getContentResolver().openInputStream(source)) {
            if (in == null) {
                throw new IOException("Không mở được tệp nguồn");
            }
            total = copy(in, target);
        } catch (ImportException e) {
            target.delete();
            throw e;
        } catch (IOException | SecurityException | IllegalStateException e) {
            target.delete();
            throw new ImportException(ImportException.Reason.FAILED, e);
        }

        Attachment attachment = new Attachment();
        attachment.setName(name);
        attachment.setMimeType(mime);
        attachment.setSize(total);
        attachment.setLocalPath(DIR + "/" + target.getName());
        try {
            attachment.setUri(providerUri(app, target).toString());
        } catch (RuntimeException e) {
            // Nếu cấu hình FileProvider sai, không để lại bản sao mồ côi sau lần import lỗi.
            target.delete();
            throw new ImportException(ImportException.Reason.FAILED, e);
        }
        return attachment;
    }

    private static long copy(InputStream in, File target) throws IOException, ImportException {
        long total = 0;
        byte[] buffer = new byte[BUFFER_SIZE];
        try (OutputStream out = new FileOutputStream(target)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_SIZE_BYTES) {
                    // Nhà cung cấp không báo trước kích thước: dừng ngay khi vượt giới hạn.
                    throw new ImportException(ImportException.Reason.TOO_LARGE, null);
                }
                out.write(buffer, 0, read);
            }
        }
        return total;
    }

    /**
     * URI để hiển thị/mở tệp; {@code null} nếu bản sao trong bộ nhớ app đã mất.
     * Tệp đính kèm cũ (chưa có bản sao) dùng lại URI đã lưu.
     */
    public static Uri uriOf(Context context, Attachment attachment) {
        File file = fileOf(context, attachment);
        if (file != null) {
            return file.isFile() ? providerUri(context.getApplicationContext(), file) : null;
        }
        String legacy = attachment.getUri();
        return legacy == null || legacy.isEmpty() ? null : Uri.parse(legacy);
    }

    /** MIME dùng khi mở tệp bằng ứng dụng khác. */
    public static String openMime(Attachment attachment) {
        String mime = attachment.getMimeType();
        if (mime != null && !mime.isEmpty() && !"application/octet-stream".equals(mime)) {
            return mime;
        }
        String name = attachment.getName() == null
                ? "" : attachment.getName().toLowerCase(Locale.ROOT);
        if (name.endsWith(".doc")) {
            return Attachment.MIME_DOC;
        }
        if (name.endsWith(".docx")) {
            return Attachment.MIME_DOCX;
        }
        switch (attachment.getKind()) {
            case IMAGE:
                return "image/*";
            case PDF:
                return Attachment.MIME_PDF;
            case WORD:
                return Attachment.MIME_DOCX;
            default:
                return "*/*";
        }
    }

    public static void delete(Context context, Attachment attachment) {
        File file = fileOf(context, attachment);
        if (file != null) {
            file.delete();
        }
    }

    public static void deleteAll(Context context, Collection<Attachment> attachments) {
        if (attachments == null) {
            return;
        }
        for (Attachment attachment : attachments) {
            delete(context, attachment);
        }
    }

    /**
     * Xóa tệp trong kho không còn ghi chú nào tham chiếu (do app bị tắt giữa chừng khi
     * soạn). Chỉ xóa tệp cũ hơn 24 giờ để không đụng tới tệp của một trình soạn thảo
     * đang được khôi phục sau khi tiến trình bị hệ thống thu hồi.
     */
    public static void purgeOrphans(Context context, Set<String> referencedPaths) {
        File[] files = new File(context.getApplicationContext().getFilesDir(), DIR).listFiles();
        if (files == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (File file : files) {
            boolean referenced = referencedPaths.contains(DIR + "/" + file.getName());
            if (!referenced && now - file.lastModified() > ORPHAN_MIN_AGE_MS) {
                file.delete();
            }
        }
    }

    private static File fileOf(Context context, Attachment attachment) {
        String path = attachment.getLocalPath();
        if (path == null || path.isEmpty()) {
            return null;
        }
        File root = context.getApplicationContext().getFilesDir();
        File file = new File(root, path);
        try {
            // Chặn đường dẫn thoát khỏi filesDir (dữ liệu JSON bị sửa).
            if (!file.getCanonicalPath().startsWith(root.getCanonicalPath() + File.separator)) {
                return null;
            }
        } catch (IOException e) {
            return null;
        }
        return file;
    }

    private static Uri providerUri(Context app, File file) {
        return FileProvider.getUriForFile(app, app.getPackageName() + ".fileprovider", file);
    }

    private static String resolveMime(Context context, Uri uri, String name) {
        String type = context.getContentResolver().getType(uri);
        if (type != null && !type.isEmpty() && !"application/octet-stream".equals(type)) {
            return type;
        }
        String extension = extensionOf(name);
        String fromExtension = extension.isEmpty() ? null
                : MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
        return fromExtension != null ? fromExtension : type;
    }

    private static String extensionOf(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Tên tệp an toàn để lưu đĩa (tên hiển thị gốc vẫn giữ trong {@link Attachment#getName()}). */
    private static String safeFileName(String name) {
        String base = name == null || name.isEmpty() ? "file" : name;
        base = base.replaceAll("[^A-Za-z0-9._-]", "_");
        if (base.length() > 80) {
            String ext = extensionOf(base);
            String head = base.substring(0, 60);
            base = ext.isEmpty() || ext.length() > 10 ? head : head + "." + ext;
        }
        return base;
    }
}
