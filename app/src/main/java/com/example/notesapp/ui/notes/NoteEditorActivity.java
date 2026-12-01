package com.example.notesapp.ui.notes;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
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
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.NoteRepository;
import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.protocol.NoteProtocol;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.receiver.ReminderScheduler;
import com.example.notesapp.ui.auth.LoginActivity;
import com.example.notesapp.util.FileUtils;
import com.example.notesapp.util.FocusTimerActivity;
import com.example.notesapp.util.NotePalette;
import com.example.notesapp.util.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.example.notesapp.util.Tag;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.example.notesapp.util.GeminiService;
import com.example.notesapp.util.GeminiService.ActionItemCallback;
import com.example.notesapp.util.GeminiService.AnalyzeCallback;
import com.example.notesapp.util.GeminiService.ImproveCallback;
import com.example.notesapp.util.GeminiService.KeyPointCallback;
import com.example.notesapp.util.GeminiService.SummarizeCallback;

public class NoteEditorActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID = "extra_note_id";

    private static final String[] NOTE_COLORS = NotePalette.COLORS;
    private static final String STATE_REMINDER_TIME = "state_reminder_time";

    private NoteProtocol repository;
    private SessionProtocol session;
    private Note note;
    private boolean isNew;
    private int colorIndex;
    private int backgroundColor = Color.WHITE;
    private String originalColor;
    private boolean originalPinned;
    private long originalReminderTime;
    private GeminiService geminiService;

    private MaterialToolbar toolbar;
    private MaterialCardView editorContainer;
    private EditText etTitle;
    private EditText etContent;
    private LinearLayout llAttachments;
    private TextView tvNoAttachments;

    private final List<Attachment> workingAttachments = new ArrayList<>();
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
                    addAttachment(uri);
                }
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    showReminderPicker();
                } else {
                    Toast.makeText(this, "Cần quyền thông báo để nhận nhắc hẹn",
                            Toast.LENGTH_SHORT).show();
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
        geminiService = new GeminiService(this);

        String noteId = getIntent().getStringExtra(EXTRA_NOTE_ID);
        if (noteId != null) {
            Note stored = repository.findById(noteId);
            if (stored == null) {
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
        workingAttachments.addAll(note.getAttachments());
        colorIndex = indexOfColor(note.getColor());
        originalColor = note.getColor();
        originalPinned = note.isPinned();
        originalReminderTime = note.getReminderTime();

        setContentView(R.layout.activity_note_editor);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        ThemeManager.applyAccent(this, toolbar);
        toolbar.setTitle(isNew ? R.string.note_new_title : R.string.note_edit_title);
        toolbar.setNavigationOnClickListener(v -> attemptClose());

        editorContainer = findViewById(R.id.editor_container);
        etTitle = findViewById(R.id.et_title);
        etContent = findViewById(R.id.et_content);
        chipGroupTag = findViewById(R.id.chip_group_tag);
        llAttachments = findViewById(R.id.ll_attachments);
        tvNoAttachments = findViewById(R.id.tv_no_attachments);

        etTitle.setText(note.getTitle());
        etContent.setText(note.getContent());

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

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {

        getMenuInflater().inflate(R.menu.menu_note_editor, menu);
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
        if (id == R.id.action_focus_timer) {
            Intent intent = new Intent(this, FocusTimerActivity.class);
            startActivity(intent);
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
        if (id == R.id.action_reminder) {
            checkPermissionAndShowReminderDialog();
            return true;
        }
        if (id == R.id.action_delete) {
            confirmDelete();
            return true;
        }
        if (id == R.id.action_scan_text){
            imagePicker.launch("image/*");
            return true;
        }
        if (id == R.id.action_ai_analyze) {
            analyzeCurrentNote();
            return true;
        }
        if (id == R.id.action_ai_summarize) {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Không có nội dung để tóm tắt", Toast.LENGTH_SHORT).show();
                return true;
            }
            geminiService.summarizeNote(content, new SummarizeCallback() {
                @Override
                public void onSummary(String summary) {
                    etContent.setText(summary);
                    Toast.makeText(NoteEditorActivity.this, "Đã tóm tắt ghi chú", Toast.LENGTH_SHORT).show();
                }
            });
            return true;
        }
        if (id == R.id.action_ai_extract) {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Không có nội dung để trích xuất", Toast.LENGTH_SHORT).show();
                return true;
            }
            geminiService.extractActionItems(content, new ActionItemCallback() {
                @Override
                public void onResult(List<String> actionItems) {
                    StringBuilder sb = new StringBuilder();
                    for (String item : actionItems) {
                        sb.append("- ").append(item).append("\n");
                    }
                    if (sb.length() > 0) {
                        etContent.setText(sb.toString());
                    } else {
                        Toast.makeText(NoteEditorActivity.this, "Không tìm thấy công việc nào", Toast.LENGTH_SHORT).show();
                    }
                }
            });
            return true;
        }
        if (id == R.id.action_ai_keypoints) {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Không có nội dung để trích xuất điểm chính", Toast.LENGTH_SHORT).show();
                return true;
            }
            geminiService.extractKeyPoints(content, new KeyPointCallback() {
                @Override
                public void onKeyPoints(List<String> keyPoints) {
                    StringBuilder sb = new StringBuilder();
                    for (String point : keyPoints) {
                        sb.append("- ").append(point).append("\n");
                    }
                    if (sb.length() > 0) {
                        etContent.setText(sb.toString());
                    } else {
                        Toast.makeText(NoteEditorActivity.this, "Không tìm thấy điểm chính", Toast.LENGTH_SHORT).show();
                    }
                }
            });
            return true;
        }
        if (id == R.id.action_ai_improve) {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Không có nội dung để cải thiện", Toast.LENGTH_SHORT).show();
                return true;
            }
            geminiService.improveText(content, new ImproveCallback() {
                @Override
                public void onImproved(String improvedText) {
                    etContent.setText(improvedText);
                    Toast.makeText(NoteEditorActivity.this, "Đã cải thiện văn bản", Toast.LENGTH_SHORT).show();
                }
            });
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void analyzeCurrentNote() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, R.string.ai_no_content, Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder input = new StringBuilder();
        if (!title.isEmpty()) {
            input.append(title).append('\n');
        }
        if (!content.isEmpty()) {
            input.append(content);
        }

        AlertDialog progress = new AlertDialog.Builder(this)
                .setMessage(R.string.ai_analyzing)
                .setCancelable(false)
                .create();
        progress.show();

        geminiService.analyzeNote(input.toString(), new AnalyzeCallback() {
            @Override
            public void onResult(String analysis) {
                progress.dismiss();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (analysis == null || analysis.trim().isEmpty()) {
                    Toast.makeText(NoteEditorActivity.this, R.string.ai_empty_result, Toast.LENGTH_SHORT).show();
                    return;
                }
                new AlertDialog.Builder(NoteEditorActivity.this)
                        .setTitle(R.string.ai_result_title)
                        .setMessage(analysis)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }

            @Override
            public void onError(String message) {
                progress.dismiss();
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(NoteEditorActivity.this, message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }



    private void checkPermissionAndShowReminderDialog() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }

        if (note.getReminderTime() > System.currentTimeMillis()) {
            SimpleDateFormat format = new SimpleDateFormat("HH:mm - dd/MM/yyyy", Locale.getDefault());
            String timeText = format.format(new Date(note.getReminderTime()));
            new AlertDialog.Builder(this)
                    .setTitle("Quản lý nhắc hẹn")
                    .setMessage("Ghi chú đã có lịch hẹn lúc:\n" + timeText)
                    .setPositiveButton("Đổi thời gian", (dialog, which) -> showReminderPicker())
                    .setNegativeButton(R.string.clear_reminder, (dialog, which) -> cancelReminder())
                    .setNeutralButton("Đóng", null)
                    .show();
        } else {
            showReminderPicker();
        }
    }

    private void cancelReminder() {
        ReminderScheduler.cancel(this, note);
        note.setReminderTime(0);
        Toast.makeText(this, R.string.reminder_cleared_toast, Toast.LENGTH_SHORT).show();
    }

    private void showReminderPicker() {
        Calendar calendar = Calendar.getInstance();
        if (note.getReminderTime() > System.currentTimeMillis()) {
            calendar.setTimeInMillis(note.getReminderTime());
        }
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            calendar.set(Calendar.YEAR, year);
            calendar.set(Calendar.MONTH, month);
            calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            new TimePickerDialog(this, (timeView, hourOfDay, minute) -> {
                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                calendar.set(Calendar.MINUTE, minute);
                calendar.set(Calendar.SECOND, 0);
                if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                    Toast.makeText(this, R.string.reminder_future_required,
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                note.setReminderTime(calendar.getTimeInMillis());
                Toast.makeText(this, R.string.reminder_set_toast, Toast.LENGTH_SHORT).show();
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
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

        note.setTitle(title);
        note.setContent(content);
        note.setAttachments(new ArrayList<>(workingAttachments));
        repository.upsert(note);

        if (note.getReminderTime() > System.currentTimeMillis()) {
            ReminderScheduler.scheduleReminder(this, note);
        } else {
            ReminderScheduler.cancel(this, note);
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
                    .setPositiveButton(R.string.discard, (dialog, which) -> finish())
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
                || note.isPinned() != originalPinned
                || note.getReminderTime() != originalReminderTime;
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

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (note == null) {
            return;
        }
        outState.putLong(STATE_REMINDER_TIME, note.getReminderTime());
    }

    private void restoreWorkingState(Bundle state) {
        note.setReminderTime(state.getLong(STATE_REMINDER_TIME, note.getReminderTime()));
    }

    private int withAlpha(int color, float alpha) {
        int a = Math.round(Color.alpha(color) * alpha);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private int indexOfColor(String color) {
        int index = NotePalette.indexOf(color);
        return index >= 0 ? index : 0;
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}

