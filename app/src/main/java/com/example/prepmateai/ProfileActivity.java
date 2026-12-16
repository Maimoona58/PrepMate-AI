
package com.example.prepmateai;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvProfileName, tvProfileEmail, tvMemberSince;
    private TextView tvProfileNotes, tvProfileQuizzes, tvProfileTasks;

    private Button btnLogout;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Initialize views
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvMemberSince = findViewById(R.id.tvMemberSince);

        tvProfileNotes = findViewById(R.id.tvProfileNotes);
        tvProfileQuizzes = findViewById(R.id.tvProfileQuizzes);
        tvProfileTasks = findViewById(R.id.tvProfileTasks);

        btnLogout = findViewById(R.id.btnLogout);

        loadProfile();
        loadStatistics();

        btnLogout.setOnClickListener(v -> logout());
    }

    // =====================================
    // LOAD USER PROFILE
    // =====================================

    private void loadProfile() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            logout();
            return;
        }

        String name = user.getDisplayName();

        if (name == null || name.trim().isEmpty()) {
            String email = user.getEmail();

            if (email != null && email.contains("@")) {
                name = email.substring(0, email.indexOf("@"));
            } else {
                name = "Student";
            }
        }

        tvProfileName.setText(name);
        tvProfileEmail.setText(
                user.getEmail() != null ? user.getEmail() : "No email available"
        );

        if (user.getMetadata() != null
                && user.getMetadata().getCreationTimestamp() > 0) {

            java.text.SimpleDateFormat formatter =
                    new java.text.SimpleDateFormat(
                            "dd MMM yyyy",
                            java.util.Locale.getDefault()
                    );

            String date = formatter.format(
                    new java.util.Date(
                            user.getMetadata().getCreationTimestamp()
                    )
            );

            tvMemberSince.setText("Member since " + date);

        } else {
            tvMemberSince.setText("PrepMate AI Member");
        }
    }

    // =====================================
    // LOAD LEARNING STATISTICS
    // =====================================

    private void loadStatistics() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) return;

        String uid = user.getUid();

        // Total Notes
        db.collection("users")
                .document(uid)
                .collection("notes")
                .get()
                .addOnSuccessListener(snapshot ->
                        tvProfileNotes.setText(
                                String.valueOf(snapshot.size())
                        )
                )
                .addOnFailureListener(e ->
                        tvProfileNotes.setText("0")
                );

        // Total Quizzes
        db.collection("users")
                .document(uid)
                .collection("quizResults")
                .get()
                .addOnSuccessListener(snapshot ->
                        tvProfileQuizzes.setText(
                                String.valueOf(snapshot.size())
                        )
                )
                .addOnFailureListener(e ->
                        tvProfileQuizzes.setText("0")
                );

        // Total Study Tasks
        db.collection("users")
                .document(uid)
                .collection("studyTasks")
                .get()
                .addOnSuccessListener(snapshot ->
                        tvProfileTasks.setText(
                                String.valueOf(snapshot.size())
                        )
                )
                .addOnFailureListener(e ->
                        tvProfileTasks.setText("0")
                );
    }

    // =====================================
    // LOGOUT
    // =====================================

    private void logout() {

        auth.signOut();

        Toast.makeText(
                this,
                "Logged out successfully!",
                Toast.LENGTH_SHORT
        ).show();

        android.content.Intent intent =
                new android.content.Intent(
                        ProfileActivity.this,
                        LoginActivity.class
                );

        intent.setFlags(
                android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
