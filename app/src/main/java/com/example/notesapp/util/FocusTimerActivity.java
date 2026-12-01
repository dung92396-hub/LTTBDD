package com.example.notesapp.util;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.os.PowerManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.notesapp.util.FocusTimerService;
import com.example.notesapp.R;

public class FocusTimerActivity extends AppCompatActivity {

    private static final int MAX_MINUTES = 600;

    private TextView tvTime;
    private EditText etMinutes;
    private CheckBox cbSound, cbVibrate;
    private Button btnStart, btnPause, btnStop, btnP15, btnP25, btnP45;
    private ImageButton btnClose;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent i) {
            render(i.getIntExtra(FocusTimerService.EXTRA_STATE, 0),
                    i.getLongExtra(FocusTimerService.EXTRA_REMAINING_MS, 0));
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_focus_timer);

        tvTime = findViewById(R.id.tvTime);
        etMinutes = findViewById(R.id.etMinutes);
        cbSound = findViewById(R.id.cbSound);
        cbVibrate = findViewById(R.id.cbVibrate);
        btnStart = findViewById(R.id.btnStart);
        btnPause = findViewById(R.id.btnPause);
        btnStop = findViewById(R.id.btnStop);
        btnP15 = findViewById(R.id.btnPreset15);
        btnP25 = findViewById(R.id.btnPreset25);
        btnP45 = findViewById(R.id.btnPreset45);
        btnClose = findViewById(R.id.btnClose);

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        btnP15.setOnClickListener(v -> etMinutes.setText("15"));
        btnP25.setOnClickListener(v -> etMinutes.setText("25"));
        btnP45.setOnClickListener(v -> etMinutes.setText("45"));
        btnClose.setOnClickListener(v -> {
            startService(new Intent(this, FocusTimerService.class).setAction(FocusTimerService.ACTION_STOP));
            finish();
        });

        btnClose.setOnClickListener(v -> finish());

        // Gõ số phút thì đồng hồ hiển thị đổi theo (khi chưa chạy)
        etMinutes.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (!isActive()) showTime(getSelectedMs());
            }
        });

        btnStart.setOnClickListener(v -> {
            long ms = getSelectedMs();
            if (ms <= 0) {
                Toast.makeText(this, "Nhập số phút từ 1 đến " + MAX_MINUTES,
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Intent i = new Intent(this, FocusTimerService.class)
                    .setAction(FocusTimerService.ACTION_START)
                    .putExtra(FocusTimerService.EXTRA_DURATION_MS, ms)
                    .putExtra(FocusTimerService.EXTRA_SOUND, cbSound.isChecked())
                    .putExtra(FocusTimerService.EXTRA_VIBRATE, cbVibrate.isChecked());
            ContextCompat.startForegroundService(this, i);
        });

        btnPause.setOnClickListener(v -> {
            String action = FocusTimerService.currentState == FocusTimerService.STATE_RUNNING
                    ? FocusTimerService.ACTION_PAUSE : FocusTimerService.ACTION_RESUME;
            startService(new Intent(this, FocusTimerService.class).setAction(action));
        });

        btnStop.setOnClickListener(v ->
                startService(new Intent(this, FocusTimerService.class)
                        .setAction(FocusTimerService.ACTION_STOP)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        FocusTimerService.cancelReminder();
        ContextCompat.registerReceiver(this, receiver,
                new IntentFilter(FocusTimerService.ACTION_TICK),
                ContextCompat.RECEIVER_NOT_EXPORTED);
        render(FocusTimerService.currentState, FocusTimerService.currentRemainingMs);
    }

    @Override
    protected void onStop() {

        unregisterReceiver(receiver);
        PowerManager pm = getSystemService(PowerManager.class);
        boolean screenOn = pm != null && pm.isInteractive();
        // Chỉ nhắc khi đang đếm, màn hình còn sáng (tức là người dùng chủ động rời app)
        if (screenOn && !isChangingConfigurations()
                && FocusTimerService.currentState == FocusTimerService.STATE_RUNNING) {
            FocusTimerService.scheduleReminder();
        }
        super.onStop();
    }

    // Đọc số phút người dùng nhập, trả về mili giây (0 nếu không hợp lệ)
    private long getSelectedMs() {
        try {
            int min = Integer.parseInt(etMinutes.getText().toString().trim());
            if (min < 1 || min > MAX_MINUTES) return 0;
            return min * 60 * 1000L;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private boolean isActive() {
        int s = FocusTimerService.currentState;
        return s == FocusTimerService.STATE_RUNNING || s == FocusTimerService.STATE_PAUSED;
    }

    private void showTime(long ms) {
        long sec = ms / 1000;
        tvTime.setText(String.format("%02d:%02d", sec / 60, sec % 60));
    }

    private void render(int state, long remainingMs) {
        boolean active = state == FocusTimerService.STATE_RUNNING
                || state == FocusTimerService.STATE_PAUSED;

        showTime(active ? remainingMs : getSelectedMs());

        btnStart.setEnabled(!active);
        btnPause.setEnabled(active);
        btnStop.setEnabled(active);
        etMinutes.setEnabled(!active);
        btnP15.setEnabled(!active);
        btnP25.setEnabled(!active);
        btnP45.setEnabled(!active);
        cbSound.setEnabled(!active);
        cbVibrate.setEnabled(!active);
        btnPause.setText(state == FocusTimerService.STATE_PAUSED ? "Tiếp tục" : "Tạm dừng");
    }
}