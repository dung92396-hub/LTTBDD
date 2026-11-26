package com.example.notesapp.ui.notes;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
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
import com.example.notesapp.receiver.ReminderScheduler;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.notes.widget.AttachmentSection;
import com.example.notesapp.ui.theme.ColorUtils;
import com.example.notesapp.ui.theme.NotePalette;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.chip.Chip;
import com.example.notesapp.util.Tag;

import android.net.Uri;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;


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
    private ChipGroup chipGroupTag;
    private final ActivityResultLauncher<String> imagePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
    uri -> {
                if (uri != null){
                    scanTextFromImage(uri);
                }
    });

    private void scanTextFromImage(Uri uri) {
        try {
            // Tối ưu ảnh trước khi đưa vào AI
            Bitmap optimizedBitmap = optimizeBitmapForOCR(uri);
            InputImage inputImage = (optimizedBitmap != null)
                    ? InputImage.fromBitmap(optimizedBitmap, 0)
                    : InputImage.fromFilePath(this, uri);

            TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            Toast.makeText(this, "AI đang tối ưu ảnh & quét chữ...", Toast.LENGTH_SHORT).show();

            recognizer.process(inputImage)
                    .addOnSuccessListener(text -> {
                        StringBuilder formattedText = new StringBuilder();
                        for (Text.TextBlock block : text.getTextBlocks()) {
                            for (Text.Line line : block.getLines()) {
                                formattedText.append(line.getText()).append("\n");
                            }
                            formattedText.append("\n");
                        }

                        // Lọc và làm sạch văn bản sau khi quét
                        String scannedText = cleanScannedText(formattedText.toString());

                        if (!scannedText.isEmpty()) {
                            String currentContent = etContent.getText().toString();
                            if (!currentContent.isEmpty()) {
                                currentContent += "\n\n";
                            }
                            etContent.setText(currentContent + scannedText);
                            Toast.makeText(this, "Đã quét & tối ưu chữ thành công!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Không tìm thấy văn bản nào", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(this, "Lỗi khi quét ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });

        } catch (Exception e) {
            Toast.makeText(this, "Không thể đọc tệp ảnh", Toast.LENGTH_SHORT).show();
        }
    }

    private String cleanScannedText(String rawText) {
        if (rawText == null) return "";

        return rawText
                // Xóa các dòng rác trống dư thừa
                .replaceAll("(?m)^[ \t]*\r?\n", "")
                // Sửa lỗi dính khoảng trắng thừa trước dấu câu
                .replaceAll(" +([.,!?:;])", "$1")
                // Chuẩn hóa khoảng trắng
                .replaceAll("[ \t]+", " ")
                .trim();
    }

    /**
     * Hàm tăng độ tương phản (Contrast) và chuyển ảnh về màu Đen-Trắng chuẩn giúp AI quét chữ rõ nét 100%
     */
    private Bitmap optimizeBitmapForOCR(Uri uri) {
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            Bitmap original = BitmapFactory.decodeStream(input);
            if (original == null) return null;

            // 1. Phóng to ảnh nếu kích thước quá nhỏ (dưới 1000px)
            int width = original.getWidth();
            int height = original.getHeight();
            if (width < 1000) {
                float scale = 1000f / width;
                width = 1000;
                height = (int) (height * scale);
                original = Bitmap.createScaledBitmap(original, width, height, true);
            }

            // 2. Chuyển ảnh về Đen - Trắng (Grayscale) để làm nổi bật nét chữ khỏi phông nền
            Bitmap grayBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(grayBitmap);
            Paint paint = new Paint();

            ColorMatrix colorMatrix = new ColorMatrix();
            colorMatrix.setSaturation(0); // Bỏ màu sắc, chuyển về đen trắng

            // Tăng độ tương phản (Contrast) lên 1.3 lần
            float contrast = 1.3f;
            float[] contrastMatrix = new float[] {
                    contrast, 0, 0, 0, 0,
                    0, contrast, 0, 0, 0,
                    0, 0, contrast, 0, 0,
                    0, 0, 0, 1, 0
            };
            colorMatrix.postConcat(new ColorMatrix(contrastMatrix));

            paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
            canvas.drawBitmap(original, 0, 0, paint);

            return grayBitmap;
        } catch (Exception e) {
            return null;
        }
    }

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

        setupTagSuggestion();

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
        chipGroupTag = findViewById(R.id.chip_group_tag);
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
        if (id == R.id.action_reminder){
            checkPermissionAndShowReminderDialog();
            return true;
        }
        if (id == R.id.action_scan_text){
            imagePicker.launch("image/*");
            return true;
        }
        return super.onOptionsItemSelected(item);
    }



    private void checkPermissionAndShowReminderDialog() {
        if (Build.VERSION.SDK_INT>= Build.VERSION_CODES.TIRAMISU){
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED){
               requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS},
                       101);
            }
        }
        // nếu note đã có lịch nhắc hẹn -> hiển thị hộp thoại quản lý
        if (note.getReminderTime() > System.currentTimeMillis()){
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("HH:mm - dd/MM/yyyy", Locale.getDefault());
            String timeStr = simpleDateFormat.format(new Date(note.getReminderTime()));

            new AlertDialog.Builder(this)
                    .setTitle("Quản lý nhắc hẹn")
                    .setMessage("Ghi chú đã có lịch hẹn lúc:\n" + timeStr)
                    .setPositiveButton("Đổi thời gian", (dialog, which) -> showReminderPicker())
                    .setNegativeButton("Xóa nhắc hẹn", (dialog, which) -> cancelReminder())
                    .setNeutralButton("Đóng", null)
                    .show();
        } else {
            showReminderPicker();
        }
    }
    private void cancelReminder() {
        // hủy báo thức trong hệ thống AlarmManager
        ReminderScheduler.cancel(this,note);
        // xóa mốc thời gian trong note
        note.setReminderTime(0);
        // cập nhật lưu vào kho dữ liệu
        repository.upsert(note);
        Toast.makeText(this, "Đã xóa nhắc hẹn thành công", Toast.LENGTH_SHORT).show();

    }

    private void showReminderPicker() {
        Calendar calendar = Calendar.getInstance();
        if (note.getReminderTime() > System.currentTimeMillis()){
            calendar.setTimeInMillis(note.getReminderTime());
        }
        // chọn ngày
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            calendar.set(Calendar.YEAR, year);
            calendar.set(Calendar.MONTH, month);
            calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);

            TimePickerDialog timerPickerDialog = new TimePickerDialog(this,
                    android.R.style.Theme_Holo_Light_Dialog_NoActionBar,
                    (view1, hourOfDay, minute) -> {
                        calendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                        calendar.set(Calendar.MINUTE, minute);
                        calendar.set(Calendar.SECOND, 0);

                        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                            Toast.makeText(this, "Vui lòng chọn thời gian",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        note.setReminderTime(calendar.getTimeInMillis());
                        ReminderScheduler.scheduleReminder(this, note);
                        Toast.makeText(this, "Đặt lịch thành công", Toast.LENGTH_SHORT).show();

                    }, calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE), true
            );
            if (timerPickerDialog.getWindow() != null) {
                timerPickerDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            }
            timerPickerDialog.show();
        }
                , calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void setupTagSuggestion() {
        TextWatcher textWatcher = new TextWatcher() {

            @Override
            public void afterTextChanged(Editable s) { }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateAITagSuggestion();
            }
        };
        etTitle.addTextChangedListener(textWatcher);
        etContent.addTextChangedListener(textWatcher);
        updateAITagSuggestion();
    }

    private void updateAITagSuggestion() {
        String title = etTitle.getText().toString();
        String content = etContent.getText().toString();
        List<String> suggestedTags = Tag.suggestTags(content, title);
        if (suggestedTags == null) suggestedTags = new ArrayList<>();
        List<String> allTags = new ArrayList<>(suggestedTags);

        for (String customTag: note.getTags()) {
            if (!allTags.contains(customTag)){
                allTags.add(customTag);
            }
        }

        chipGroupTag.removeAllViews();

        //nút thêm tag thủ công
        Chip addChip = new Chip(this);
        addChip.setText("+ Thêm tag");
        addChip.setChipBackgroundColorResource(android.R.color.transparent);
        addChip.setChipStrokeWidth(2f);
        addChip.setOnClickListener(v -> showAddCustomTagDialog());
        chipGroupTag.addView(addChip);

        for (String tag: allTags) {
            Chip chip = new Chip(this);
            chip.setText("#" + tag);
            chip.setCheckable(true);
            chip.setChecked(note.getTags().contains(tag));

            // nếu Tag là do người dùng tự thêm
            if (!suggestedTags.contains(tag)){
                chip.setCloseIconVisible(true);
                chip.setOnCloseIconClickListener(v -> {
                    note.getTags().remove(tag);
                updateAITagSuggestion(); // vẽ lại danh sách tag
                });
            }

            // sự kiện khi người dùng bấm chọn/ bỏ chọn tag
            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked){
                    if (!note.getTags().contains(tag)){
                        note.getTags().add(tag);
                    }
                } else {
                    note.getTags().remove(tag);

                }
            });
            chipGroupTag.addView(chip);
        }
    }

    private void showAddCustomTagDialog() {
        EditText input = new EditText(this);
        input.setHint("Nhập tag mới");
        new AlertDialog.Builder(this)
                .setTitle("Tạo tag tùy chỉnh")
                .setView(input)
                .setPositiveButton("Thêm", (dialog, which) ->{
                    String customTag = input.getText().toString().trim();
                    if (customTag.startsWith("#")){
                        customTag = customTag.substring(1).trim();
                    }
                    if (!customTag.isEmpty()){
                        if (!note.getTags().contains(customTag)){
                            note.getTags().add(customTag);
                        }
                        updateAITagSuggestion();
                        Toast.makeText(this, "Tag đã được thêm: #" + customTag , Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();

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

        if (note.getReminderTime()> System.currentTimeMillis()){
            ReminderScheduler.scheduleReminder(this, note);
        }

        Toast.makeText(this, R.string.toast_note_saved, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    if (!isNew) {
                        ReminderScheduler.cancel(this, note);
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
