package com.example.notesapp.ui.notes.widget;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.notesapp.R;
import com.example.notesapp.data.local.AttachmentFactory;
import com.example.notesapp.data.model.Attachment;
import com.example.notesapp.util.FileUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Quản lý vùng đính kèm trong trình soạn thảo ghi chú:
 * giữ danh sách tệp đang làm việc, hiển thị và mở tệp khi chạm.
 */
public class AttachmentSection {

    private final Context context;
    private final LinearLayout listContainer;
    private final TextView emptyHint;
    private final List<Attachment> workingList = new ArrayList<>();

    private int textColor;

    public AttachmentSection(Context context, LinearLayout listContainer, TextView emptyHint) {
        this.context = context;
        this.listContainer = listContainer;
        this.emptyHint = emptyHint;
    }

    /**
     * Thay toàn bộ danh sách tệp (khi mở ghi chú).
     */
    public void set(List<Attachment> attachments) {
        workingList.clear();
        workingList.addAll(attachments);
    }

    /**
     * Khôi phục danh sách từ Bundle đã lưu khi xoay màn hình.
     */
    public void restore(Object saved) {
        workingList.clear();
        if (saved instanceof List) {
            for (Object item : (List<?>) saved) {
                if (item instanceof Attachment) {
                    workingList.add((Attachment) item);
                }
            }
        }
    }

    /**
     * Bản sao danh sách hiện tại, dùng khi lưu ghi chú hoặc lưu trạng thái xoay màn hình.
     * Trả về {@link ArrayList} để có thể đưa trực tiếp vào {@code Bundle} (Serializable).
     */
    public ArrayList<Attachment> snapshot() {
        return new ArrayList<>(workingList);
    }

    /**
     * Thêm tệp người dùng vừa chọn từ trình chọn tệp.
     */
    public void add(Uri uri) {
        workingList.add(AttachmentFactory.fromUri(context, uri));
        render();
    }

    /**
     * Vẽ lại danh sách; gọi lại sau mỗi lần đổi màu nền ghi chú.
     */
    public void render(int textColor) {
        this.textColor = textColor;
        render();
    }

    private void render() {
        listContainer.removeAllViews();
        emptyHint.setVisibility(workingList.isEmpty() ? View.VISIBLE : View.GONE);
        for (Attachment attachment : workingList) {
            listContainer.addView(createItem(attachment));
        }
    }

    private TextView createItem(Attachment attachment) {
        TextView item = new TextView(context);
        item.setText(labelOf(attachment));
        item.setTextColor(textColor);
        item.setTextSize(14f);
        item.setPadding(0, 14, 0, 14);
        item.setOnClickListener(v -> open(attachment));
        return item;
    }

    private String labelOf(Attachment attachment) {
        String name = attachment.getName() == null
                ? context.getString(R.string.attachment_default)
                : attachment.getName();
        String size = FileUtils.formatSize(context, attachment.getSize());
        return size.isEmpty() ? name : name + " • " + size;
    }

    private void open(Attachment attachment) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(Uri.parse(attachment.getUri()), attachment.getMimeType());
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.toast_demo_feature, Toast.LENGTH_SHORT).show();
        }
    }
}
