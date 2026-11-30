package com.example.notesapp.ui.notes.widget;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.notesapp.R;
import com.example.notesapp.data.local.AttachmentStorage;
import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.util.FileUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AttachmentSection {

    private final Context context;
    private final LinearLayout listContainer;
    private final TextView emptyHint;
    private final List<Attachment> workingList = new ArrayList<>();
    private final ExecutorService importExecutor = Executors.newSingleThreadExecutor();

    private int textColor;

    public AttachmentSection(Context context, LinearLayout listContainer, TextView emptyHint) {
        this.context = context;
        this.listContainer = listContainer;
        this.emptyHint = emptyHint;
    }

    public void set(List<Attachment> attachments) {
        workingList.clear();
        workingList.addAll(attachments);
    }

    public void restore(Object saved) {
        workingList.clear();
        if (saved instanceof List) {
            for (Object item : (List<?>) saved) {
                if (item instanceof Attachment) {
                    workingList.add((Attachment) item);
                }
            }
        }
    }

    public ArrayList<Attachment> snapshot() {
        return new ArrayList<>(workingList);
    }

    public void add(Uri uri) {
        importExecutor.execute(() -> {
            try {
                Attachment attachment = AttachmentStorage.importFrom(context, uri);
                listContainer.post(() -> {
                    workingList.add(attachment);
                    render();
                });
            } catch (AttachmentStorage.ImportException e) {
                listContainer.post(() -> Toast.makeText(context, messageOf(e),
                        Toast.LENGTH_SHORT).show());
            }
        });
    }

    public void destroy() {
        importExecutor.shutdownNow();
    }

    private String messageOf(AttachmentStorage.ImportException error) {
        switch (error.getReason()) {
            case UNSUPPORTED:
                return context.getString(R.string.attachment_import_unsupported);
            case TOO_LARGE:
                return context.getString(R.string.attachment_import_too_large,
                        FileUtils.formatSize(context, AttachmentStorage.MAX_SIZE_BYTES));
            default:
                return context.getString(R.string.attachment_import_failed);
        }
    }

    public void render(int textColor) {
        this.textColor = textColor;
        render();
    }

    private void render() {
        listContainer.removeAllViews();
        emptyHint.setVisibility(workingList.isEmpty() ? View.VISIBLE : View.GONE);
        for (Attachment attachment : workingList) {
            listContainer.addView(createItem(attachment));
        }
    }

    private TextView createItem(Attachment attachment) {
        TextView item = new TextView(context);
        item.setText(labelOf(attachment));
        item.setTextColor(textColor);
        item.setTextSize(14f);
        item.setPadding(0, 14, 0, 14);
        item.setOnClickListener(v -> open(attachment));
        return item;
    }

    private String labelOf(Attachment attachment) {
        String name = attachment.getName() == null
                ? context.getString(R.string.attachment_default)
                : attachment.getName();
        String size = FileUtils.formatSize(context, attachment.getSize());
        return size.isEmpty() ? name : name + " • " + size;
    }

    private void open(Attachment attachment) {
        Uri contentUri = AttachmentStorage.uriOf(context, attachment);
        if (contentUri == null) {
            Toast.makeText(context, R.string.attachment_missing, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(contentUri, AttachmentStorage.openMime(attachment));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.toast_demo_feature, Toast.LENGTH_SHORT).show();
        }
    }
}
