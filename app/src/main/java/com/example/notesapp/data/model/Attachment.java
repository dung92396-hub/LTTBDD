package com.example.notesapp.data.model;

import java.io.Serializable;
import java.util.Locale;
import java.util.UUID;

public class Attachment implements Serializable {

    public static final String MIME_PDF = "application/pdf";
    public static final String MIME_DOC = "application/msword";
    public static final String MIME_DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    public enum Kind { IMAGE, PDF, WORD, OTHER }

    private String id = UUID.randomUUID().toString();
    private String uri;
    private String name;
    private String mimeType;
    private long size;
    private String localPath;

    public Attachment() {
    }

    public Attachment(String uri, String name, String mimeType, long size) {
        this.uri = uri;
        this.name = name;
        this.mimeType = mimeType;
        this.size = size;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMimeType() {
        return mimeType;
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public String getLocalPath() {
        return localPath;
    }

    public void setLocalPath(String localPath) {
        this.localPath = localPath;
    }

    public Kind getKind() {
        return kindOf(mimeType, name);
    }

    /**
     * Phân loại tệp theo MIME, dùng tên tệp làm phương án dự phòng.
     */
    public static Kind kindOf(String mime, String name) {
        String type = mime == null ? "" : mime.toLowerCase(Locale.ROOT);
        if (type.startsWith("image/")) {
            return Kind.IMAGE;
        }
        if (MIME_PDF.equals(type)) {
            return Kind.PDF;
        }
        if (MIME_DOC.equals(type) || MIME_DOCX.equals(type)) {
            return Kind.WORD;
        }
        String fileName = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (fileName.endsWith(".pdf")) {
            return Kind.PDF;
        }
        if (fileName.endsWith(".doc") || fileName.endsWith(".docx")) {
            return Kind.WORD;
        }
        return Kind.OTHER;
    }
}
