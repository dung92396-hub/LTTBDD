package com.example.notesapp.ui.notes.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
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

/**
 * Adapter hiển thị danh sách ghi chú dạng thẻ màu.
 * Chạm để mở ghi chú, chạm giữ để xóa.
 */
public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteViewHolder> {

    public interface OnNoteClickListener {
        void onNoteClick(Note note);
    }

    public interface OnNoteLongClickListener {
        void onNoteLongClick(Note note);
    }

    private final List<Note> items = new ArrayList<>();
    private final OnNoteClickListener clickListener;
    private final OnNoteLongClickListener longClickListener;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    public NoteAdapter(OnNoteClickListener clickListener,
                       OnNoteLongClickListener longClickListener) {
        this.clickListener = clickListener;
        this.longClickListener = longClickListener;
    }

    public void setItems(List<Note> notes) {
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new NoteDiff(items, notes));
        items.clear();
        items.addAll(notes);
        diff.dispatchUpdatesTo(this);
    }

    /**
     * So sánh hai danh sách ghi chú để RecyclerView chỉ vẽ lại phần thay đổi.
     */
    private static final class NoteDiff extends DiffUtil.Callback {

        private final List<Note> oldItems;
        private final List<Note> newItems;

        NoteDiff(List<Note> oldItems, List<Note> newItems) {
            this.oldItems = oldItems;
            this.newItems = newItems;
        }

        @Override
        public int getOldListSize() {
            return oldItems.size();
        }

        @Override
        public int getNewListSize() {
            return newItems.size();
        }

        @Override
        public boolean areItemsTheSame(int oldPosition, int newPosition) {
            return oldItems.get(oldPosition).getId()
                    .equals(newItems.get(newPosition).getId());
        }

        @Override
        public boolean areContentsTheSame(int oldPosition, int newPosition) {
            Note oldNote = oldItems.get(oldPosition);
            Note newNote = newItems.get(newPosition);
            return oldNote.getUpdatedAt() == newNote.getUpdatedAt()
                    && oldNote.isPinned() == newNote.isPinned()
                    && TextUtils.equals(oldNote.getTitle(), newNote.getTitle())
                    && TextUtils.equals(oldNote.getContent(), newNote.getContent())
                    && TextUtils.equals(oldNote.getColor(), newNote.getColor());
        }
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
        private final ImageView ivPin;

        NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvPreview = itemView.findViewById(R.id.tv_preview);
            tvMeta = itemView.findViewById(R.id.tv_meta);
            ivPin = itemView.findViewById(R.id.btn_pin);
        }

        void bind(Note note) {
            applyPalette(note);
            bindTexts(note);
            bindActions(note);
        }

        private void applyPalette(Note note) {
            int background = NotePalette.resolve(itemView.getContext(), note.getColor());
            int textColor = ThemeManager.contrastingTextColor(background);

            card.setCardBackgroundColor(background);
            tvTitle.setTextColor(textColor);
            tvPreview.setTextColor(withAlpha(textColor, 0.72f));
            tvMeta.setTextColor(withAlpha(textColor, 0.6f));
            ivPin.setImageTintList(ColorStateList.valueOf(withAlpha(textColor, 0.7f)));
            ivPin.setVisibility(note.isPinned() ? View.VISIBLE : View.GONE);
        }

        private void bindTexts(Note note) {
            Context context = itemView.getContext();
            tvTitle.setText(titleText(note, context));
            tvPreview.setText(previewText(note, context));
            tvMeta.setText(metaText(note, context));
        }

        private void bindActions(Note note) {
            card.setOnClickListener(v -> clickListener.onNoteClick(note));
            card.setOnLongClickListener(v -> {
                if (longClickListener == null) {
                    return false;
                }
                longClickListener.onNoteLongClick(note);
                return true;
            });
        }

        private String titleText(Note note, Context context) {
            String title = textOrEmpty(note.getTitle()).trim();
            return title.isEmpty() ? context.getString(R.string.note_title_hint) : title;
        }

        private String previewText(Note note, Context context) {
            String content = textOrEmpty(note.getContent()).replace('\n', ' ').trim();
            return content.isEmpty() ? context.getString(R.string.note_content_hint) : content;
        }

        private String metaText(Note note, Context context) {
            String meta = dateFormat.format(new Date(note.getUpdatedAt()));
            //nếu ghi chú có đặt nhắc hẹn, thì hiển thị trên danh sách ghi chú ngoài
            if (note.getReminderTime() > System.currentTimeMillis()){
                SimpleDateFormat reminderFormat = new SimpleDateFormat("HH: mm dd/MM", Locale.getDefault());
                meta += " • \uD83D\uDD14 " + reminderFormat.format(new Date(note.getReminderTime()));
            }

            int attachmentCount = note.getAttachments() == null ? 0 : note.getAttachments().size();
            return attachmentCount == 0
                    ? meta
                    : meta + " • " + attachmentCount + " " + context.getString(R.string.attachments);
        }

        private String textOrEmpty(String value) {
            return value == null ? "" : value;
        }
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.round(Color.alpha(color) * alpha);
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }
}
