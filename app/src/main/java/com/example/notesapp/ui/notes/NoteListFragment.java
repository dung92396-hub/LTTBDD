package com.example.notesapp.ui.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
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
import com.example.notesapp.ui.theme.ThemeManager;
import com.example.notesapp.ui.theme.WindowChrome;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

/**
 * Fragment hiển thị danh sách ghi chú. Có thể tái sử dụng ở bất kỳ activity nào
 * vì mọi phụ thuộc đều lấy từ {@link AuthManager} và layout riêng.
 */
public class NoteListFragment extends Fragment {

    private NoteProtocol repository;
    private SessionProtocol session;
    private NoteAdapter adapter;

    private MaterialToolbar toolbar;
    private EditText etSearch;
    private View emptyState;
    private NoteProtocol.Sort sort = NoteProtocol.Sort.UPDATED;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_note_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        session = AuthManager.get(requireContext()).session();
        if (!session.isLoggedIn()) {
            Navigation.goToLogin(requireActivity());
            return;
        }
        repository = NoteRepository.get(requireContext());

        setupToolbar(view);
        setupNoteList(view);
        setupSearch(view);
    }

    private void setupToolbar(View view) {
        toolbar = view.findViewById(R.id.toolbar);
        WindowChrome.applyAccent(requireActivity(), toolbar);
        if (session.getDisplayName() != null && !session.getDisplayName().isEmpty()) {
            toolbar.setSubtitle(session.getDisplayName());
        }
        toolbar.inflateMenu(R.menu.menu_note_list);
        toolbar.setOnMenuItemClickListener(this::onMenuItemSelected);
    }

    private void setupNoteList(View view) {
        RecyclerView recyclerView = view.findViewById(R.id.rv_notes);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new NoteAdapter(this::openNote, this::confirmDelete);
        recyclerView.setAdapter(adapter);

        FloatingActionButton fab = view.findViewById(R.id.fab_add);
        ThemeManager.tintFab(fab);
        fab.setOnClickListener(v -> openNote(null));
    }

    private void setupSearch(View view) {
        etSearch = view.findViewById(R.id.et_search);
        emptyState = view.findViewById(R.id.empty_state);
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
    public void onResume() {
        super.onResume();
        if (repository != null) {
            if (toolbar != null) {
                WindowChrome.applyAccent(requireActivity(), toolbar);
            }
            reload();
        }
    }

    private void reload() {
        String email = session.getEmail();
        if (email == null) {
            Navigation.goToLogin(requireActivity());
            return;
        }
        String query = etSearch.getText().toString();
        List<Note> notes = repository.search(email, query, sort);
        adapter.setItems(notes);
        emptyState.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openNote(Note note) {
        Intent intent = new Intent(requireContext(), NoteEditorActivity.class);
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
        new AlertDialog.Builder(requireContext())
                .setTitle(title.isEmpty() ? getString(R.string.note_title_hint) : title)
                .setMessage(R.string.delete_note_confirm)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    repository.delete(session.getEmail(), note.getId());
                    Toast.makeText(requireContext(), R.string.toast_note_deleted,
                            Toast.LENGTH_SHORT).show();
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private boolean onMenuItemSelected(MenuItem item) {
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
        if (id == R.id.action_logout) {
            session.logout();
            Navigation.goToLogin(requireActivity());
            return true;
        }
        return false;
    }
}
