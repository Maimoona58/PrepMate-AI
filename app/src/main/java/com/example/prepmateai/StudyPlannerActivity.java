
package com.example.prepmateai;

import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class StudyPlannerActivity extends AppCompatActivity {

    private EditText etTaskTitle, etSubject;
    private Button btnSelectDate, btnAddTask;
    private TextView tvEmptyTasks;
    private LinearLayout tasksContainer;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private String selectedDate = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_study_planner);

        // Initialize views
        etTaskTitle = findViewById(R.id.etTaskTitle);
        etSubject = findViewById(R.id.etSubject);
        btnSelectDate = findViewById(R.id.btnSelectDate);
        btnAddTask = findViewById(R.id.btnAddTask);
        tvEmptyTasks = findViewById(R.id.tvEmptyTasks);
        tasksContainer = findViewById(R.id.tasksContainer);

        // Initialize Firebase
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Button listeners
        btnSelectDate.setOnClickListener(v -> openDatePicker());
        btnAddTask.setOnClickListener(v -> addTask());

        // Load saved tasks
        loadTasks();
    }

    // Select deadline
    private void openDatePicker() {

        Calendar calendar = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, day) -> {

                    selectedDate = day + "/" + (month + 1) + "/" + year;

                    btnSelectDate.setText(selectedDate);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        dialog.getDatePicker().setMinDate(
                System.currentTimeMillis() - 1000
        );

        dialog.show();
    }

    // Add task to Firestore
    private void addTask() {

        String title = etTaskTitle.getText().toString().trim();
        String subject = etSubject.getText().toString().trim();

        if (title.isEmpty()) {
            etTaskTitle.setError("Enter task title");
            etTaskTitle.requestFocus();
            return;
        }

        if (subject.isEmpty()) {
            etSubject.setError("Enter subject");
            etSubject.requestFocus();
            return;
        }

        if (selectedDate.isEmpty()) {
            Toast.makeText(this,
                    "Please select deadline",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please login first",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        Map<String, Object> task = new HashMap<>();
        task.put("title", title);
        task.put("subject", subject);
        task.put("deadline", selectedDate);
        task.put("completed", false);
        task.put("createdAt", System.currentTimeMillis());

        btnAddTask.setEnabled(false);

        db.collection("users")
                .document(userId)
                .collection("studyTasks")
                .add(task)
                .addOnSuccessListener(documentReference -> {

                    Toast.makeText(this,
                            "Task added successfully!",
                            Toast.LENGTH_SHORT).show();

                    etTaskTitle.setText("");
                    etSubject.setText("");

                    selectedDate = "";
                    btnSelectDate.setText("Select Deadline");

                    btnAddTask.setEnabled(true);

                    loadTasks();

                })
                .addOnFailureListener(e -> {

                    btnAddTask.setEnabled(true);

                    Toast.makeText(this,
                            "Error: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    // Load tasks from Firestore
    private void loadTasks() {

        if (auth.getCurrentUser() == null) {
            tvEmptyTasks.setVisibility(View.VISIBLE);
            tvEmptyTasks.setText("Please login to view tasks.");
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(userId)
                .collection("studyTasks")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    tasksContainer.removeAllViews();

                    if (querySnapshot.isEmpty()) {

                        tvEmptyTasks.setVisibility(View.VISIBLE);
                        tvEmptyTasks.setText(
                                "No study tasks yet. Add your first task!"
                        );

                        return;
                    }

                    tvEmptyTasks.setVisibility(View.GONE);

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        displayTask(document);
                    }
                })
                .addOnFailureListener(e -> {

                    tvEmptyTasks.setVisibility(View.VISIBLE);
                    tvEmptyTasks.setText("Unable to load tasks.");

                    Toast.makeText(this,
                            e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }

    // Display individual task
    private void displayTask(DocumentSnapshot document) {

        String title = document.getString("title");
        String subject = document.getString("subject");
        String deadline = document.getString("deadline");

        Boolean completedValue = document.getBoolean("completed");
        boolean completed =
                completedValue != null && completedValue;

        // Task card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 16, 18, 16);
        card.setBackgroundColor(Color.WHITE);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 0, 0, 16);
        card.setLayoutParams(cardParams);

        // Task title
        TextView taskTitle = new TextView(this);

        taskTitle.setText(
                title == null ? "Untitled Task" : title
        );

        taskTitle.setTextSize(17);
        taskTitle.setTextColor(Color.rgb(48, 32, 92));
        taskTitle.setTypeface(null, Typeface.BOLD);

        // Subject and deadline
        TextView taskDetails = new TextView(this);

        taskDetails.setText(
                "Subject: " + (subject == null ? "" : subject) +
                        "\nDeadline: " + (deadline == null ? "" : deadline)
        );

        taskDetails.setTextSize(14);
        taskDetails.setTextColor(Color.rgb(90, 85, 105));
        taskDetails.setPadding(0, 8, 0, 8);

        // Completion checkbox
        CheckBox completedBox = new CheckBox(this);

        completedBox.setText("Mark as completed");
        completedBox.setTextColor(Color.rgb(48, 32, 92));
        completedBox.setChecked(completed);

        // Delete button
        Button deleteButton = new Button(this);

        deleteButton.setText("Delete Task");
        deleteButton.setTextColor(Color.WHITE);

        deleteButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.rgb(190, 65, 85)
                )
        );

        // Update task status
        completedBox.setOnCheckedChangeListener(
                (buttonView, isChecked) -> {

                    updateTaskStatus(document.getId(), isChecked);
                }
        );

        // Delete task
        deleteButton.setOnClickListener(
                v -> deleteTask(document.getId())
        );

        card.addView(taskTitle);
        card.addView(taskDetails);
        card.addView(completedBox);
        card.addView(deleteButton);

        tasksContainer.addView(card);
    }

    // Update completed status
    private void updateTaskStatus(
            String taskId,
            boolean completed
    ) {

        if (auth.getCurrentUser() == null) {
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(userId)
                .collection("studyTasks")
                .document(taskId)
                .update("completed", completed)
                .addOnSuccessListener(unused -> {

                    Toast.makeText(this,
                            completed
                                    ? "Task completed!"
                                    : "Task reopened",
                            Toast.LENGTH_SHORT).show();

                })
                .addOnFailureListener(e -> {

                    Toast.makeText(this,
                            "Update failed: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();

                    loadTasks();
                });
    }

    // Delete task
    private void deleteTask(String taskId) {

        if (auth.getCurrentUser() == null) {
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(userId)
                .collection("studyTasks")
                .document(taskId)
                .delete()
                .addOnSuccessListener(unused -> {

                    Toast.makeText(this,
                            "Task deleted successfully!",
                            Toast.LENGTH_SHORT).show();

                    loadTasks();

                })
                .addOnFailureListener(e -> {

                    Toast.makeText(this,
                            "Delete failed: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }
}
