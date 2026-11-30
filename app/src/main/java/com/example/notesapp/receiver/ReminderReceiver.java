package com.example.notesapp.receiver;


import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.notesapp.R;
import androidx.core.app.NotificationCompat;
public class ReminderReceiver extends BroadcastReceiver {
    private static final String CHANEL_ID = "notes_reminder_chanel";
    private static final String CHANEL_NAME = "reminder_notes";

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");
        String content = intent.getStringExtra("content");
        int noteIdHash = intent.getIntExtra("noteIdHash", (int) System.currentTimeMillis());
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
      // tạo notification chanel
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
          NotificationChannel channel = new NotificationChannel(
                  CHANEL_ID, CHANEL_NAME, NotificationManager.IMPORTANCE_HIGH
          );
          channel.setDescription("Thông báo nhắc hẹn cho ghi chú");
          channel.enableVibration(true);
          channel.enableLights(true);

          if (notificationManager != null){
              notificationManager.createNotificationChannel(channel);
          }
      }

      // tạo và đẩy thông báo cho push notification
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANEL_ID)
                .setSmallIcon(R.drawable.ic_note)
                .setContentTitle(title == null || title.isEmpty() ? "Nhắc hẹn ghi chú" : title)
                .setContentText(content == null ? "" : content)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true);
      // hiển thị trên màn hình
      if (notificationManager != null){
          notificationManager.notify(noteIdHash, builder.build());
      }


    }
}
