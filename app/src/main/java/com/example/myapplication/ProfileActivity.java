package com.example.myapplication;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.List;

public class ProfileActivity extends SignedInActivity {
    static final String EXTRA_UID = "profile_uid";
    private String targetUid;
    private String username;
    private Button blockButton;
    private LinearLayout articlesView;
    private com.google.android.material.materialswitch.MaterialSwitch pendingVisible;
    private final androidx.activity.result.ActivityResultLauncher<String[]> nearbyPermission =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .RequestMultiplePermissions(), granted -> {
                if (pendingVisible == null) return;
                if (LocationHelper.hasPermission(this)) publishNearby(pendingVisible);
                else pendingVisible.setChecked(false);
            });
    private com.google.firebase.database.DatabaseReference likesRef;
    private ValueEventListener likesListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        targetUid = getIntent().getStringExtra(EXTRA_UID);
        boolean profileTab = targetUid == null;
        if (profileTab) {
            targetUid = currentUid;
            ScreenLayout.showTab(this, R.layout.activity_profile, R.id.navProfile);
        } else {
            ScreenLayout.showPage(this, R.layout.activity_profile, getString(R.string.profile_title));
        }

        try (Cursor cursor = db.getUser(targetUid)) {
            if (!cursor.moveToFirst()) {
                showMessage(getString(R.string.profile_unavailable));
                finish();
                return;
            }
            ContactAdapter.Contact user = new ContactAdapter.Contact(cursor);
            TextView name = findViewById(R.id.tvUserName);
            name.setText(user.name);
            username = user.username;
            TextView initial = findViewById(R.id.profileInitial);
            initial.setText(ContactAdapter.initial(user.name));
            TextView handle = findViewById(R.id.profileUsername);
            handle.setText(getString(R.string.username_handle, username));
        }

        blockButton = findViewById(R.id.blockUser);
        articlesView = findViewById(R.id.recentArticles);
        View signOutButton = findViewById(R.id.signOut);
        signOutButton.setVisibility(profileTab ? View.VISIBLE : View.GONE);
        signOutButton.setOnClickListener(view -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, WelcomePage.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
        if (profileTab) {
            findViewById(R.id.settingsSection).setVisibility(View.VISIBLE);
            buildThemeSwatches();
            setUpNearbySwitch();
        }
        watchLikes();
        View deleteButton = findViewById(R.id.deleteAccount);
        deleteButton.setVisibility(profileTab ? View.VISIBLE : View.GONE);
        deleteButton.setOnClickListener(view -> confirmDeleteAccount());
        blockButton.setOnClickListener(view -> confirmBlockChange());
    }

    /** Counts the "Interested" taps on this user's shared articles. Rankings by rating are gone. */
    private void watchLikes() {
        TextView likes = findViewById(R.id.likesCount);
        likesRef = FirebaseDatabase.getInstance().getReference("articleLikes").child(targetUid);
        likesListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                long total = 0;
                for (DataSnapshot article : snapshot.getChildren()) total += article.getChildrenCount();
                likes.setText(getResources().getQuantityString(R.plurals.profile_likes, (int) total, (int) total));
            }

            @Override
            public void onCancelled(DatabaseError error) {
                likes.setText(R.string.profile_likes_unavailable);
            }
        };
        likesRef.addValueEventListener(likesListener);
    }

    @Override
    protected void onDestroy() {
        if (likesRef != null && likesListener != null) likesRef.removeEventListener(likesListener);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing()) refresh();
    }

    private void refresh() {
        boolean peer = !currentUid.equals(targetUid);
        boolean blockedByMe = peer && db.isBlockedBy(currentUid, targetUid);
        boolean blockActive = peer && db.hasBlockBetween(currentUid, targetUid);
        blockButton.setVisibility(peer ? View.VISIBLE : View.GONE);
        blockButton.setText(blockedByMe ? getString(R.string.unblock_user) : getString(R.string.block_user));
        articlesView.removeAllViews();
        if (blockActive) {
            addArticleStatus(getString(R.string.articles_blocked));
            return;
        }
        List<SavedArticle> articles = SavedArticle.load(db, targetUid);
        if (articles.isEmpty()) addArticleStatus(getString(R.string.no_saved_articles));
        for (SavedArticle article : articles) {
            Button row = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            row.setText(article.title);
            row.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            row.setOnClickListener(view -> article.open(this));
            articlesView.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    private void addArticleStatus(String message) {
        TextView status = new TextView(this);
        status.setText(message);
        articlesView.addView(status);
    }

    private void confirmBlockChange() {
        boolean blocked = db.isBlockedBy(currentUid, targetUid);
        String action = blocked ? getString(R.string.action_unblock) : getString(R.string.action_block);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(blocked ? R.string.unblock_prompt : R.string.block_prompt, username))
                .setMessage(blocked ? getString(R.string.unblock_explanation)
                        : getString(R.string.block_explanation))
                .setPositiveButton(action, (dialog, item) -> {
                    if (blocked) db.unblockUser(currentUid, targetUid);
                    else db.blockUser(currentUid, targetUid);
                    refresh();
                })
                .setNegativeButton(getString(R.string.action_cancel), null)
                .show();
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

    private void confirmDeleteAccount() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_account_title)
                .setMessage(R.string.delete_account_message)
                .setPositiveButton(R.string.delete_account_continue, (dialog, item) -> askPassword())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** Firebase only deletes an account that signed in recently, so the password is asked again. */
    private void askPassword() {
        EditText password = new EditText(this);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setHint(R.string.password);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(password);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_account_password)
                .setView(box)
                .setPositiveButton(R.string.delete_account_confirm, (dialog, item) ->
                        deleteAccount(password.getText().toString()))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void deleteAccount(String password) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null || password.isEmpty()) {
            showMessage(getString(R.string.delete_account_failed));
            return;
        }
        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), password);
        user.reauthenticate(credential).addOnCompleteListener(this, auth -> {
            if (!auth.isSuccessful()) {
                showMessage(getString(R.string.delete_account_wrong_password));
                return;
            }
            String uid = user.getUid();
            NearbyPresence.hide(this, uid);
            // The user's own room listings go first: once the account is gone the rules would refuse it.
            FirebaseDatabase.getInstance().getReference("groupDirectory").child(uid).child(uid)
                    .removeValue().addOnCompleteListener(cleanup -> user.delete()
                            .addOnCompleteListener(this, deleted -> {
                                if (!deleted.isSuccessful()) {
                                    showMessage(getString(R.string.delete_account_failed));
                                    return;
                                }
                                db.deleteUser(uid);
                                for (String name : new String[]{"cloud_links_", "news_preferences_", "scan_draft_"}) {
                                    getSharedPreferences(name + uid, MODE_PRIVATE).edit().clear().apply();
                                }
                                showMessage(getString(R.string.delete_account_done));
                                startActivity(new Intent(this, WelcomePage.class)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                            }));
        });
    }
}
