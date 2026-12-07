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

    /** A gentle dusk tint for map tiles in Beneath: dimmer and purple-leaning, but still a normal map. */
    static android.graphics.ColorFilter mapTint() {
        return new android.graphics.ColorMatrixColorFilter(new float[]{
                0.40f, 0.12f, 0.06f, 0, 6,
                0.10f, 0.38f, 0.08f, 0, 5,
                0.10f, 0.12f, 0.46f, 0, 14,
                0, 0, 0, 1, 0});
    }

    static void set(Context context, boolean beneath) {
        context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .edit().putBoolean("beneath", beneath).apply();
    }
}
