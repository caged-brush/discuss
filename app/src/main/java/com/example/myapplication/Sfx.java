package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.util.HashMap;
import java.util.Map;

/** Short sound effects from Kenney's CC0 "RPG Audio" pack. Off when the player turns them off in Settings. */
final class Sfx {
    static final String KEY = "sfx";
    private static SoundPool pool;
    private static final Map<Integer, Integer> LOADED = new HashMap<>();

    private Sfx() {}

    static boolean enabled(Context context) {
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(SignedInActivity.PREFS_NOTICES, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY, true);
    }

    static void setEnabled(Context context, boolean on) {
        context.getApplicationContext().getSharedPreferences(SignedInActivity.PREFS_NOTICES, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY, on).apply();
    }

    /** Plays a raw resource such as {@code R.raw.sfx_hit}. Loads it on first use, so the first play may be silent. */
    static void play(Context context, int raw) {
        if (!enabled(context)) return;
        Context app = context.getApplicationContext();
        if (pool == null) {
            pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        }
        Integer id = LOADED.get(raw);
        if (id == null) {
            int fresh = pool.load(app, raw, 1);
            LOADED.put(raw, fresh);
            pool.setOnLoadCompleteListener((p, sample, status) -> {
                if (status == 0) p.play(sample, 0.8f, 0.8f, 1, 0, 1f);
            });
            return;
        }
        pool.play(id, 0.8f, 0.8f, 1, 0, 1f);
    }
}
