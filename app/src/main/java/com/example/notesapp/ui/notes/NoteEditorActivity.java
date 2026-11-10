package com.example.notesapp.ui.notes;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.NoteRepository;
import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.protocol.NoteProtocol;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.ui.auth.LoginActivity;
import com.example.notesapp.util.FileUtils;
import com.example.notesapp.util.NotePalette;
import com.example.notesapp.util.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class NoteEditorActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID = "extra_note_id";

    private static final String STATE_TITLE = "state_title";
    private static final String STATE_CONTENT = "state_content";
    private static final String STATE_COLOR = "state_color";
    private static final String STATE_PINNED = "state_pinned";
    private static final String STATE_ATTACHMENTS = "state_attachments";

    private static final String[] NOTE_COLORS = NotePalette.COLORS;

    private NoteProtocol repository;
    private SessionProtocol session;
    private Note note;
    private boolean isNew;
    private int colorIndex;
    private int backgroundColor = Color.WHITE;
    private String originalColor;
    private boolean originalPinned;

    private MaterialToolbar toolbar;
    private MaterialCardView editorContainer;
    private EditText etTitle;
    private EditText etContent;
    private LinearLayout llAttachments;
    private TextView tvNoAttachments;

    private final List<Attachment> workingAttachments = new ArrayList<>();

    private final ActivityResultLauncher<String[]> filePicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    addAttachment(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = AuthManager.get(this).session();
        if (!session.isLoggedIn()) {
            goToLogin();
            return;
        }
        repository = NoteRepository.get(this);

        String noteId = getIntent().getStringExtra(EXTRA_NOTE_ID);
        if (noteId != null) {
            Note stored = repository.findById(noteId);
            if (stored == null || !isOwnedBySession(stored)) {
                Toast.makeText(this, R.string.toast_note_not_found, Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            note = stored.copy();
        }
        isNew = note == null;
        if (isNew) {
            note = new Note(session.getEmail(), "", "");
        }
        if (NotePalette.indexOf(note.getColor()) < 0) {
            note.setColor(NOTE_COLORS[0]);
        }
        workingAttachments.addAll(note.getAttachments());
        colorIndex = indexOfColor(note.getColor());
        originalColor = note.getColor();
        originalPinned = note.isPinned();

        setContentView(R.layout.activity_note_editor);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        ThemeManager.applyAccent(this, toolbar);
        toolbar.setTitle(isNew ? R.string.note_new_title : R.string.note_edit_title);
        toolbar.setNavigationOnClickListener(v -> attemptClose());

        editorContainer = findViewById(R.id.editor_container);
        etTitle = findViewById(R.id.et_title);
        etContent = findViewById(R.id.et_content);
        llAttachments = findViewById(R.id.ll_attachments);
        tvNoAttachments = findViewById(R.id.tv_no_attachments);

        etTitle.setText(note.getTitle());
        etContent.setText(note.getContent());

        applyNoteColor();

        if (savedInstanceState != null) {
            restoreWorkingState(savedInstanceState);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptClose();
            }
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TITLE, etTitle.getText().toString());
        outState.putString(STATE_CONTENT, etContent.getText().toString());
        outState.putString(STATE_COLOR, note.getColor());
        outState.putBoolean(STATE_PINNED, note.isPinned());
        outState.putSerializable(STATE_ATTACHMENTS, new ArrayList<>(workingAttachments));
    }

    private void restoreWorkingState(Bundle state) {
        String title = state.getString(STATE_TITLE, note.getTitle());
        String content = state.getString(STATE_CONTENT, note.getContent());
        etTitle.setText(title);
        etContent.setText(content);

        String color = state.getString(STATE_COLOR, note.getColor());
        if (color != null) {
            note.setColor(color);
            colorIndex = indexOfColor(color);
        }
        note.setPinned(state.getBoolean(STATE_PINNED, note.isPinned()));

        Object restored = state.getSerializable(STATE_ATTACHMENTS);
        if (restored instanceof List) {
            workingAttachments.clear();
            for (Object item : (List<?>) restored) {
                if (item instanceof Attachment) {
                    workingAttachments.add((Attachment) item);
                }
            }
        }
        applyNoteColor();
        invalidateOptionsMenu();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_note_editor, menu);
        MenuItem save = menu.findItem(R.id.action_save);
        if (save != null && save.getActionView() != null) {
            save.getActionView().setOnClickListener(v -> saveNote());
        }
        MenuItem pin = menu.findItem(R.id.action_pin);
        if (pin != null) {
            pin.setTitle(note != null && note.isPinned() ? R.string.unpin : R.string.pin);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_save) {
            saveNote();
            return true;
        }
        if (id == R.id.action_pin) {
            note.setPinned(!note.isPinned());
            invalidateOptionsMenu();
            return true;
        }
        if (id == R.id.action_attach) {
            filePicker.launch(new String[]{"*/*"});
            return true;
        }
        if (id == R.id.action_checklist) {
            note.setChecklist(!note.isChecklist());
            Toast.makeText(this, R.string.toast_demo_feature, Toast.LENGTH_SHORT).show();
            return true;
        }
        if (id == R.id.action_color) {
            cycleColor();
            return true;
        }
        if (id == R.id.action_delete) {
            confirmDelete();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void saveNote() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString();

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(content)) {
            Toast.makeText(this, R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        note.setOwnerEmail(session.getEmail());
        note.setTitle(title);
        note.setContent(content);
        note.setAttachments(new ArrayList<>(workingAttachments));
        repository.upsert(note);

        Toast.makeText(this, R.string.toast_note_saved, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    if (!isNew && isOwnedBySession(note)) {
                        repository.delete(note.getId());
                    }
                    Toast.makeText(this, R.string.toast_note_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void attemptClose() {
        if (hasUnsavedChanges()) {
            new AlertDialog.Builder(this)
                    .setMessage(R.string.discard_note_confirm)
                    .setPositiveButton(R.string.save, (dialog, which) -> saveNote())
                    .setNeutralButton(R.string.discard, (dialog, which) -> finish())
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        } else {
            finish();
        }
    }

    private boolean hasUnsavedChanges() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString();
        return !title.equals(note.getTitle())
                || !content.equals(note.getContent())
                || workingAttachments.size() != note.getAttachments().size()
                || !note.getColor().equals(originalColor)
                || note.isPinned() != originalPinned;
    }

    private void cycleColor() {
        colorIndex = (colorIndex + 1) % NOTE_COLORS.length;
        note.setColor(NOTE_COLORS[colorIndex]);
        applyNoteColor();
        Toast.makeText(this, R.string.toast_color_changed, Toast.LENGTH_SHORT).show();
    }

    private void applyNoteColor() {
        backgroundColor = NotePalette.resolve(this, note.getColor());
        int textColor = ThemeManager.contrastingTextColor(backgroundColor);
        int hintColor = withAlpha(textColor, 0.5f);

        if (editorContainer != null) {
            editorContainer.setCardBackgroundColor(backgroundColor);
        }
        etTitle.setTextColor(textColor);
        etTitle.setHintTextColor(hintColor);
        etContent.setTextColor(textColor);
        etContent.setHintTextColor(hintColor);

        renderAttachments();
    }

    private void addAttachment(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Một số nhà cung cấp không cấp quyền lâu dài.
        }

        Attachment attachment = new Attachment(
                uri.toString(),
                FileUtils.getDisplayName(this, uri),
                getContentResolver().getType(uri),
                FileUtils.getSize(this, uri));
        workingAttachments.add(attachment);
        renderAttachments();
    }

    private void renderAttachments() {
        llAttachments.removeAllViews();
        tvNoAttachments.setVisibility(workingAttachments.isEmpty() ? View.VISIBLE : View.GONE);

        int textColor = ThemeManager.contrastingTextColor(backgroundColor);
        for (Attachment attachment : workingAttachments) {
            TextView item = new TextView(this);
            String size = FileUtils.formatSize(this, attachment.getSize());
            String label = attachment.getName() == null
                    ? getString(R.string.attachment_default)
                    : attachment.getName();
            item.setText(size.isEmpty() ? label : label + " • " + size);
            item.setTextColor(textColor);
            item.setTextSize(14f);
            item.setPadding(0, 14, 0, 14);
            item.setOnClickListener(v -> openAttachment(attachment));
            llAttachments.addView(item);
        }
    }

    private void openAttachment(Attachment attachment) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(Uri.parse(attachment.getUri()), attachment.getMimeType());
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.toast_demo_feature, Toast.LENGTH_SHORT).show();
        }
    }

    private int withAlpha(int color, float alpha) {
        int a = Math.round(Color.alpha(color) * alpha);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private int indexOfColor(String color) {
        int index = NotePalette.indexOf(color);
        return index >= 0 ? index : 0;
    }

    private boolean isOwnedBySession(Note candidate) {
        String email = session.getEmail();
        return email != null
                && candidate.getOwnerEmail() != null
                && email.equalsIgnoreCase(candidate.getOwnerEmail());
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}

