package com.example.notesapp.ui.notes;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.notesapp.R;

/**
 * Activity host cho {@link NoteEditorFragment}. Chỉ chịu trách nhiệm gắn fragment
 * và chuyển id ghi chú từ Intent vào arguments của fragment.
 */
public class NoteEditorActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID = NoteEditorFragment.ARG_NOTE_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_editor);

        if (savedInstanceState == null) {
            NoteEditorFragment fragment =
                    NoteEditorFragment.newInstance(getIntent().getStringExtra(EXTRA_NOTE_ID));
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment)
                    .commit();
        }
    }
}
