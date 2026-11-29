package com.example.notesapp;

import android.app.Application;

import com.example.notesapp.util.ThemeManager;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeManager.applySavedTheme(this);
    }
}
