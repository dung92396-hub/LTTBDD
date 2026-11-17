package com.example.notesapp.data.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Note implements Serializable {

    private String id = UUID.randomUUID().toString();
    private String ownerEmail;
    private String title = "";
    private String content = "";
    private long createdAt = System.currentTimeMillis();
    private long updatedAt = createdAt;
    private boolean pinned = false;
    private boolean checklist = false;
    private String color = "#FFFFFF";
    private List<Attachment> attachments = new ArrayList<>();
    private long reminderTime=0;
    private List<String> tags = new ArrayList<>();

    public Note() {
    }

    public Note(String ownerEmail, String title, String content) {
        this.ownerEmail = ownerEmail;
        this.title = title;
        this.content = content;
    }

    public Note copy() {
        Note copy = new Note();
        copy.id = id;
        copy.ownerEmail = ownerEmail;
        copy.title = title;
        copy.content = content;
        copy.createdAt = createdAt;
        copy.updatedAt = updatedAt;
        copy.pinned = pinned;
        copy.checklist = checklist;
        copy.color = color;
        copy.attachments = new ArrayList<>(attachments);
        copy.reminderTime = reminderTime;
        copy.tags = new ArrayList<>(tags);
        return copy;
    }

    public void touch() {
        updatedAt = System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public void setOwnerEmail(String ownerEmail) {
        this.ownerEmail = ownerEmail;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public boolean isChecklist() {
        return checklist;
    }

    public void setChecklist(boolean checklist) {
        this.checklist = checklist;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public List<Attachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = attachments;
    }

    public long getReminderTime() {return reminderTime;}
    public void setReminderTime(long reminderTime) {this.reminderTime = reminderTime;}
    public List<String> getTags() {return tags;}
    public void setTags(List<String> tags) {this.tags = tags;}

}

