package com.example.myapplication;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.CheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import android.widget.EditText;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;

import com.google.firebase.database.DatabaseReference;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.IOException;
import java.util.Map;

public class ScanArticleActivity extends CloudActivity {
    private CheckBox attachLocation;
    private ChipGroup tagGroup;
    private ChipGroup kindGroup;
    private Double pinLat;
    private Double pinLon;
    private String pinLabel = "";
    private final ActivityResultLauncher<Intent> pinPicker =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                pinLat = result.getData().getDoubleExtra(PinPickerActivity.EXTRA_LAT, 0);
                pinLon = result.getData().getDoubleExtra(PinPickerActivity.EXTRA_LON, 0);
                String label = result.getData().getStringExtra(PinPickerActivity.EXTRA_LABEL);
                pinLabel = label == null ? "" : label;
                showPin();
                saveDraft();
            });
    private com.google.android.material.button.MaterialButtonToggleGroup realmGroup;
    private final ActivityResultLauncher<String[]> locationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
                if (!LocationHelper.hasPermission(this) && attachLocation != null) attachLocation.setChecked(false);
            });

    private SharedPreferences draft;
    private EditText title;
    private EditText articleText;
    private TextView status;
    private TextRecognizer recognizer;
    private Uri cameraPhoto;
    private boolean recognizing;

    private final ActivityResultLauncher<Uri> camera = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> {
                Uri photo = cameraPhoto;
                cameraPhoto = null;
                if (success && photo != null) recognize(photo, true);
                else if (photo != null) getContentResolver().delete(photo, null, null);
            });
    private final ActivityResultLauncher<String> imagePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) recognize(uri, false);
            });
    /** The cover picture, already shrunk and encoded; null when the author added none. */
    private String cover;
    private final ActivityResultLauncher<String> coverPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                String encoded = Covers.encode(this, uri);
                if (encoded == null) {
                    status.setText(R.string.cover_failed);
                    return;
                }
                cover = encoded;
                showCover();
            });
    private final ActivityResultLauncher<Intent> groupPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    DatabaseReference room = CloudGroups.room(result.getData());
                    if (room != null) share(room);
                }
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (isFinishing()) return;
        ScreenLayout.showPage(this, R.layout.activity_scan_article, getString(R.string.scan_article));
        title = findViewById(R.id.scanTitle);
        articleText = findViewById(R.id.scanText);
        status = findViewById(R.id.scanStatus);
        draft = getSharedPreferences("scan_draft_" + currentUid, MODE_PRIVATE);
        title.setText(draft.getString("title", ""));
        articleText.setText(draft.getString("text", ""));
        if (state != null && state.getString("cameraPhoto") != null) {
            cameraPhoto = Uri.parse(state.getString("cameraPhoto"));
        }
        tagGroup = findViewById(R.id.scanTag);
        kindGroup = findViewById(R.id.scanTagKind);
        realmGroup = findViewById(R.id.scanRealm);
        ArticleTag saved = ArticleTag.find(draft.getString("tag", null));
        boolean beneath = saved != null ? saved.beneath : Realm.beneath(this);
        realmGroup.check(beneath ? R.id.realmBeneath : R.id.realmSurface);
        rebuildTags(beneath, saved);
        realmGroup.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) rebuildTags(id == R.id.realmBeneath, null);
        });
        tagGroup.setOnCheckedStateChangeListener((group, ids) -> showKinds());
        ChipGroup worldGroup = findViewById(R.id.scanWorld);
        for (World world : World.values()) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_interest_chip, worldGroup, false);
            chip.setId(View.generateViewId());
            chip.setText(world.emoji + " " + world.title);
            chip.setTag(world.id);
            worldGroup.addView(chip);
            if (world == World.PARALLEL) worldGroup.check(chip.getId());
        }
        attachLocation = findViewById(R.id.scanAttachLocation);
        attachLocation.setChecked(draft.getBoolean("attach_location", true));
        attachLocation.setOnCheckedChangeListener((box, checked) -> {
            draft.edit().putBoolean("attach_location", checked).apply();
            if (checked && !LocationHelper.hasPermission(this)) locationPermission.launch(LocationHelper.PERMISSIONS);
        });
        if (attachLocation.isChecked() && !LocationHelper.hasPermission(this)) {
            locationPermission.launch(LocationHelper.PERMISSIONS);
        }
        pinLat = draft.contains("pin_lat") ? Double.longBitsToDouble(draft.getLong("pin_lat", 0)) : null;
        pinLon = draft.contains("pin_lon") ? Double.longBitsToDouble(draft.getLong("pin_lon", 0)) : null;
        pinLabel = draft.getString("pin_label", "");
        showPin();
        findViewById(R.id.scanPin).setOnClickListener(view -> {
            Intent pick = new Intent(this, PinPickerActivity.class);
            if (pinLat != null && pinLon != null) {
                pick.putExtra(PinPickerActivity.EXTRA_LAT, pinLat).putExtra(PinPickerActivity.EXTRA_LON, pinLon);
            }
            pinPicker.launch(pick);
        });
        findViewById(R.id.scanCamera).setOnClickListener(view -> takePhoto());
        findViewById(R.id.scanImport).setOnClickListener(view -> {
            try {
                imagePicker.launch("image/*");
            } catch (ActivityNotFoundException exception) {
                status.setText(R.string.scan_photo_failed);
            }
        });
        findViewById(R.id.scanCover).setOnClickListener(view -> {
            try {
                coverPicker.launch("image/*");
            } catch (ActivityNotFoundException exception) {
                status.setText(R.string.cover_failed);
            }
        });
        findViewById(R.id.scanCoverRemove).setOnClickListener(view -> {
            cover = null;
            showCover();
        });
        if (state != null) cover = state.getString("cover");
        showCover();
        findViewById(R.id.scanShare).setOnClickListener(view -> {
            if (!validDraft()) return;
            DatabaseReference room = CloudGroups.room(getIntent());
            if (room != null) share(room);
            else groupPicker.launch(new Intent(this, CloudGroupsActivity.class)
                    .putExtra(CloudGroupsActivity.PICK_GROUP, true));
        });
        findViewById(R.id.scanClear).setOnClickListener(view ->
                new MaterialAlertDialogBuilder(this).setMessage(R.string.scan_clear_confirm)
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_done, (dialog, choice) -> {
                            title.setText("");
                            articleText.setText("");
                            pinLat = null;
                            pinLon = null;
                            pinLabel = "";
                            cover = null;
                            showCover();
                            showPin();
                            status.setText(R.string.scan_help);
                            saveDraft();
                        }).show());
    }

    private void showCover() {
        android.graphics.Bitmap bitmap = Covers.decode(cover);
        findViewById(R.id.scanCoverBox).setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
        ((android.widget.ImageView) findViewById(R.id.scanCoverPreview)).setImageBitmap(bitmap);
    }

    private void takePhoto() {
        try {
            File folder = new File(getCacheDir(), "article-photos");
            if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Unable to create photo folder");
            File file = File.createTempFile("article-", ".jpg", folder);
            cameraPhoto = FileProvider.getUriForFile(this, getPackageName() + ".photos", file);
            camera.launch(cameraPhoto);
        } catch (IOException | ActivityNotFoundException exception) {
            if (cameraPhoto != null) getContentResolver().delete(cameraPhoto, null, null);
            cameraPhoto = null;
            status.setText(R.string.scan_photo_failed);
        }
    }

    private void recognize(Uri uri, boolean removePhoto) {
        status.setText(R.string.scan_running);
        setRecognizing(true);
        try {
            if (recognizer == null) recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            recognizer.process(InputImage.fromFilePath(this, uri)).addOnCompleteListener(task -> {
                if (removePhoto) getContentResolver().delete(uri, null, null);
                if (isDestroyed() || isFinishing()) return;
                setRecognizing(false);
                if (!task.isSuccessful() || task.getResult().getText().trim().isEmpty()) {
                    status.setText(R.string.scan_text_failed);
                    return;
                }
                String text = task.getResult().getText().trim();
                int remaining = CloudGroups.ARTICLE_LIMIT - articleText.length();
                if (text.length() + (articleText.length() == 0 ? 0 : 2) > remaining) {
                    status.setText(R.string.scan_text_limit);
                    return;
                }
                if (title.length() == 0) {
                    String firstLine = text.split("\\R", 2)[0];
                    title.setText(firstLine.substring(0, Math.min(firstLine.length(), CloudGroups.TITLE_LIMIT)));
                }
                if (articleText.length() != 0) articleText.append("\n\n");
                articleText.append(text);
                status.setText(R.string.scan_review);
                saveDraft();
            });
        } catch (IOException exception) {
            if (removePhoto) getContentResolver().delete(uri, null, null);
            setRecognizing(false);
            status.setText(R.string.scan_photo_failed);
        }
    }

    private void setRecognizing(boolean active) {
        recognizing = active;
        findViewById(R.id.scanProgress).setVisibility(active ? android.view.View.VISIBLE : android.view.View.GONE);
        findViewById(R.id.scanCamera).setEnabled(!active);
        findViewById(R.id.scanImport).setEnabled(!active);
        findViewById(R.id.scanShare).setEnabled(!active);
        findViewById(R.id.scanClear).setEnabled(!active);
    }

    private boolean validDraft() {
        if (recognizing) return false;
        if (title.getText().toString().trim().isEmpty()) {
            title.setError(getString(R.string.cloud_required));
            return false;
        }
        if (articleText.getText().toString().trim().isEmpty()) {
            articleText.setError(getString(R.string.cloud_required));
            return false;
        }
        return true;
    }

    private void share(DatabaseReference room) {
        if (!validDraft()) return;
        Map<String, Object> value = CloudGroups.entry(currentUid, articleText.getText().toString().trim());
        value.put("title", title.getText().toString().trim());
        value.put("tag", selectedTag());
        if (realmGroup.getCheckedButtonId() == R.id.realmBeneath) {
            String world = chipKey(findViewById(R.id.scanWorld));
            if (world != null) value.put("world", world);
        }
        if (pinLat != null && pinLon != null) {
            // A pin the author placed wins over the phone's position.
            value.put("geo", geo(pinLat, pinLon));
            if (!pinLabel.isEmpty()) value.put("location", pinLabel);
            publish(room, value);
            return;
        }
        if (!attachLocation.isChecked() || !LocationHelper.hasPermission(this)) {
            publish(room, value);
            return;
        }
        // Add where the article was posted from; a missing position never blocks the share.
        View shareButton = findViewById(R.id.scanShare);
        shareButton.setEnabled(false);
        status.setText(R.string.scan_locating);
        LocationHelper.findPlace(this, place -> {
            if (isFinishing()) return;
            String label = place == null ? "" : place.fullLabel();
            if (!label.isEmpty()) value.put("location", label);
            // The phone's position is rounded to about a kilometre before it is shared.
            if (place != null) value.put("geo", geo(Math.round(place.lat * 100) / 100.0, Math.round(place.lon * 100) / 100.0));
            publish(room, value);
        });
    }

    private void addTagChips(ChipGroup group, ArticleTag[] tags, ArticleTag selected) {
        for (ArticleTag tag : tags) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_interest_chip, group, false);
            chip.setId(View.generateViewId());
            chip.setText(group == kindGroup && tag == ArticleTag.NEWS ? getString(R.string.tag_general) : getString(tag.labelRes));
            chip.setTag(tag.key);
            group.addView(chip);
            if (tag == selected) group.check(chip.getId());
        }
        if (group.getCheckedChipId() == View.NO_ID) group.check(group.getChildAt(0).getId());
    }

    /** Fills the tag chips for the chosen realm. The News sub-categories exist only on the Surface. */
    private void rebuildTags(boolean beneath, ArticleTag selected) {
        tagGroup.removeAllViews();
        kindGroup.removeAllViews();
        findViewById(R.id.scanWorldBox).setVisibility(beneath ? View.VISIBLE : View.GONE);
        ArticleTag top = selected == null ? null : selected.news ? ArticleTag.NEWS : selected;
        addTagChips(tagGroup, ArticleTag.top(beneath), top != null && top.beneath == beneath ? top : null);
        addTagChips(kindGroup, ArticleTag.NEWS_KINDS,
                selected != null && selected.news ? selected : ArticleTag.NEWS);
        showKinds();
    }

    private void showKinds() {
        boolean beneath = realmGroup.getCheckedButtonId() == R.id.realmBeneath;
        kindGroup.setVisibility(!beneath && ArticleTag.NEWS.key.equals(chipKey(tagGroup))
                ? View.VISIBLE : View.GONE);
    }

    private String chipKey(ChipGroup group) {
        Chip chip = findViewById(group.getCheckedChipId());
        return chip == null ? ArticleTag.NEWS.key : (String) chip.getTag();
    }

    private String selectedTag() {
        String top = chipKey(tagGroup);
        boolean beneath = realmGroup.getCheckedButtonId() == R.id.realmBeneath;
        return !beneath && ArticleTag.NEWS.key.equals(top) ? chipKey(kindGroup) : top;
    }

    private static Map<String, Object> geo(double lat, double lon) {
        Map<String, Object> geo = new java.util.HashMap<>();
        geo.put("lat", lat);
        geo.put("lon", lon);
        return geo;
    }

    private void showPin() {
        TextView label = findViewById(R.id.scanPinLabel);
        boolean has = pinLat != null && pinLon != null;
        label.setVisibility(has ? View.VISIBLE : View.GONE);
        label.setText(getString(R.string.pin_chosen, pinLabel.isEmpty() ? getString(R.string.pin_unnamed) : pinLabel));
    }

    private void publish(DatabaseReference room, Map<String, Object> value) {
        DatabaseReference article = room.child("articles").push();
        article.setValue(value, this::writeResult);
        if (cover != null) room.child("images").child(article.getKey()).setValue(cover, this::writeResult);
        startActivity(CloudGroups.address(new Intent(this, ScannedArticleActivity.class), room)
                .putExtra(CloudGroups.ARTICLE, article.getKey()));
        finish();
    }

    @Override
    protected void onPause() {
        if (draft != null) saveDraft();
        super.onPause();
    }

    private void saveDraft() {
        SharedPreferences.Editor editor = draft.edit();
        if (pinLat != null && pinLon != null) {
            editor.putLong("pin_lat", Double.doubleToRawLongBits(pinLat))
                    .putLong("pin_lon", Double.doubleToRawLongBits(pinLon)).putString("pin_label", pinLabel);
        } else {
            editor.remove("pin_lat").remove("pin_lon").remove("pin_label");
        }
        editor.apply();
        draft.edit().putString("tag", selectedTag()).putString("title", title.getText().toString())
                .putString("text", articleText.getText().toString()).apply();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        if (cameraPhoto != null) state.putString("cameraPhoto", cameraPhoto.toString());
        if (cover != null) state.putString("cover", cover);
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) recognizer.close();
        super.onDestroy();
    }
}
