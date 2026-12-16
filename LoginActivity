package com.example.prepmateai;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends AppCompatActivity {

    EditText etEmail, etPassword;
    Button btnLogin, btnOffline;
    TextView tvSignup;

    FirebaseAuth mAuth;
    SharedPreferences preferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();

        preferences = getSharedPreferences(
                "PrepMatePrefs", MODE_PRIVATE
        );

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnOffline = findViewById(R.id.btnOffline);
        tvSignup = findViewById(R.id.tvSignup);

        btnLogin.setOnClickListener(v -> loginUser());

        btnOffline.setOnClickListener(v -> continueOffline());

        tvSignup.setOnClickListener(v -> {
            startActivity(new Intent(
                    LoginActivity.this,
                    SignupActivity.class
            ));
        });

        btnLogin.setOnLongClickListener(v -> {
            showForgotPasswordDialog();
            return true;
        });
    }

    private void loginUser() {

        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (email.isEmpty()) {
            etEmail.setError("Enter your email");
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Enter your password");
            return;
        }

        btnLogin.setEnabled(false);
        btnLogin.setText("Logging in...");

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    btnLogin.setEnabled(true);
                    btnLogin.setText("Login");

                    if (task.isSuccessful()) {

                        String uid = mAuth.getCurrentUser().getUid();

                        preferences.edit()
                                .putBoolean("offline_access", true)
                                .putString("offline_uid", uid)
                                .apply();

                        Toast.makeText(
                                this,
                                "Login Successful!",
                                Toast.LENGTH_SHORT
                        ).show();

                        openDashboard();

                    } else {
                        Toast.makeText(
                                this,
                                "Login failed. Check internet, email and password.",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void continueOffline() {

        boolean previouslyLoggedIn =
                preferences.getBoolean("offline_access", false);

        String savedUid =
                preferences.getString("offline_uid", "");

        if (previouslyLoggedIn && !savedUid.isEmpty()) {

            Toast.makeText(
                    this,
                    "Opening Offline Mode",
                    Toast.LENGTH_SHORT
            ).show();

            openDashboard();

        } else {
            Toast.makeText(
                    this,
                    "Please login online at least once first.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openDashboard() {

        Intent intent = new Intent(
                LoginActivity.this,
                DashboardActivity.class
        );

        startActivity(intent);
        finish();
    }

    private void showForgotPasswordDialog() {

        EditText emailInput = new EditText(this);

        emailInput.setInputType(
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );

        emailInput.setHint("Enter your registered email");

        emailInput.setText(
                etEmail.getText().toString().trim()
        );

        new AlertDialog.Builder(this)
                .setTitle("Forgot Password")
                .setMessage("Enter your registered email address.")
                .setView(emailInput)
                .setPositiveButton("Send Reset Link", (dialog, which) -> {

                    String email = emailInput.getText()
                            .toString().trim();

                    if (!android.util.Patterns.EMAIL_ADDRESS
                            .matcher(email).matches()) {

                        Toast.makeText(
                                this,
                                "Enter a valid email",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    mAuth.sendPasswordResetEmail(email)
                            .addOnCompleteListener(task -> {

                                if (task.isSuccessful()) {
                                    Toast.makeText(
                                            this,
                                            "Reset email sent. Check your inbox.",
                                            Toast.LENGTH_LONG
                                    ).show();
                                } else {
                                    Toast.makeText(
                                            this,
                                            "Unable to send reset email.",
                                            Toast.LENGTH_LONG
                                    ).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
