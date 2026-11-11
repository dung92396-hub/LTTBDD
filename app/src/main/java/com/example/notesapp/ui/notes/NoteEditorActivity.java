package com.example.notesapp.ui.notes;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.data.local.NoteRepository;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.domain.note.NoteProtocol;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.notes.widget.AttachmentSection;
import com.example.notesapp.ui.theme.ColorUtils;
import com.example.notesapp.ui.theme.NotePalette;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

/**
 * Trình soạn thảo ghi chú: tạo mới hoặc sửa ghi chú của người dùng đang đăng nhập.
 * Danh sách đính kèm được quản lý riêng ở {@link AttachmentSection}.
 */
public class NoteEditorActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID = "extra_note_id";

    private static final String STATE_TITLE = "state_title";
    private static final String STATE_CONTENT = "state_content";
    private static final String STATE_COLOR = "state_color";
    private static final String STATE_PINNED = "state_pinned";
    private static final String STATE_ATTACHMENTS = "state_attachments";

    private NoteProtocol repository;
    private SessionProtocol session;
    private Note note;
    private boolean isNew;
    private String originalColor;
    private boolean originalPinned;

    private MaterialCardView editorContainer;
    private EditText etTitle;
    private EditText etContent;
    private AttachmentSection attachments;

    private final ActivityResultLauncher<String[]> filePicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    attachments.add(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = AuthManager.get(this).session();
        if (!session.isLoggedIn()) {
            Navigation.goToLogin(this);
            return;
        }
        repository = NoteRepository.get(this);

        if (!loadNote()) {
            return;
        }

        setContentView(R.layout.activity_note_editor);
        bindViews();

        etTitle.setText(note.getTitle());
        etContent.setText(note.getContent());
        attachments.set(note.getAttachments());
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

    /**
     * Nạp ghi chú theo id nhận được; tạo ghi chú trắng nếu không có id.
     *
     * @return {@code false} nếu không được phép mở (chưa đăng nhập / ghi chú không tồn tại).
     */
    private boolean loadNote() {
        String noteId = getIntent().getStringExtra(EXTRA_NOTE_ID);
        if (noteId == null) {
            note = new Note(session.getEmail(), "", "");
            isNew = true;
        } else {
            Note stored = repository.findById(session.getEmail(), noteId);
            if (stored == null) {
                Toast.makeText(this, R.string.toast_note_not_found, Toast.LENGTH_SHORT).show();
                finish();
                return false;
            }
            note = stored.copy();
            isNew = false;
        }

        if (NotePalette.indexOf(note.getColor()) < 0) {
            note.setColor(NotePalette.COLORS[0]);
        }
        originalColor = note.getColor();
        originalPinned = note.isPinned();
        return true;
    }

    private void bindViews() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        WindowChrome.applyAccent(this, toolbar);
        toolbar.setTitle(isNew ? R.string.note_new_title : R.string.note_edit_title);
        toolbar.setNavigationOnClickListener(v -> attemptClose());

        editorContainer = findViewById(R.id.editor_container);
        etTitle = findViewById(R.id.et_title);
        etContent = findViewById(R.id.et_content);
        attachments = new AttachmentSection(
                this,
                findViewById(R.id.ll_attachments),
                findViewById(R.id.tv_no_attachments));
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
            pin.setTitle(note.isPinned() ? R.string.unpin : R.string.pin);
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
        note.setAttachments(attachments.snapshot());
        repository.upsert(note);

        Toast.makeText(this, R.string.toast_note_saved, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    if (!isNew) {
                        repository.delete(session.getEmail(), note.getId());
                    }
                    Toast.makeText(this, R.string.toast_note_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void attemptClose() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(R.string.discard_note_confirm)
                .setPositiveButton(R.string.save, (dialog, which) -> saveNote())
                .setNeutralButton(R.string.discard, (dialog, which) -> finish())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private boolean hasUnsavedChanges() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString();
        return !title.equals(note.getTitle())
                || !content.equals(note.getContent())
                || attachments.snapshot().size() != note.getAttachments().size()
                || !note.getColor().equals(originalColor)
                || note.isPinned() != originalPinned;
    }

    private void cycleColor() {
        note.setColor(NotePalette.next(note.getColor()));
        applyNoteColor();
        Toast.makeText(this, R.string.toast_color_changed, Toast.LENGTH_SHORT).show();
    }

    /**
     * Đổi màu nền ghi chú + màu chữ/hint tương ứng, rồi vẽ lại đính kèm.
     */
    private void applyNoteColor() {
        int background = NotePalette.resolve(this, note.getColor());
        int textColor = ThemeManager.contrastingTextColor(background);
        int hintColor = ColorUtils.withAlpha(textColor, 0.5f);

        editorContainer.setCardBackgroundColor(background);
        etTitle.setTextColor(textColor);
        etTitle.setHintTextColor(hintColor);
        etContent.setTextColor(textColor);
        etContent.setHintTextColor(hintColor);

        attachments.render(textColor);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TITLE, etTitle.getText().toString());
        outState.putString(STATE_CONTENT, etContent.getText().toString());
        outState.putString(STATE_COLOR, note.getColor());
        outState.putBoolean(STATE_PINNED, note.isPinned());
        outState.putSerializable(STATE_ATTACHMENTS, attachments.snapshot());
    }

    private void restoreWorkingState(Bundle state) {
        etTitle.setText(state.getString(STATE_TITLE, note.getTitle()));
        etContent.setText(state.getString(STATE_CONTENT, note.getContent()));

        String color = state.getString(STATE_COLOR, note.getColor());
        if (NotePalette.indexOf(color) < 0) {
            color = NotePalette.COLORS[0];
        }
        note.setColor(color);
        note.setPinned(state.getBoolean(STATE_PINNED, note.isPinned()));
        attachments.restore(state.getSerializable(STATE_ATTACHMENTS));

        applyNoteColor();
        invalidateOptionsMenu();
    }
}
