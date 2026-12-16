
package com.example.prepmateai;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.HashMap;
import java.util.Map;

public class CreateNoteActivity extends AppCompatActivity {

    EditText etNoteTitle, etNoteContent;
    Spinner spinnerSubject;
    Button btnSaveNote, btnCancel;

    FirebaseFirestore db;
    FirebaseAuth auth;

    String noteId;
    boolean isEditMode = false;

    String[] subjects = {
            "Select Subject",
            "Artificial Intelligence",
            "Database Management System",
            "Computer Networks",
            "Operating System",
            "Web Technology",
            "Mobile App Development",
            "Human Computer Interaction",
            "Computer Architecture",
            "Software Engineering",
            "Other"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_note);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        etNoteTitle = findViewById(R.id.etNoteTitle);
        etNoteContent = findViewById(R.id.etNoteContent);
        spinnerSubject = findViewById(R.id.spinnerSubject);
        btnSaveNote = findViewById(R.id.btnSaveNote);
        btnCancel = findViewById(R.id.btnCancel);

        setupSpinner();

        noteId = getIntent().getStringExtra("noteId");

        if (noteId != null && !noteId.isEmpty()) {
            isEditMode = true;
            btnSaveNote.setText("Update Note");
            loadNoteForEditing();
        }

        btnSaveNote.setOnClickListener(v -> saveNote());

        btnCancel.setOnClickListener(v -> finish());
    }

    private void setupSpinner() {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<String>(
                        this,
                        android.R.layout.simple_spinner_item,
                        subjects
                ) {
                    @Override
                    public View getView(
                            int position,
                            View convertView,
                            ViewGroup parent) {

                        TextView textView = (TextView)
                                super.getView(position, convertView, parent);

                        textView.setTextColor(
                                Color.parseColor("#211936")
                        );

                        textView.setTextSize(15);

                        return textView;
                    }

                    @Override
                    public View getDropDownView(
                            int position,
                            View convertView,
                            ViewGroup parent) {

                        TextView textView = (TextView)
                                super.getDropDownView(
                                        position, convertView, parent
                                );

                        textView.setTextColor(
                                Color.parseColor("#211936")
                        );

                        textView.setTextSize(15);
                        textView.setBackgroundColor(Color.WHITE);
                        textView.setPadding(20, 12, 12, 12);

                        return textView;
                    }
                };

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerSubject.setAdapter(adapter);
    }

    // Load existing note for editing
    private void loadNoteForEditing() {

        if (auth.getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please login first!",
                    Toast.LENGTH_LONG
            ).show();
            finish();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        btnSaveNote.setEnabled(false);
        btnSaveNote.setText("Loading...");

        db.collection("users")
                .document(uid)
                .collection("notes")
                .document(noteId)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        Toast.makeText(
                                this,
                                "Note not found!",
                                Toast.LENGTH_LONG
                        ).show();

                        finish();
                        return;
                    }

                    etNoteTitle.setText(
                            document.getString("title")
                    );

                    etNoteContent.setText(
                            document.getString("content")
                    );

                    String savedSubject =
                            document.getString("subject");

                    if (savedSubject != null) {

                        for (int i = 0; i < subjects.length; i++) {

                            if (subjects[i].equals(savedSubject)) {
                                spinnerSubject.setSelection(i);
                                break;
                            }
                        }
                    }

                    btnSaveNote.setEnabled(true);
                    btnSaveNote.setText("Update Note");
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Unable to load note: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                });
    }

    // Save new note or update existing note
    private void saveNote() {

        String title = etNoteTitle.getText()
                .toString().trim();

        String content = etNoteContent.getText()
                .toString().trim();

        if (title.isEmpty()) {
            etNoteTitle.setError("Enter note title");
            etNoteTitle.requestFocus();
            return;
        }

        if (spinnerSubject.getSelectedItemPosition() == 0) {
            Toast.makeText(
                    this,
                    "Please select a subject",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String subject =
                spinnerSubject.getSelectedItem().toString();

        if (content.isEmpty()) {
            etNoteContent.setError("Write your notes");
            etNoteContent.requestFocus();
            return;
        }

        if (auth.getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please login first",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        btnSaveNote.setEnabled(false);
        btnSaveNote.setText(
                isEditMode ? "Updating..." : "Saving..."
        );

        String uid = auth.getCurrentUser().getUid();

        Map<String, Object> note = new HashMap<>();
        note.put("title", title);
        note.put("subject", subject);
        note.put("content", content);

        if (isEditMode) {

            note.put("updatedAt", FieldValue.serverTimestamp());

            db.collection("users")
                    .document(uid)
                    .collection("notes")
                    .document(noteId)
                    .update(note)
                    .addOnSuccessListener(unused -> {

                        Toast.makeText(
                                this,
                                "Note updated successfully!",
                                Toast.LENGTH_LONG
                        ).show();

                        finish();
                    })
                    .addOnFailureListener(e -> {

                        btnSaveNote.setEnabled(true);
                        btnSaveNote.setText("Update Note");

                        Toast.makeText(
                                this,
                                "Update failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });

        } else {

            note.put("createdAt", FieldValue.serverTimestamp());

            db.collection("users")
                    .document(uid)
                    .collection("notes")
                    .add(note)
                    .addOnSuccessListener(documentReference -> {

                        Toast.makeText(
                                this,
                                "Note saved successfully!",
                                Toast.LENGTH_LONG
                        ).show();

                        finish();
                    })
                    .addOnFailureListener(e -> {

                        btnSaveNote.setEnabled(true);
                        btnSaveNote.setText("Save Note");

                        Toast.makeText(
                                this,
                                "Unable to save note: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });
        }
    }
}
