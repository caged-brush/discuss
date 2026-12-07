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

    protected void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (db != null) {
            db.close();
        }
        super.onDestroy();
    }
}
