package com.example.myapplication;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.util.List;

public class ProfileActivity extends SignedInActivity {
    static final String EXTRA_UID = "profile_uid";
    private String targetUid;
    private String username;
    private Button rateButton;
    private Button blockButton;
    private LinearLayout articlesView;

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

        rateButton = findViewById(R.id.rateUser);
        blockButton = findViewById(R.id.blockUser);
        articlesView = findViewById(R.id.recentArticles);
        View signOutButton = findViewById(R.id.signOut);
        signOutButton.setVisibility(profileTab ? View.VISIBLE : View.GONE);
        signOutButton.setOnClickListener(view -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, WelcomePage.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
        View deleteButton = findViewById(R.id.deleteAccount);
        deleteButton.setVisibility(profileTab ? View.VISIBLE : View.GONE);
        deleteButton.setOnClickListener(view -> confirmDeleteAccount());
        rateButton.setOnClickListener(view -> showRatingDialog());
        blockButton.setOnClickListener(view -> confirmBlockChange());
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
        double rating = db.getAverageRating(targetUid);
        RatingBar ratingBar = findViewById(R.id.ratingBarUser);
        ratingBar.setRating((float) rating);
        TextView average = findViewById(R.id.averageRating);
        average.setText(rating == 0 ? getString(R.string.no_ratings)
                : getString(R.string.average_rating, rating));

        rateButton.setVisibility(peer && !blockActive ? View.VISIBLE : View.GONE);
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

    private void showRatingDialog() {
        String[] values = new String[5];
        for (int i = 0; i < values.length; i++) {
            int stars = i + 1;
            values[i] = getResources().getQuantityString(R.plurals.rating_stars, stars, stars);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.rate_user_prompt, username))
                .setSingleChoiceItems(values, db.getUserRating(currentUid, targetUid) - 1, (dialog, item) -> {
                    try {
                        db.rateUser(currentUid, targetUid, item + 1);
                        refresh();
                    } catch (IllegalArgumentException exception) {
                        showMessage(exception.getMessage());
                    }
                    dialog.dismiss();
                })
                .setNegativeButton(getString(R.string.action_cancel), null)
                .show();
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
