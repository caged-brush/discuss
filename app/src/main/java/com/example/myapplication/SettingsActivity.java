package com.example.myapplication;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Arrays;

/** Appearance and privacy choices, kept off the main screens. */
public class SettingsActivity extends SignedInActivity {
    private com.google.android.material.materialswitch.MaterialSwitch pendingVisible;
    private final androidx.activity.result.ActivityResultLauncher<String[]> nearbyPermission =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .RequestMultiplePermissions(), granted -> {
                if (pendingVisible == null) return;
                if (LocationHelper.hasPermission(this)) publishNearby(pendingVisible);
                else pendingVisible.setChecked(false);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        ScreenLayout.showPage(this, R.layout.activity_settings, getString(R.string.settings_title));
        buildThemeSwatches();
        setUpMapStyle();
        setUpNight();
        setUpWorldPicker();
        setUpNearbySwitch();
        com.google.android.material.materialswitch.MaterialSwitch sfx = findViewById(R.id.sfxSwitch);
        sfx.setChecked(Sfx.enabled(this));
        sfx.setOnCheckedChangeListener((button, checked) -> Sfx.setEnabled(this, checked));
        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        com.google.android.material.materialswitch.MaterialSwitch demo = findViewById(R.id.demoSwitch);
        demo.setChecked(Expedition.demo);
        demo.setOnCheckedChangeListener((button, checked) -> {
            Expedition.demo = checked;
            getSharedPreferences(SignedInActivity.PREFS_NOTICES, MODE_PRIVATE).edit().putBoolean("demo", checked).apply();
        });
        com.google.android.material.materialswitch.MaterialSwitch arrive = findViewById(R.id.arriveSwitch);
        arrive.setChecked(Notifier.arriveOn(this));
        arrive.setOnCheckedChangeListener((button, checked) -> {
            Notifier.setArrive(this, checked);
            if (checked) Notifier.askPermission(this);
        });
        com.google.android.material.materialswitch.MaterialSwitch full = findViewById(R.id.fullSwitch);
        full.setChecked(Notifier.fullOn(this));
        full.setOnCheckedChangeListener((button, checked) -> {
            Notifier.setFull(this, checked, uid);
            if (checked) Notifier.askPermission(this);
        });
        com.google.android.material.materialswitch.MaterialSwitch notices = findViewById(R.id.noticeSwitch);
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS_NOTICES, MODE_PRIVATE);
        notices.setChecked(!prefs.getBoolean(KEY_HIDE_NOTICES, false));
        notices.setOnCheckedChangeListener((button, checked) -> prefs.edit().putBoolean(KEY_HIDE_NOTICES, !checked).apply());
    }

    /** The base map: OpenStreetMap, a Mapbox style, or a Studio style of your own. */
    private void setUpMapStyle() {
        MaterialAutoCompleteTextView field = findViewById(R.id.settingsMapStyle);
        java.util.List<String> labels = new java.util.ArrayList<>();
        labels.add(getString(R.string.map_style_auto));
        for (MapTiles.Style style : MapTiles.STYLES) labels.add(getString(style.nameRes));
        labels.add(getString(R.string.map_style_custom));
        int custom = labels.size() - 1;
        String saved = MapTiles.choice(this);
        int checked = MapTiles.CUSTOM.equals(saved) ? custom : 0;
        for (int i = 0; i < MapTiles.STYLES.length; i++) if (MapTiles.STYLES[i].key.equals(saved)) checked = i + 1;
        final int shown = checked;
        Dropdown.field(field, labels, shown, choice -> {
            if (choice == 0) {
                MapTiles.choose(this, MapTiles.AUTO);
                return;
            }
            if (choice < custom) {
                MapTiles.choose(this, MapTiles.STYLES[choice - 1].key);
                return;
            }
            askCustomStyle(field, labels, shown);
        });
    }

    private void askCustomStyle(MaterialAutoCompleteTextView field, java.util.List<String> labels, int previous) {
        com.google.android.material.textfield.TextInputLayout box = new com.google.android.material.textfield.TextInputLayout(
                this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        box.setHint(getString(R.string.map_style_custom_hint));
        com.google.android.material.textfield.TextInputEditText input = new com.google.android.material.textfield.TextInputEditText(box.getContext());
        input.setSingleLine(true);
        input.setText(MapTiles.customPath(this));
        box.addView(input);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(box);
        androidx.appcompat.app.AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.map_style_custom_title)
                .setView(frame)
                .setNegativeButton(R.string.action_cancel, (d, w) -> field.setText(labels.get(previous), false))
                .setOnCancelListener(d -> field.setText(labels.get(previous), false))
                .setPositiveButton(R.string.action_done, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String path = input.getText() == null ? "" : input.getText().toString().trim();
                    if (path.startsWith("mapbox://styles/")) path = path.substring("mapbox://styles/".length());
                    if (!MapTiles.validPath(path)) {
                        input.setError(getString(R.string.map_style_custom_invalid));
                        return;
                    }
                    MapTiles.setCustomPath(this, path);
                    MapTiles.choose(this, MapTiles.CUSTOM);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    /** Day or night for the map's legends: Auto follows the clock. */
    private void setUpNight() {
        MaterialAutoCompleteTextView field = findViewById(R.id.settingsNight);
        Dropdown.field(field, Arrays.asList(getString(R.string.night_auto_option),
                        getString(R.string.night_night_option), getString(R.string.night_day_option)),
                Night.mode(this), mode -> Night.set(this, mode));
    }

    /** Whether the map lists worldviews in a collapsed drop-down or lays them out as chips. */
    private void setUpWorldPicker() {
        MaterialAutoCompleteTextView field = findViewById(R.id.settingsWorldPicker);
        Dropdown.field(field, Arrays.asList(getString(R.string.picker_menu), getString(R.string.picker_chips)),
                Realm.worldMenu(this) ? 0 : 1, choice -> Realm.setWorldMenu(this, choice == 0));
    }

    /** One round swatch per color theme. Picking one applies it to the whole app right away. */
    private void buildThemeSwatches() {
        LinearLayout row = findViewById(R.id.themeSwatches);
        TextView label = findViewById(R.id.themeLabel);
        row.removeAllViews();
        ThemeColors.Palette selected = ThemeColors.current(this);
        label.setText(getString(R.string.settings_color_theme, getString(selected.nameRes)));
        float density = getResources().getDisplayMetrics().density;
        int size = (int) (44 * density);
        int onSurface = com.google.android.material.color.MaterialColors.getColor(row,
                com.google.android.material.R.attr.colorOnSurface);
        for (ThemeColors.Palette palette : ThemeColors.PALETTES) {
            android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
            dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            dot.setColor(getColor(palette.swatch));
            boolean isSelected = palette.key.equals(selected.key);
            if (isSelected) dot.setStroke((int) (3 * density), onSurface);
            View swatch = new View(this);
            swatch.setBackground(dot);
            swatch.setContentDescription(getString(palette.nameRes));
            swatch.setSelected(isSelected);
            swatch.setOnClickListener(view -> {
                if (isSelected) return;
                ThemeColors.set(this, palette);
                recreate();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginEnd((int) (10 * density));
            row.addView(swatch, params);
        }
    }

    /** Opt-in: the user appears under their town only while this is on. */
    private void setUpNearbySwitch() {
        com.google.android.material.materialswitch.MaterialSwitch visible = findViewById(R.id.nearbySwitch);
        visible.setChecked(NearbyPresence.enabled(this, currentUid) && LocationHelper.hasPermission(this));
        visible.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) {
                NearbyPresence.setEnabled(this, currentUid, false);
                NearbyPresence.hide(this, currentUid);
                return;
            }
            if (!LocationHelper.hasPermission(this)) {
                pendingVisible = visible;
                nearbyPermission.launch(LocationHelper.PERMISSIONS);
                return;
            }
            publishNearby(visible);
        });
    }

    private void publishNearby(com.google.android.material.materialswitch.MaterialSwitch visible) {
        LocationHelper.findPlace(this, place -> {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (place == null || NearbyPresence.townKey(place) == null || user == null) {
                visible.setChecked(false);
                showMessage(getString(R.string.nearby_publish_failed));
                return;
            }
            NearbyPresence.setEnabled(this, currentUid, true);
            NearbyPresence.publish(this, currentUid, user.getDisplayName(), place);
        });
    }
}
