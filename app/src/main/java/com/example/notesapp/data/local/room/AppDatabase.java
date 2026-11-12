package com.example.notesapp.data.local.room;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.example.notesapp.data.model.Note;
import com.example.notesapp.data.model.User;

/**
 * Cơ sở dữ liệu Room của ứng dụng ghi chú.
 *
 * <p>{@code allowMainThreadQueries()} được bật để giữ nguyên luồng gọi đồng bộ
 * của các repository hiện tại (bản demo). Khi mở rộng nên chuyển sang
 * Executor/LiveData hoặc Kotlin Coroutines.</p>
 */
@Database(entities = {User.class, Note.class}, version = 1, exportSchema = false)
@TypeConverters(Converters.class)
public abstract class AppDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "notes-app.db";

    private static volatile AppDatabase instance;

    public abstract UserDao userDao();

    public abstract NoteDao noteDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    DATABASE_NAME)
                            .allowMainThreadQueries()
                            .build();
                }
            }
        }
        return instance;
    }
}
