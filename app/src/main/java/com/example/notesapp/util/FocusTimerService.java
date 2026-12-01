package com.example.notesapp.util;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.example.notesapp.util.FocusTimerActivity;

public class FocusTimerService extends Service {

    public static final String ACTION_START  = "com.example.notesapp.START";
    public static final String ACTION_PAUSE  = "com.example.notesapp.PAUSE";
    public static final String ACTION_RESUME = "com.example.notesapp.RESUME";
    public static final String ACTION_STOP   = "com.example.notesapp.STOP";
    public static final String ACTION_TICK   = "com.example.notesapp.TICK";

    public static final String EXTRA_DURATION_MS  = "duration_ms";
    public static final String EXTRA_REMAINING_MS = "remaining_ms";
    public static final String EXTRA_STATE        = "state";
    public static final String EXTRA_SOUND        = "sound";
    public static final String EXTRA_VIBRATE      = "vibrate";

    public static final int STATE_IDLE = 0, STATE_RUNNING = 1,
            STATE_PAUSED = 2, STATE_FINISHED = 3;

    public static volatile int currentState = STATE_IDLE;
    public static volatile long currentRemainingMs = 0;

    private static final String CHANNEL_ID = "focus_timer";
    private static final int NOTIF_ID = 1001;
    private static final long ALERT_DURATION_MS = 5000; // kêu/rung tối đa 5 giây

    private final Handler handler = new Handler(Looper.getMainLooper());
    private CountDownTimer timer;
    private long remainingMs;
    private boolean playSound = true, doVibrate = true;
    private Ringtone ringtone;
    private PowerManager.WakeLock wakeLock;
    private static final String REMIND_CHANNEL_ID = "focus_remind";
    private static final int NOTIF_REMIND_ID = 1002;
    private static final long REMIND_GRACE_MS = 10_000; // thời gian ân hạn

    private static FocusTimerService instance;

    private final Runnable reminderRunnable = () -> {
        if (currentState != STATE_RUNNING) return;
        getSystemService(NotificationManager.class)
                .notify(NOTIF_REMIND_ID, buildReminderNotification());
    };
    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (action == null) return START_NOT_STICKY;

