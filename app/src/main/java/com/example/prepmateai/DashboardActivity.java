
package com.example.prepmateai;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

public class DashboardActivity extends AppCompatActivity {

    // TEXT VIEWS

    private TextView tvWelcome;
    private TextView tvTotalNotes;
    private TextView tvQuizzes;
    private TextView tvTasks;
    private TextView tvAverage;

    // DASHBOARD BUTTONS

    private View cardAI;
    private View btnAIAssistant;
    private View btnNotes;
    private View btnQuiz;
    private View btnPlanner;

    private View btnProfile;
    private View btnViewAll;

    // BOTTOM NAVIGATION

    private View navHome;
    private View navNotes;
    private View navPlanner;
    private View navProfile;

    // FIREBASE

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private ListenerRegistration notesListener;
    private ListenerRegistration quizListener;
    private ListenerRegistration tasksListener;

    // ON CREATE

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        initializeViews();

        loadUserName();

        setupClickListeners();
    }

    // ON START

    @Override
    protected void onStart() {
        super.onStart();

        loadOverviewData();
    }

    // ON STOP

    @Override
    protected void onStop() {
        super.onStop();

        removeFirestoreListeners();
    }

    // INITIALIZE VIEWS

    private void initializeViews() {

        tvWelcome = findViewById(R.id.tvWelcome);

        tvTotalNotes = findViewById(R.id.tvTotalNotes);
        tvQuizzes = findViewById(R.id.tvQuizzes);
        tvTasks = findViewById(R.id.tvTasks);
        tvAverage = findViewById(R.id.tvAverage);

        cardAI = findViewById(R.id.cardAI);
        btnAIAssistant = findViewById(R.id.btnAIAssistant);
        btnNotes = findViewById(R.id.btnNotes);
        btnQuiz = findViewById(R.id.btnQuiz);
        btnPlanner = findViewById(R.id.btnPlanner);

        btnProfile = findViewById(R.id.btnProfile);
        btnViewAll = findViewById(R.id.btnViewAll);

        navHome = findViewById(R.id.navHome);
        navNotes = findViewById(R.id.navNotes);
        navPlanner = findViewById(R.id.navPlanner);
        navProfile = findViewById(R.id.navProfile);
    }

    // LOAD USER NAME

    private void loadUserName() {

        FirebaseUser user = auth.getCurrentUser();

        if (user != null) {

            String name = user.getDisplayName();

            if (name == null || name.trim().isEmpty()) {

                String email = user.getEmail();

                if (email != null && email.contains("@")) {

                    name = email.substring(0, email.indexOf("@"));

                } else {

                    name = "Student";
                }
            }

            tvWelcome.setText("Hello, " + name + "!");
        }
    }

    // LOAD DASHBOARD OVERVIEW

    private void loadOverviewData() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {

            tvTotalNotes.setText("0");
            tvQuizzes.setText("0");
            tvTasks.setText("0");
            tvAverage.setText("0%");

            return;
        }

        String uid = user.getUid();

        // TOTAL NOTES

        notesListener = db.collection("users")
                .document(uid)
                .collection("notes")
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {
                        showMessage("Could not load notes count.");
                        return;
                    }

                    if (snapshots != null) {

                        tvTotalNotes.setText(
                                String.valueOf(snapshots.size())
                        );
                    }
                });

        // QUIZ COUNT AND AVERAGE

        quizListener = db.collection("users")
                .document(uid)
                .collection("quizResults")
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {
                        showMessage("Could not load quiz statistics.");
                        return;
                    }

                    if (snapshots != null) {
                        updateQuizOverview(snapshots);
                    }
                });

        // TOTAL STUDY TASKS

        tasksListener = db.collection("users")
                .document(uid)
                .collection("studyTasks")
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {
                        showMessage("Could not load study tasks.");
                        return;
                    }

                    if (snapshots != null) {

                        tvTasks.setText(
                                String.valueOf(snapshots.size())
                        );
                    }
                });
    }

    // UPDATE QUIZ OVERVIEW

    private void updateQuizOverview(QuerySnapshot snapshots) {

        int totalQuizzes = snapshots.size();

        tvQuizzes.setText(String.valueOf(totalQuizzes));

        if (totalQuizzes == 0) {

            tvAverage.setText("0%");
            return;
        }

        double totalPercentage = 0;
        int validScores = 0;

        for (com.google.firebase.firestore.DocumentSnapshot document
                : snapshots.getDocuments()) {

            Number percentage =
                    (Number) document.get("percentage");

            if (percentage != null) {

                totalPercentage += percentage.doubleValue();
                validScores++;
            }
        }

        if (validScores > 0) {

            int average = (int) Math.round(
                    totalPercentage / validScores
            );

            tvAverage.setText(average + "%");

        } else {

            tvAverage.setText("0%");
        }
    }

    // REMOVE FIRESTORE LISTENERS

    private void removeFirestoreListeners() {

        if (notesListener != null) {

            notesListener.remove();
            notesListener = null;
        }

        if (quizListener != null) {

            quizListener.remove();
            quizListener = null;
        }

        if (tasksListener != null) {

            tasksListener.remove();
            tasksListener = null;
        }
    }

    // NAVIGATION LISTENERS

    private void setupClickListeners() {

        // AI ASSISTANT

        cardAI.setOnClickListener(v ->
                openAIAssistant());

        btnAIAssistant.setOnClickListener(v ->
                openAIAssistant());

        // NOTES

        btnNotes.setOnClickListener(v ->
                openNotes());

        navNotes.setOnClickListener(v ->
                openNotes());

        // QUIZ

        btnQuiz.setOnClickListener(v ->
                openQuiz());

        // STUDY PLANNER

        btnPlanner.setOnClickListener(v ->
                openStudyPlanner());

        navPlanner.setOnClickListener(v ->
                openStudyPlanner());

        btnViewAll.setOnClickListener(v ->
                openStudyPlanner());

        // PROFILE BUTTON

        btnProfile.setOnClickListener(v ->
                openProfile());

        // PROFILE BOTTOM NAVIGATION

        navProfile.setOnClickListener(v ->
                openProfile());

        // HOME

        navHome.setOnClickListener(v ->
                showMessage("You are already on Home."));
    }

    // OPEN AI ASSISTANT

    private void openAIAssistant() {

        startActivity(new Intent(
                DashboardActivity.this,
                AIAssistantActivity.class
        ));
    }

    // OPEN NOTES

    private void openNotes() {

        startActivity(new Intent(
                DashboardActivity.this,
                NotesActivity.class
        ));
    }

    // OPEN QUIZ

    private void openQuiz() {

        startActivity(new Intent(
                DashboardActivity.this,
                QuizActivity.class
        ));
    }

    // OPEN STUDY PLANNER

    private void openStudyPlanner() {

        startActivity(new Intent(
                DashboardActivity.this,
                StudyPlannerActivity.class
        ));
    }

    // OPEN PROFILE

    private void openProfile() {

        Intent intent = new Intent(
                DashboardActivity.this,
                ProfileActivity.class
        );

        startActivity(intent);
    }

    // SHOW MESSAGE

    private void showMessage(String message) {

        Toast.makeText(
                DashboardActivity.this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
