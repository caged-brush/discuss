package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

abstract class SignedInActivity extends AppCompatActivity {
    protected DBHandler db;
    protected String currentUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, Login.class));
            finish();
            return;
        }
        if (!user.isEmailVerified()) {
            startActivity(new Intent(this, VerifyEmailActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        currentUid = user.getUid();
        db = new DBHandler(this);
        db.ensureUser(currentUid, user.getDisplayName());
        publishName();
        EdgeToEdge.enable(this);
    }

    /** Shares this user's username so group members see a name instead of an id. */
    private void publishName() {
        String name = null;
        try (android.database.Cursor cursor = db.getUser(currentUid)) {
            if (cursor.moveToFirst()) name = cursor.getString(cursor.getColumnIndexOrThrow("username"));
        }
        if (name == null || name.isEmpty()) return;
        if (name.length() > 60) name = name.substring(0, 60);
        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("userNames")
                .child(currentUid).setValue(name);
    }

    static final String PREFS_NOTICES = "notices";
    static final String KEY_HIDE_NOTICES = "hide";
    private androidx.appcompat.app.AlertDialog notice;

    /**
     * Shows a notice as a pop-up that stays until the player closes it, with a "Don't show these again"
     * checkbox. Once that is ticked, notices fall back to a short toast. Settings can turn pop-ups back on.
     */
    protected void showMessage(String message) {
        if (isFinishing() || isDestroyed()) return;
        if (getSharedPreferences(PREFS_NOTICES, MODE_PRIVATE).getBoolean(KEY_HIDE_NOTICES, false)) {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            return;
        }
        if (notice != null && notice.isShowing()) notice.dismiss();
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        android.widget.TextView text = new android.widget.TextView(this);
        text.setText(message);
        text.setTextAppearance(R.style.TextAppearance_Discuss_Supporting);
        text.setTextSize(16);
        box.addView(text);
        com.google.android.material.checkbox.MaterialCheckBox again = new com.google.android.material.checkbox.MaterialCheckBox(this);
        again.setText(R.string.notice_dont_show);
        box.addView(again);
        notice = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setView(box)
                .setPositiveButton(R.string.action_done, (d, w) -> {
                    if (again.isChecked()) {
                        getSharedPreferences(PREFS_NOTICES, MODE_PRIVATE).edit().putBoolean(KEY_HIDE_NOTICES, true).apply();
                    }
                })
                .show();
    }

    @Override
    protected void onStop() {
        CloudSave.push(this, currentUid);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (db != null) {
            db.close();
        }
        super.onDestroy();
    }
}