        switch (action) {
            case ACTION_START:
                stopAlert();
                handler.removeCallbacksAndMessages(null);
                remainingMs = intent.getLongExtra(EXTRA_DURATION_MS, 25 * 60 * 1000L);
                playSound = intent.getBooleanExtra(EXTRA_SOUND, true);
                doVibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true);
                startAsForeground();
                startTimer();
                break;
            case ACTION_PAUSE:
                if (currentState == STATE_RUNNING) {
                    timer.cancel();
                    releaseWakeLock();
                    currentState = STATE_PAUSED;
                    refresh();
                }
                break;
            case ACTION_RESUME:
                if (currentState == STATE_PAUSED) startTimer();
                break;
            case ACTION_STOP:
                if (timer != null) timer.cancel();
                releaseWakeLock();
                handler.removeCallbacksAndMessages(null);
                getSystemService(NotificationManager.class).cancel(NOTIF_REMIND_ID);
                stopAlert();
                currentState = STATE_IDLE;
                currentRemainingMs = 0;
                broadcast();
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
                break;
        }
        return START_NOT_STICKY;
    }

    private void startAsForeground() {
        createChannel();
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    private void startTimer() {
        currentState = STATE_RUNNING;
        acquireWakeLock(remainingMs);
        timer = new CountDownTimer(remainingMs, 1000) {
            @Override public void onTick(long ms) {
                remainingMs = ms;
                refresh();
            }
            @Override public void onFinish() {
                remainingMs = 0;
                currentState = STATE_FINISHED;
                currentRemainingMs = 0;
                broadcast();
                onTimerFinished();
            }
        }.start();
        refresh();
    }

    // Hết giờ: đổi thông báo, rung + kêu, sau vài giây thì tắt service
    private void onTimerFinished() {
        handler.removeCallbacks(reminderRunnable);
        getSystemService(NotificationManager.class).cancel(NOTIF_REMIND_ID);
        acquireWakeLock(ALERT_DURATION_MS);
        getSystemService(NotificationManager.class).notify(NOTIF_ID, buildFinishedNotification());
        if (doVibrate) vibrate();
        if (playSound) playAlarm();

        handler.postDelayed(() -> {
            stopAlert();
            stopForeground(STOP_FOREGROUND_DETACH); // giữ lại thông báo "Hết giờ"
            stopSelf();
        }, ALERT_DURATION_MS);
    }

    private void vibrate() {
        Vibrator v;
        if (Build.VERSION.SDK_INT >= 31) {
            v = getSystemService(VibratorManager.class).getDefaultVibrator();
        } else {
            v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        }
        if (v == null || !v.hasVibrator()) return;

        long[] pattern = {0, 500, 300, 500, 300, 500}; // rung 3 nhịp
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createWaveform(pattern, -1));
        } else {
            v.vibrate(pattern, -1);
        }
    }

    private void playAlarm() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        ringtone = RingtoneManager.getRingtone(this, uri);
        if (ringtone == null) return;
        if (Build.VERSION.SDK_INT >= 28) {
            ringtone.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
        }
        ringtone.play();
    }

    private void stopAlert() {
        if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        ringtone = null;
    }

    private void refresh() {
        currentRemainingMs = remainingMs;
        broadcast();
        getSystemService(NotificationManager.class).notify(NOTIF_ID, buildNotification());
    }

    private void broadcast() {
        Intent i = new Intent(ACTION_TICK).setPackage(getPackageName());
        i.putExtra(EXTRA_STATE, currentState);
        i.putExtra(EXTRA_REMAINING_MS, currentRemainingMs);
        sendBroadcast(i);
    }

    private PendingIntent openAppIntent() {
        return PendingIntent.getActivity(this, 0,
                new Intent(this, FocusTimerActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification buildNotification() {
        boolean running = currentState == STATE_RUNNING;
        long sec = remainingMs / 1000;
        String time = String.format("%02d:%02d", sec / 60, sec % 60);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(running ? "Đang tập trung" : "Tạm dừng")
                .setContentText(time)
                .setContentIntent(openAppIntent())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(0, running ? "Tạm dừng" : "Tiếp tục",
                        actionIntent(running ? ACTION_PAUSE : ACTION_RESUME, 1))
                .addAction(0, "Dừng", actionIntent(ACTION_STOP, 2))
                .build();
    }

    private Notification buildFinishedNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Hết giờ tập trung!")
                .setContentText("Nghỉ ngơi một chút nhé.")
                .setContentIntent(openAppIntent())
                .setAutoCancel(true)
                .build();
    }

    private PendingIntent actionIntent(String action, int code) {
        Intent i = new Intent(this, FocusTimerService.class).setAction(action);
        return PendingIntent.getService(this, code, i, PendingIntent.FLAG_IMMUTABLE);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, "Focus timer", NotificationManager.IMPORTANCE_LOW));
            nm.createNotificationChannel(new NotificationChannel(
                    REMIND_CHANNEL_ID, "Nhắc quay lại tập trung", NotificationManager.IMPORTANCE_HIGH));
        }
    }

    @Override
    public void onDestroy() {
        releaseWakeLock();
        if (timer != null) timer.cancel();
        handler.removeCallbacksAndMessages(null);
        stopAlert();
        super.onDestroy();
        instance = null;

    }
    private void acquireWakeLock(long durationMs) {
        releaseWakeLock();
        PowerManager pm = getSystemService(PowerManager.class);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "notesapp:focus_timer");
        wakeLock.acquire(durationMs + 10_000); // có timeout nên không bao giờ bị "kẹt"
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
    }
    public static void scheduleReminder() {
        if (instance == null || currentState != STATE_RUNNING) return;
        instance.handler.removeCallbacks(instance.reminderRunnable);
        instance.handler.postDelayed(instance.reminderRunnable, REMIND_GRACE_MS);
    }

    public static void cancelReminder() {
        if (instance == null) return;
        instance.handler.removeCallbacks(instance.reminderRunnable);
        instance.getSystemService(NotificationManager.class).cancel(NOTIF_REMIND_ID);
    }
    private Notification buildReminderNotification() {
        return new NotificationCompat.Builder(this, REMIND_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Quay lại tập trung nào!")
                .setContentText("Bạn đã rời app, đồng hồ vẫn đang đếm.")
                .setContentIntent(openAppIntent())
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .build();
    }


    @Nullable @Override
    public IBinder onBind(Intent intent) { return null; }
}