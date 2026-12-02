package com.example.myapplication;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.util.Map;
import java.util.WeakHashMap;

/** The selectable color themes. The choice is stored per phone and applied to every screen. */
final class ThemeColors {
    static final class Palette {
        final String key;
        final int nameRes;
        /** A style that recolors the app theme, or 0 for the base (Forest) colors. */
        final int overlay;
        /** A color shown as the palette's swatch. */
        final int swatch;

        Palette(String key, int nameRes, int overlay, int swatch) {
            this.key = key;
            this.nameRes = nameRes;
            this.overlay = overlay;
            this.swatch = swatch;
        }
    }

    static final Palette[] PALETTES = {
            new Palette("forest", R.string.theme_forest, 0, R.color.md_primary),
            new Palette("ocean", R.string.theme_ocean, R.style.ThemeOverlay_Discuss_Ocean, R.color.ocean_primary),
            new Palette("sunset", R.string.theme_sunset, R.style.ThemeOverlay_Discuss_Sunset, R.color.sunset_primary),
            new Palette("plum", R.string.theme_plum, R.style.ThemeOverlay_Discuss_Plum, R.color.plum_primary),
            new Palette("rose", R.string.theme_rose, R.style.ThemeOverlay_Discuss_Rose, R.color.rose_primary),
            new Palette("graphite", R.string.theme_graphite, R.style.ThemeOverlay_Discuss_Graphite, R.color.graphite_primary),
    };
    /** The Beneath realm's look. Not in {@link #PALETTES}: it follows the realm, not a setting. */
    static final Palette BENEATH = new Palette("beneath", R.string.realm_beneath,
            R.style.ThemeOverlay_Discuss_Beneath, R.color.beneath_primary);
    private static final String PREFS = "appearance";
    private static final String KEY = "palette";

    private ThemeColors() {}

    static Palette current(Context context) {
        String key = prefs(context).getString(KEY, PALETTES[0].key);
        for (Palette palette : PALETTES) {
            if (palette.key.equals(key)) return palette;
        }
        return PALETTES[0];
    }

    /** What screens actually wear: the Beneath look while that realm is on, else the chosen palette. */
    static Palette effective(Context context) {
        return Realm.beneath(context) ? BENEATH : current(context);
    }

    static void set(Context context, Palette palette) {
        prefs(context).edit().putString(KEY, palette.key).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Colors every screen as it opens, and recreates screens that were opened under another palette
     * when the user returns to them, so one change in Profile reaches the whole back stack.
     */
    static void install(Application app) {
        Map<Activity, String> applied = new WeakHashMap<>();
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle state) {
                Palette palette = effective(activity);
                if (palette.overlay != 0) activity.getTheme().applyStyle(palette.overlay, true);
                applied.put(activity, palette.key);
            }

            @Override
            public void onActivityResumed(Activity activity) {
                String used = applied.get(activity);
                if (used != null && !used.equals(effective(activity).key)) activity.recreate();
            }

            @Override public void onActivityStarted(Activity activity) {}
            @Override public void onActivityPaused(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {}
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
    }
}
