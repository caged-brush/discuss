package com.example.myapplication;

import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

/**
 * Map icons are either an emoji or a bundled vector glyph. A glyph is stored as "@name" in the same
 * field as an emoji, so older icons and emoji choices keep working.
 */
final class Glyphs {
    private Glyphs() {}

    static boolean isGlyph(String id) {
        return id != null && id.startsWith("@");
    }

    /** The vector for a glyph id, or null when it is an emoji or unknown. */
    static Drawable drawable(Context context, String id) {
        if (!isGlyph(id)) return null;
        int res;
        switch (id) {
            case "@galleon": res = R.drawable.pirate_galleon; break;
            case "@flag": res = R.drawable.pirate_pirate_flag; break;
            case "@anchor": res = R.drawable.pirate_anchor; break;
            case "@map": res = R.drawable.pirate_treasure_map; break;
            case "@compass": res = R.drawable.pirate_compass; break;
            case "@chest": res = R.drawable.pirate_open_treasure_chest; break;
            default:
                res = context.getResources().getIdentifier("glyph_" + id.substring(1), "drawable", context.getPackageName());
                if (res == 0) return null;
        }
        Drawable drawable = ContextCompat.getDrawable(context, res);
        return drawable == null ? null : drawable.mutate();
    }

    /** Text standing in for an icon where only text fits: the emoji itself, or the world's emblem. */
    static String text(String id, World world) {
        return isGlyph(id) ? world.emoji : id;
    }
}
