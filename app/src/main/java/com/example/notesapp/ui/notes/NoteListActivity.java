package com.example.notesapp.ui.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.notesapp.R;
import com.example.notesapp.data.AuthManager;
import com.example.notesapp.data.NoteRepository;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.protocol.NoteProtocol;
import com.example.notesapp.protocol.SessionProtocol;
import com.example.notesapp.receiver.ReminderScheduler;
import com.example.notesapp.ui.auth.LoginActivity;
import com.example.notesapp.ui.settings.SettingsActivity;
import com.example.notesapp.util.FocusTimerActivity;
import com.example.notesapp.util.GeminiService;
import com.example.notesapp.util.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

public class NoteListActivity extends AppCompatActivity {

    private NoteProtocol repository;
    private SessionProtocol session;
    private NoteAdapter adapter;
    private GeminiService geminiService;

    private EditText etSearch;
    private View emptyState;
    private NoteProtocol.Sort sort = NoteProtocol.Sort.UPDATED;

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

        setContentView(R.layout.activity_note_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        ThemeManager.applyAccent(this, toolbar);
        if (session.getDisplayName() != null && !session.getDisplayName().isEmpty()) {
            toolbar.setSubtitle(session.getDisplayName());
        }

        etSearch = findViewById(R.id.et_search);
        emptyState = findViewById(R.id.empty_state);

        RecyclerView recyclerView = findViewById(R.id.rv_notes);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NoteAdapter(this::openNote, new NoteAdapter.OnNoteActionListener() {
            @Override
            public void onTogglePin(Note note) {
                note.setPinned(!note.isPinned());
                repository.upsert(note);
                reload();
            }

            @Override
            public void onDelete(Note note) {
                confirmDelete(note);
            }
        });
        recyclerView.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fab_add);
        ThemeManager.tintFab(fab);
        fab.setOnClickListener(v -> openNote(null));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                reload();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        startActivity(new Intent(this, FocusTimerActivity.class));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (repository != null) {
            reload();
        }
    }

    private void reload() {
        String email = session.getEmail();
        if (email == null) {
            goToLogin();
            return;
        }
        String query = etSearch.getText().toString();
        List<Note> notes = repository.search(email, query, sort);
        adapter.setItems(notes);
        emptyState.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openNote(Note note) {
        Intent intent = new Intent(this, NoteEditorActivity.class);
        if (note != null) {
            intent.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, note.getId());
        }
        startActivity(intent);
    }

    private void confirmDelete(Note note) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    ReminderScheduler.cancel(this, note);
                    repository.delete(note.getId());
                    Toast.makeText(this, R.string.toast_note_deleted, Toast.LENGTH_SHORT).show();
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void analyzeAllNotes() {
        String email = session.getEmail();
        List<Note> notes = email == null
                ? null
                : repository.search(email, "", NoteProtocol.Sort.UPDATED);
        if (notes == null || notes.isEmpty()) {
            Toast.makeText(this, R.string.ai_no_notes, Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder input = new StringBuilder();
        for (Note note : notes) {
            String title = note.getTitle() == null ? "" : note.getTitle().trim();
            String content = note.getContent() == null ? "" : note.getContent().trim();
            if (title.isEmpty() && content.isEmpty()) {
                continue;
            }
            input.append("### ").append(title.isEmpty() ? "(Không tiêu đề)" : title).append('\n');
            if (!content.isEmpty()) {
                input.append(content).append('\n');
            }
            input.append('\n');
            if (input.length() > 12000) {
                break;
            }
        }
        if (input.length() == 0) {
            Toast.makeText(this, R.string.ai_no_notes, Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog progress = new AlertDialog.Builder(this)
                .setMessage(R.string.ai_analyzing)
                .setCancelable(false)
                .create();
        progress.show();

        geminiService.analyzeNotes(input.toString(), new GeminiService.AnalyzeCallback() {
            @Override
            public void onResult(String analysis) {
                progress.dismiss();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (analysis == null || analysis.trim().isEmpty()) {
                    Toast.makeText(NoteListActivity.this, R.string.ai_empty_result, Toast.LENGTH_SHORT).show();
                    return;
                }
                new AlertDialog.Builder(NoteListActivity.this)
                        .setTitle(R.string.ai_result_title)
                        .setMessage(analysis)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }

            @Override
            public void onError(String message) {
                progress.dismiss();
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(NoteListActivity.this, message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_note_list, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_sort_updated) {
            sort = NoteProtocol.Sort.UPDATED;
            reload();
            return true;
        }
        if (id == R.id.action_sort_title) {
            sort = NoteProtocol.Sort.TITLE;
            reload();
            return true;
        }
        if (id == R.id.action_ai_analyze) {
            analyzeAllNotes();
            return true;
        }
        if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (id == R.id.action_logout) {
            session.logout();
            goToLogin();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}

