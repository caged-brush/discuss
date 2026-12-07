package com.example.myapplication;

import android.content.Context;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Pixel-art sprites from Kenney's "Tiny Dungeon" pack (CC0, see third_party/kenney-tiny-dungeon/License.txt),
 * stored 8x enlarged in res/drawable-nodpi and drawn without smoothing so the pixels stay crisp.
 */
final class Sprites {
    private Sprites() {}

    static Drawable drawable(Context context, int res) {
        BitmapDrawable drawable = (BitmapDrawable) androidx.core.content.ContextCompat.getDrawable(context, res).mutate();
        drawable.setFilterBitmap(false);
        return drawable;
    }

    static ImageView view(Context context, int res, int dp) {
        ImageView image = new ImageView(context);
        image.setImageDrawable(drawable(context, res));
        int px = (int) (dp * context.getResources().getDisplayMetrics().density);
        image.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    /** A dialog builder whose body shows a big sprite above the message. */
    static MaterialAlertDialogBuilder builder(Context context, int sprite, CharSequence message) {
        float d = context.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding((int) (24 * d), (int) (8 * d), (int) (24 * d), 0);
        box.addView(view(context, sprite, 72));
        TextView text = new TextView(context);
        text.setText(message);
        text.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        text.setTextSize(16);
        text.setPadding(0, (int) (12 * d), 0, 0);
        box.addView(text, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.addView(box);
        return new MaterialAlertDialogBuilder(context).setView(scroll);
    }

    /** A line with a small sprite on the left, for the bag and gear lists. */
    static LinearLayout row(Context context, int sprite, CharSequence text, int topPadding) {
        float d = context.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, topPadding, 0, 0);
        row.addView(view(context, sprite, 36));
        TextView label = new TextView(context);
        label.setText(text);
        label.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        label.setPadding((int) (10 * d), 0, 0, 0);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    static int forMonster(String name) {
        switch (name) {
            case "Paper Wraith": return R.drawable.sprite_foe_slime;
            case "Static Hound": return R.drawable.sprite_foe_rat;
            case "Hollow Courier": return R.drawable.sprite_foe_bat;
            case "Redacted Shade": return R.drawable.sprite_foe_ghost;
            case "Lead-Dice Golem": return R.drawable.sprite_foe_cyclops;
            case "Clockwork Censor": return R.drawable.sprite_foe_crab;
            case "Ananke's Hound": return R.drawable.sprite_foe_spider;
            case "The Heavy Hand": return R.drawable.sprite_foe_scorpion;
            case "Knot-Keeper": return R.drawable.sprite_foe_goblin;
            default: return R.drawable.sprite_foe_mage; // Ananke's Weight
        }
    }

    static int forGear(Gear.Item item) {
        switch (item.clueId) {
            case "C1": return R.drawable.sprite_gear_ring;
            case "C2": return R.drawable.sprite_gear_stone;
            case "C3": return R.drawable.sprite_gear_vial;
            case "C4": return R.drawable.sprite_gear_helm;
            case "C5": return R.drawable.sprite_gear_stone;
            case "B1": return R.drawable.sprite_gear_dagger;
            case "B2": return R.drawable.sprite_gear_visor;
            case "B3": return R.drawable.sprite_gear_ring;
            case "B4": return R.drawable.sprite_gear_knife;
            case "B5": return R.drawable.sprite_gear_shield;
            case "B6": return R.drawable.sprite_gear_sword;
            case "A1": return R.drawable.sprite_gear_wand;
            case "A2": return R.drawable.sprite_gear_wand2;
            case "A3": return R.drawable.sprite_gear_visor;
            case "A4": return R.drawable.sprite_gear_shield;
            case "S1": return R.drawable.sprite_gear_redblade;
            case "S2": return R.drawable.sprite_gear_spear;
            default: return R.drawable.sprite_gear_blade; // S3
        }
    }
}
