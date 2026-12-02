package com.example.myapplication;

import android.content.Context;

/**
 * Which half of the app the reader is in. The Surface is real news; Beneath holds fiction, folklore
 * and myth, and recolors the whole app. The choice is stored per phone.
 */
final class Realm {
    private Realm() {}

    static boolean beneath(Context context) {
        return context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .getBoolean("beneath", false);
    }

    static void set(Context context, boolean beneath) {
        context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .edit().putBoolean("beneath", beneath).apply();
    }
}
