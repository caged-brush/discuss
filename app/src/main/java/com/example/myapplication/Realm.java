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

    private static final float[] DUSK = {
            0.40f, 0.12f, 0.06f, 0, 6,
            0.10f, 0.38f, 0.08f, 0, 5,
            0.10f, 0.12f, 0.46f, 0, 14,
            0, 0, 0, 1, 0};

    /**
     * A veil over map tiles: 0 leaves them as drawn, 1 is the full purple dusk. The Legends layer
     * wears the whole veil, Both wears half of it, so the two worlds read as one map seen through it.
     */
    static android.graphics.ColorFilter mapTint(float strength) {
        if (strength <= 0f) return null;
        float[] identity = {1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0};
        float[] mixed = new float[20];
        for (int i = 0; i < 20; i++) mixed[i] = identity[i] + (DUSK[i] - identity[i]) * strength;
        return new android.graphics.ColorMatrixColorFilter(mixed);
    }

    /** True when the map's worldview picker is a collapsed drop-down; false shows every world as a chip. */
    static boolean worldMenu(Context context) {
        return context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .getBoolean("world_menu", true);
    }

    static void setWorldMenu(Context context, boolean menu) {
        context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .edit().putBoolean("world_menu", menu).apply();
    }

    static void set(Context context, boolean beneath) {
        context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .edit().putBoolean("beneath", beneath).apply();
    }
}
