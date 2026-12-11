package com.example.myapplication;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.text.InputType;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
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
        View editButton = findViewById(R.id.editProfile);
        editButton.setVisibility(profileTab ? View.VISIBLE : View.GONE);
        editButton.setOnClickListener(view -> showEditProfile());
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

    private void showEditProfile() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null) return;
        View form = getLayoutInflater().inflate(R.layout.dialog_edit_profile, null);
        EditText name = form.findViewById(R.id.editUsername);
        EditText email = form.findViewById(R.id.editEmail);
        name.setText(username);
        email.setText(user.getEmail());
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_profile)
                .setView(form)
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .show();
        // Keep the dialog open on errors: replace the default dismiss-on-click.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> saveProfile(dialog, form, user));
    }

    private void saveProfile(AlertDialog dialog, View form, FirebaseUser user) {
        TextInputLayout nameField = form.findViewById(R.id.editUsernameField);
        TextInputLayout emailField = form.findViewById(R.id.editEmailField);
        TextInputLayout newPasswordField = form.findViewById(R.id.editNewPasswordField);
        TextInputLayout currentField = form.findViewById(R.id.editCurrentPasswordField);
        for (TextInputLayout field : new TextInputLayout[]{nameField, emailField, newPasswordField, currentField}) {
            field.setError(null);
        }
        String newName = text(form, R.id.editUsername).trim();
        String newEmail = text(form, R.id.editEmail).trim();
        String newPassword = text(form, R.id.editNewPassword);
        String currentPassword = text(form, R.id.editCurrentPassword);
        boolean emailChanged = !newEmail.equalsIgnoreCase(user.getEmail());

        if (newName.isEmpty()) {
            nameField.setError(getString(R.string.username_required));
            return;
        }
        if (emailChanged && !Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
            emailField.setError(getString(R.string.invalid_email));
            return;
        }
        if (!newPassword.isEmpty()) {
            List<String> missing = Signup.missingPasswordRequirements(this, newPassword);
            if (!missing.isEmpty()) {
                newPasswordField.setError(getString(R.string.signup_password_missing, String.join(", ", missing)));
                return;
            }
        }
        boolean needsPassword = emailChanged || !newPassword.isEmpty();
        if (needsPassword && currentPassword.isEmpty()) {
            currentField.setError(getString(R.string.edit_profile_current_required));
            return;
        }
        if (!newName.equals(username)) {
            if (!db.updateUsername(currentUid, newName)) {
                nameField.setError(getString(R.string.edit_profile_username_taken));
                return;
            }
            username = newName;
            user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(newName).build());
        }
        if (!needsPassword) {
            finishProfileEdit(dialog, getString(R.string.edit_profile_saved));
            return;
        }

        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);
        user.reauthenticate(credential).addOnCompleteListener(this, auth -> {
            if (!auth.isSuccessful()) {
                currentField.setError(getString(R.string.delete_account_wrong_password));
                return;
            }
            Task<Void> passwordChange = newPassword.isEmpty() ? Tasks.forResult(null) : user.updatePassword(newPassword);
            passwordChange.continueWithTask(changed -> {
                if (!changed.isSuccessful()) throw changed.getException();
                // Firebase changes the address only after the user opens the link sent to it.
                return emailChanged ? user.verifyBeforeUpdateEmail(newEmail) : Tasks.forResult(null);
            }).addOnCompleteListener(this, done -> {
                if (!done.isSuccessful()) {
                    showMessage(getString(R.string.edit_profile_failed));
                    return;
                }
                finishProfileEdit(dialog, emailChanged
                        ? getString(R.string.edit_profile_email_sent, newEmail)
                        : getString(R.string.edit_profile_saved));
            });
        });
    }

    private void finishProfileEdit(AlertDialog dialog, String message) {
        dialog.dismiss();
        showMessage(message);
        recreate();
    }

    private static String text(View form, int id) {
        CharSequence value = ((EditText) form.findViewById(id)).getText();
        return value == null ? "" : value.toString();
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
