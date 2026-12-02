
package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class Signup extends AppCompatActivity {

    private static final String TAG = "SIGNUP";
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern UPPERCASE = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern SYMBOL = Pattern.compile("[\\p{P}\\p{S}]");

    private FirebaseAuth auth;
    private EditText usernameT, emailT, passwordT;
    private TextInputLayout passwordField;
    private Button signupButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        ScreenLayout.showPage(this, R.layout.activity_sign_in, null);

        auth = FirebaseAuth.getInstance();

        usernameT = findViewById(R.id.signUp_username);
        emailT = findViewById(R.id.signup_email);
        passwordT = findViewById(R.id.signup_password);
        passwordField = findViewById(R.id.signup_password_field);
        passwordField.setHelperText(getString(R.string.signup_password_requirements, MIN_PASSWORD_LENGTH));
        signupButton = findViewById(R.id.signup_button);

        TextView loginLink =
                findViewById(R.id.signup_login_link);

        signupButton.setOnClickListener(v -> signupUser());

        loginLink.setOnClickListener(v -> {
            startActivity(new Intent(Signup.this, Login.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
    }

    private void signupUser() {
        String username =
                usernameT.getText().toString().trim();
        String email =
                emailT.getText().toString().trim();
        String password =
                passwordT.getText().toString();

        if (username.isEmpty()) {
            usernameT.setError(getString(R.string.username_required));
            usernameT.requestFocus();
            return;
        }

        if (email.isEmpty() ||
                !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailT.setError(getString(R.string.invalid_email));
            emailT.requestFocus();
            return;
        }

        List<String> missing = missingPasswordRequirements(password);
        if (!missing.isEmpty()) {
            passwordField.setError(getString(R.string.signup_password_missing, String.join(", ", missing)));
            passwordT.requestFocus();
            return;
        }
        passwordField.setError(null);

        CheckBox disclosure = findViewById(R.id.signup_disclosure);
        if (!disclosure.isChecked()) {
            disclosure.requestFocus();
            Toast.makeText(this, R.string.disclosure_required, Toast.LENGTH_LONG).show();
            return;
        }
        getSharedPreferences("disclosure", MODE_PRIVATE).edit().putBoolean("accepted", true).apply();

        signupButton.setEnabled(false);
        signupButton.setText(getString(R.string.signup_in_progress));

        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {
                        signupButton.setEnabled(true);
                        signupButton.setText(getString(R.string.action_create_account));

                        Log.w(TAG, "Signup failed",
                                task.getException());

                        Toast.makeText(
                                Signup.this,
                                getString(R.string.signup_failed,
                                        (task.getException() != null
                                                ? task.getException().getMessage()
                                                : getString(R.string.unknown_error))),
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    FirebaseUser user = auth.getCurrentUser();

                    if (user == null) {
                        signupButton.setEnabled(true);
                        signupButton.setText(getString(R.string.action_create_account));
                        Toast.makeText(this,
                                getString(R.string.signup_user_unavailable),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    UserProfileChangeRequest profile =
                            new UserProfileChangeRequest.Builder()
                                    .setDisplayName(username)
                                    .build();

                    user.updateProfile(profile)
                            .addOnCompleteListener(profileTask -> {
                                if (!profileTask.isSuccessful()) {
                                    Log.w(TAG,
                                            "Could not save display name",
                                            profileTask.getException());
                                    Toast.makeText(
                                            Signup.this,
                                            getString(R.string.signup_display_name_failed),
                                            Toast.LENGTH_LONG
                                    ).show();
                                } else {
                                    Toast.makeText(
                                            Signup.this,
                                            getString(R.string.signup_success),
                                            Toast.LENGTH_SHORT
                                    ).show();
                                }

                                startActivity(new Intent(Signup.this, VerifyEmailActivity.class)
                                        .putExtra("send", true)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                                finish();
                            });
                });
    }

    private List<String> missingPasswordRequirements(String password) {
        List<String> missing = new ArrayList<>();
        if (password.codePointCount(0, password.length()) < MIN_PASSWORD_LENGTH) {
            missing.add(getString(R.string.signup_password_length, MIN_PASSWORD_LENGTH));
        }
        if (!UPPERCASE.matcher(password).find()) missing.add(getString(R.string.signup_password_uppercase));
        if (!LOWERCASE.matcher(password).find()) missing.add(getString(R.string.signup_password_lowercase));
        if (!DIGIT.matcher(password).find()) missing.add(getString(R.string.signup_password_digit));
        if (!SYMBOL.matcher(password).find()) missing.add(getString(R.string.signup_password_symbol));
        return missing;
    }

}
