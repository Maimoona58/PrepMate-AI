
package com.example.prepmateai;

import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NotesActivity extends AppCompatActivity {

    TextView btnCreateNote, btnBack;
    EditText etSearchNotes;
    LinearLayout emptyNotes, notesContainer;

    FirebaseFirestore db;
    FirebaseAuth auth;

    List<DocumentSnapshot> notesList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notes);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        btnCreateNote = findViewById(R.id.btnCreateNote);
        btnBack = findViewById(R.id.btnBack);
        etSearchNotes = findViewById(R.id.etSearchNotes);
        emptyNotes = findViewById(R.id.emptyNotes);
        notesContainer = findViewById(R.id.notesContainer);

        btnBack.setOnClickListener(v -> finish());

        btnCreateNote.setOnClickListener(v -> {
            Intent intent = new Intent(
                    NotesActivity.this,
                    CreateNoteActivity.class
            );
            startActivity(intent);
        });

        etSearchNotes.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
                displayNotes(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNotes();
    }

    private void loadNotes() {

        if (auth.getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please login first!",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .collection("notes")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    notesList.clear();
                    notesList.addAll(querySnapshot.getDocuments());

                    displayNotes(
                            etSearchNotes.getText().toString()
                    );
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(
                            this,
                            "Unable to load notes: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void displayNotes(String searchText) {

        notesContainer.removeAllViews();

        String search = searchText.trim()
                .toLowerCase(Locale.ROOT);

        int visibleCount = 0;

        for (DocumentSnapshot document : notesList) {

            String title = document.getString("title");
            String subject = document.getString("subject");
            String content = document.getString("content");

            if (title == null) title = "Untitled Note";
            if (subject == null) subject = "General";
            if (content == null) content = "";

            boolean matches =
                    title.toLowerCase(Locale.ROOT).contains(search)
                            || subject.toLowerCase(Locale.ROOT).contains(search)
                            || content.toLowerCase(Locale.ROOT).contains(search);

            if (matches) {

                visibleCount++;

                addNoteCard(
                        document.getId(),
                        title,
                        subject,
                        content
                );
            }
        }

        if (visibleCount > 0) {
            notesContainer.setVisibility(View.VISIBLE);
            emptyNotes.setVisibility(View.GONE);
        } else {
            notesContainer.setVisibility(View.GONE);
            emptyNotes.setVisibility(View.VISIBLE);
        }
    }

    private void addNoteCard(
            String documentId,
            String title,
            String subject,
            String content) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 16, 18, 16);
        card.setBackgroundResource(R.drawable.bg_white_card);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 0, 0, 14);
        card.setLayoutParams(cardParams);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(Color.parseColor("#211936"));
        titleView.setTextSize(18);
        titleView.setTypeface(null, Typeface.BOLD);
        card.addView(titleView);

        TextView subjectView = new TextView(this);
        subjectView.setText("Subject: " + subject);
        subjectView.setTextColor(Color.parseColor("#6C4AB6"));
        subjectView.setTextSize(14);
        subjectView.setPadding(0, 8, 0, 8);
        card.addView(subjectView);

        TextView contentView = new TextView(this);
        contentView.setText(content);
        contentView.setTextColor(Color.parseColor("#51456D"));
        contentView.setTextSize(14);
        contentView.setMaxLines(5);
        card.addView(contentView);

        // Buttons row
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.END);

        LinearLayout.LayoutParams rowParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        rowParams.topMargin = 8;
        buttonRow.setLayoutParams(rowParams);

        // Edit button
        Button editButton = new Button(this);
        editButton.setText("Edit");
        editButton.setTextColor(Color.WHITE);
        editButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#6C4AB6")
                )
        );

        LinearLayout.LayoutParams editParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        editParams.setMargins(0, 0, 8, 0);
        editButton.setLayoutParams(editParams);

        editButton.setOnClickListener(v -> editNote(documentId));

        buttonRow.addView(editButton);

        // Delete button
        Button deleteButton = new Button(this);
        deleteButton.setText("Delete");
        deleteButton.setTextColor(Color.WHITE);
        deleteButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#8B5CF6")
                )
        );

        deleteButton.setOnClickListener(v ->
                confirmDelete(documentId)
        );

        buttonRow.addView(deleteButton);

        card.addView(buttonRow);
        notesContainer.addView(card);
    }

    // Open existing note in edit mode
    private void editNote(String documentId) {

        Intent intent = new Intent(
                NotesActivity.this,
                CreateNoteActivity.class
        );

        intent.putExtra("noteId", documentId);

        startActivity(intent);
    }

    private void confirmDelete(String documentId) {

        new AlertDialog.Builder(this)
                .setTitle("Delete Note")
                .setMessage(
                        "Are you sure you want to delete this note?"
                )
                .setPositiveButton("Delete", (dialog, which) ->
                        deleteNote(documentId)
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteNote(String documentId) {

        if (auth.getCurrentUser() == null) {
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .collection("notes")
                .document(documentId)
                .delete()
                .addOnSuccessListener(unused -> {

                    Toast.makeText(
                            this,
                            "Note deleted successfully!",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadNotes();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Delete failed: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}
