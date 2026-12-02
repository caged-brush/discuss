package com.example.myapplication;

import android.app.Application;

import com.google.firebase.database.FirebaseDatabase;

public final class DiscussApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        NewsHub.init(this);
        ThemeColors.install(this);
    }
}
