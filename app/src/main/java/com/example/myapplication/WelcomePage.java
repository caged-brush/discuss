package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class WelcomePage extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            startActivity(new Intent(this, ArticleBrowse.class));
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.welcome_page);

        findViewById(R.id.WelcomePage_Login).setOnClickListener(view ->
                startActivity(new Intent(this, Login.class)));
        findViewById(R.id.WelcomePage_SignUp).setOnClickListener(view ->
                startActivity(new Intent(this, Signup.class)));

        ScreenInsets.apply(findViewById(R.id.main));
    }
}
