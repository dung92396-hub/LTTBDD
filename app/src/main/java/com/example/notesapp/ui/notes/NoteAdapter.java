package com.example.notesapp.ui.notes;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.notesapp.R;
import com.example.notesapp.data.model.Note;
import com.example.notesapp.util.NotePalette;
import com.example.notesapp.util.ThemeManager;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteViewHolder> {

    public interface OnNoteClickListener {
        void onNoteClick(Note note);
    }

    public interface OnNoteActionListener {
        void onTogglePin(Note note);

        void onDelete(Note note);
    }

    private final List<Note> items = new ArrayList<>();
    private final OnNoteClickListener listener;
    private final OnNoteActionListener actionListener;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    public NoteAdapter(OnNoteClickListener listener, OnNoteActionListener actionListener) {
        this.listener = listener;
        this.actionListener = actionListener;
    }

    public void setItems(List<Note> notes) {
        items.clear();
        items.addAll(notes);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_note, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class NoteViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView card;
        private final TextView tvTitle;
        private final TextView tvPreview;
        private final TextView tvMeta;
        private final ImageButton btnPin;
        private final ImageButton btnDelete;

        NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvPreview = itemView.findViewById(R.id.tv_preview);
            tvMeta = itemView.findViewById(R.id.tv_meta);
            btnPin = itemView.findViewById(R.id.btn_pin);
            btnDelete = itemView.findViewById(R.id.btn_delete);
        }

        void bind(Note note) {
            Context context = itemView.getContext();

            int background = resolveColor(context, note.getColor());
            int textColor = ThemeManager.contrastingTextColor(background);
            card.setCardBackgroundColor(background);
            tvTitle.setTextColor(textColor);
            tvPreview.setTextColor(applyAlpha(textColor, 0.72f));
            tvMeta.setTextColor(applyAlpha(textColor, 0.6f));
            btnPin.setImageTintList(ColorStateList.valueOf(
                    applyAlpha(textColor, note.isPinned() ? 0.9f : 0.4f)));
            btnDelete.setImageTintList(ColorStateList.valueOf(applyAlpha(textColor, 0.6f)));
            btnPin.setContentDescription(context.getString(
                    note.isPinned() ? R.string.unpin : R.string.pin));

            String title = note.getTitle() == null ? "" : note.getTitle().trim();
            tvTitle.setText(title.isEmpty() ? context.getString(R.string.note_title_hint) : title);

            String content = note.getContent() == null ? "" : note.getContent();
            content = content.replace('\n', ' ').trim();
            tvPreview.setText(content.isEmpty() ? context.getString(R.string.note_content_hint) : content);

            String meta = dateFormat.format(new Date(note.getUpdatedAt()));
            if (note.getReminderTime() > System.currentTimeMillis()) {
                SimpleDateFormat reminderFormat =
                        new SimpleDateFormat("HH:mm dd/MM", Locale.getDefault());
                meta += " • \uD83D\uDD14 "
                        + reminderFormat.format(new Date(note.getReminderTime()));
            }
            int attachmentCount = note.getAttachments() == null ? 0 : note.getAttachments().size();
            if (attachmentCount > 0) {
                meta = meta + " • " + attachmentCount + " " + context.getString(R.string.attachments);
            }
            tvMeta.setText(meta);

            btnPin.setOnClickListener(v -> actionListener.onTogglePin(note));
            btnDelete.setOnClickListener(v -> actionListener.onDelete(note));
            card.setOnClickListener(v -> listener.onNoteClick(note));
        }

        private int resolveColor(Context context, String value) {
            return NotePalette.resolve(context, value);
        }

        private int applyAlpha(int color, float alpha) {
            int a = Math.round(Color.alpha(color) * alpha);
            return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
        }
    }
}
