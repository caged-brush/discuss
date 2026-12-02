package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/** Holds a new account here until its email address is confirmed through the link Firebase sends. */
public class VerifyEmailActivity extends AppCompatActivity {
    private static final String TAG = "VERIFY_EMAIL";

    private MaterialButton confirmed;
    private MaterialButton resend;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, Login.class));
            finish();
            return;
        }
        ScreenLayout.showPage(this, R.layout.activity_verify_email, null);
        TextView message = findViewById(R.id.verifyMessage);
        message.setText(getString(R.string.verify_email_message, user.getEmail()));
        confirmed = findViewById(R.id.verifyConfirmed);
        resend = findViewById(R.id.verifyResend);
        confirmed.setOnClickListener(view -> checkVerified(false));
        resend.setOnClickListener(view -> sendLink(user));
        findViewById(R.id.verifySignOut).setOnClickListener(view -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, WelcomePage.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
        if (savedInstanceState == null && getIntent().getBooleanExtra("send", false)) sendLink(user);
    }

    /** Reloads the account from Firebase, because the verified flag is cached on the phone. */
    private void checkVerified(boolean silent) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        confirmed.setEnabled(false);
        user.reload().addOnCompleteListener(this, task -> {
            confirmed.setEnabled(true);
            FirebaseUser fresh = FirebaseAuth.getInstance().getCurrentUser();
            if (task.isSuccessful() && fresh != null && fresh.isEmailVerified()) {
                startActivity(new Intent(this, ArticleBrowse.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                finish();
            } else if (!silent) {
                Toast.makeText(this, task.isSuccessful() ? R.string.verify_email_not_yet
                        : R.string.verify_email_check_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void sendLink(FirebaseUser user) {
        resend.setEnabled(false);
        user.sendEmailVerification().addOnCompleteListener(this, task -> {
            resend.setEnabled(true);
            if (!task.isSuccessful()) android.util.Log.w(TAG, "Could not send", task.getException());
            Toast.makeText(this, task.isSuccessful() ? R.string.verify_email_sent
                    : R.string.verify_email_send_failed, Toast.LENGTH_LONG).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The user usually comes back from the mail app, so check without waiting for a tap.
        if (confirmed != null) checkVerified(true);
    }
}
