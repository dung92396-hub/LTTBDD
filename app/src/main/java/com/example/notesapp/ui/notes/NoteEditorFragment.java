package com.example.notesapp.ui.notes;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.data.local.AttachmentStorage;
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
 * Fragment soạn thảo ghi chú: tạo mới hoặc sửa ghi chú của người dùng đang đăng nhập.
 * Có thể tái sử dụng bằng {@link #newInstance(String)} và host trong bất kỳ activity nào.
 */
public class NoteEditorFragment extends Fragment {

    public static final String ARG_NOTE_ID = "arg_note_id";

    private static final String STATE_TITLE = "state_title";
    private static final String STATE_CONTENT = "state_content";
    private static final String STATE_COLOR = "state_color";
    private static final String STATE_PINNED = "state_pinned";
    private static final String STATE_ATTACHMENTS = "state_attachments";

    private NoteProtocol repository;
    private SessionProtocol session;
    private Note note;
    private boolean isNew;
    private boolean allowed;
    private String originalColor;
    private boolean originalPinned;

    private MaterialToolbar toolbar;
    private MaterialCardView editorContainer;
    private EditText etTitle;
    private EditText etContent;
    private AttachmentSection attachments;

    private final ActivityResultLauncher<String[]> filePicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null && attachments != null) {
                    attachments.add(uri);
                }
            });

    public static NoteEditorFragment newInstance(@Nullable String noteId) {
        NoteEditorFragment fragment = new NoteEditorFragment();
        Bundle args = new Bundle();
        if (noteId != null) {
            args.putString(ARG_NOTE_ID, noteId);
        }
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = AuthManager.get(requireContext()).session();
        if (!session.isLoggedIn()) {
            Navigation.goToLogin(requireActivity());
            return;
        }
        repository = NoteRepository.get(requireContext());
        allowed = loadNote();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        if (!allowed) {
            return null;
        }
        return inflater.inflate(R.layout.fragment_note_editor, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        bindViews(view);

        etTitle.setText(note.getTitle());
        etContent.setText(note.getContent());
        attachments.set(note.getAttachments());
        applyNoteColor();

        if (savedInstanceState != null) {
            restoreWorkingState(savedInstanceState);
        }

        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(), new OnBackPressedCallback(true) {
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
        String noteId = getArguments() == null ? null : getArguments().getString(ARG_NOTE_ID);
        if (noteId == null) {
            note = new Note(session.getEmail(), "", "");
            isNew = true;
        } else {
            Note stored = repository.findById(session.getEmail(), noteId);
            if (stored == null) {
                Toast.makeText(requireContext(), R.string.toast_note_not_found,
                        Toast.LENGTH_SHORT).show();
                requireActivity().finish();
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

    private void bindViews(View view) {
        toolbar = view.findViewById(R.id.toolbar);
        WindowChrome.applyAccent(requireActivity(), toolbar);
        toolbar.setTitle(isNew ? R.string.note_new_title : R.string.note_edit_title);
        toolbar.setNavigationOnClickListener(v -> attemptClose());
        toolbar.inflateMenu(R.menu.menu_note_editor);
        toolbar.setOnMenuItemClickListener(this::onMenuItemSelected);
        updatePinMenu();

        editorContainer = view.findViewById(R.id.editor_container);
        etTitle = view.findViewById(R.id.et_title);
        etContent = view.findViewById(R.id.et_content);
        attachments = new AttachmentSection(
                requireContext(),
                view.findViewById(R.id.ll_attachments),
                view.findViewById(R.id.tv_no_attachments));

        Menu menu = toolbar.getMenu();
        MenuItem save = menu.findItem(R.id.action_save);
        if (save != null && save.getActionView() != null) {
            save.getActionView().setOnClickListener(v -> saveNote());
        }
    }

    private void updatePinMenu() {
        if (toolbar == null) {
            return;
        }
        MenuItem pin = toolbar.getMenu().findItem(R.id.action_pin);
        if (pin != null) {
            pin.setTitle(note.isPinned() ? R.string.unpin : R.string.pin);
        }
    }

    private boolean onMenuItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_save) {
            saveNote();
            return true;
        }
        if (id == R.id.action_pin) {
            note.setPinned(!note.isPinned());
            updatePinMenu();
            return true;
        }
        if (id == R.id.action_attach) {
            filePicker.launch(AttachmentStorage.PICKER_MIME_TYPES);
            return true;
        }
        if (id == R.id.action_checklist) {
            note.setChecklist(!note.isChecklist());
            Toast.makeText(requireContext(), R.string.toast_demo_feature,
                    Toast.LENGTH_SHORT).show();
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
        return false;
    }

    private void saveNote() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString();

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(content)) {
            Toast.makeText(requireContext(), R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        note.setOwnerEmail(session.getEmail());
        note.setTitle(title);
        note.setContent(content);
        note.setAttachments(attachments.snapshot());
        repository.upsert(note);

        Toast.makeText(requireContext(), R.string.toast_note_saved, Toast.LENGTH_SHORT).show();
        requireActivity().setResult(android.app.Activity.RESULT_OK);
        requireActivity().finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(requireContext())
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    if (!isNew) {
                        AttachmentStorage.deleteAll(requireContext(), note.getAttachments());
                        repository.delete(session.getEmail(), note.getId());
                    }
                    Toast.makeText(requireContext(), R.string.toast_note_deleted,
                            Toast.LENGTH_SHORT).show();
                    requireActivity().finish();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void attemptClose() {
        if (!hasUnsavedChanges()) {
            requireActivity().finish();
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setMessage(R.string.discard_note_confirm)
                .setPositiveButton(R.string.save, (dialog, which) -> saveNote())
                .setNeutralButton(R.string.discard, (dialog, which) -> requireActivity().finish())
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
        Toast.makeText(requireContext(), R.string.toast_color_changed, Toast.LENGTH_SHORT).show();
    }

    /**
     * Đổi màu nền ghi chú + màu chữ/hint tương ứng, rồi vẽ lại đính kèm.
     */
    private void applyNoteColor() {
        int background = NotePalette.resolve(requireContext(), note.getColor());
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
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (etTitle == null || etContent == null || attachments == null || note == null) {
            return;
        }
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
        updatePinMenu();
    }

    @Override
    public void onDestroyView() {
        if (attachments != null) {
            attachments.destroy();
        }
        super.onDestroyView();
    }
}
