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
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.data.local.NoteRepository;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.domain.note.NoteProtocol;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.notes.widget.NoteAdapter;
import com.example.notesapp.ui.settings.SettingsActivity;
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

public class NoteListActivity extends AppCompatActivity {

    private NoteProtocol repository;
    private SessionProtocol session;
    private NoteAdapter adapter;

    private EditText etSearch;
    private View emptyState;
    private NoteProtocol.Sort sort = NoteProtocol.Sort.UPDATED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = AuthManager.get(this).session();
        if (!session.isLoggedIn()) {
            Navigation.goToLogin(this);
            return;
        }
        repository = NoteRepository.get(this);

        setContentView(R.layout.activity_note_list);
        setupToolbar();
        setupNoteList();
        setupSearch();
    }

    private void setupToolbar() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        WindowChrome.applyAccent(this, toolbar);
        if (session.getDisplayName() != null && !session.getDisplayName().isEmpty()) {
            toolbar.setSubtitle(session.getDisplayName());
        }
    }

    private void setupNoteList() {
        RecyclerView recyclerView = findViewById(R.id.rv_notes);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NoteAdapter(this::openNote, this::confirmDelete);
        recyclerView.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fab_add);
        ThemeManager.tintFab(fab);
        fab.setOnClickListener(v -> openNote(null));
    }

    private void setupSearch() {
        etSearch = findViewById(R.id.et_search);
        emptyState = findViewById(R.id.empty_state);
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
            Navigation.goToLogin(this);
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
        if (note == null) {
            return;
        }
        String title = note.getTitle() == null ? "" : note.getTitle().trim();
        new AlertDialog.Builder(this)
                .setTitle(title.isEmpty() ? getString(R.string.note_title_hint) : title)
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    repository.delete(session.getEmail(), note.getId());
                    Toast.makeText(this, R.string.toast_note_deleted, Toast.LENGTH_SHORT).show();
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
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
        if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (id == R.id.action_logout) {
            session.logout();
            Navigation.goToLogin(this);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}

