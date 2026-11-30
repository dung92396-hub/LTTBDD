package com.example.notesapp.receiver;


import android.app.AlarmManager;
import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.notesapp.data.model.Note;
public class ReminderScheduler {
    @SuppressLint("UnspecifiedImmutableFlag")
    public static void scheduleReminder(Context context, Note note) {
        if (note == null || note.getReminderTime() <= System.currentTimeMillis()){
            return;
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("title", note.getTitle());
        intent.putExtra("content", note.getContent());
        intent.putExtra("noteIdHash", note.getId().hashCode());
        intent.putExtra("noteIDHash", note.getId().hashCode());

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                note.getId().hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        if (alarmManager != null){
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                note.getReminderTime(),
                                pendingIntent
                        );
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                note.getReminderTime(),
                                pendingIntent
                        );
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            note.getReminderTime(),
                            pendingIntent
                    );
                } else {
                        alarmManager.setExact(AlarmManager.RTC_WAKEUP,
                                note.getReminderTime(),
                                pendingIntent
                        );
                    }
                } catch (SecurityException e){
                // bắt ngoại lệ để đảm bảo không bị văng
                try {
                    alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            note.getReminderTime(),
                            pendingIntent
                    );
                }catch (Exception ignored){}
            }
        }
    }
    public static  void cancel(Context context, Note note){
        if (note == null){
            return;
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ReminderReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                note.getId().hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );
        if (alarmManager != null && pendingIntent != null){
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }

    }


}
