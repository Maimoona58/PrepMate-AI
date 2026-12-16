
package com.example.prepmateai;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Initialize Firebase
        FirebaseApp.initializeApp(this);

        // Initialize App Check Debug Provider
        FirebaseAppCheck firebaseAppCheck =
                FirebaseAppCheck.getInstance();

        firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
        );

        // Set Splash Screen Layout
        setContentView(R.layout.activity_main);

        // Status Bar Styling
        getWindow().setStatusBarColor(
                Color.parseColor("#F7F5FC")
        );

        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        );

        // Navigation Bar Styling
        getWindow().setNavigationBarColor(
                Color.parseColor("#4936B5")
        );

        // Smooth Fade-in Animation
        View logoContainer = findViewById(R.id.logoContainer);

        logoContainer.setAlpha(0f);
        logoContainer.setScaleX(0.94f);
        logoContainer.setScaleY(0.94f);

        logoContainer.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(700)
                .start();

        // Open Welcome Screen After 2 Seconds
        new Handler(Looper.getMainLooper()).postDelayed(() -> {

            Intent intent = new Intent(
                    MainActivity.this,
                    WelcomeActivity.class
            );

            startActivity(intent);
            finish();

        }, 2000);
    }
}
