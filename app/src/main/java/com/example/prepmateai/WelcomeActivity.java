
package com.example.prepmateai;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {

    Button btnGetStarted;
    TextView tvLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_welcome);

        btnGetStarted = findViewById(R.id.btnGetStarted);
        tvLogin = findViewById(R.id.tvLogin);

        btnGetStarted.setOnClickListener(v -> {
            Intent intent = new Intent(
                    WelcomeActivity.this,
                    SignupActivity.class
            );
            startActivity(intent);
        });

        tvLogin.setOnClickListener(v -> {
            Intent intent = new Intent(
                    WelcomeActivity.this,
                    LoginActivity.class
            );
            startActivity(intent);
        });
    }
}
