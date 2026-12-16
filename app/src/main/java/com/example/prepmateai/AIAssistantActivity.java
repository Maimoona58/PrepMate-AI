package com.example.prepmateai;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.ChatFutures;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;

public class AIAssistantActivity extends AppCompatActivity {

    private EditText etMessage;
    private Button btnSend;
    private LinearLayout chatContainer;
    private ScrollView chatScroll;

    private ChatFutures chat;
    private Executor mainExecutor;

    private FirebaseFirestore db;
    private String userId;

    private boolean historyLoaded = false;
    private boolean isSending = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_assistant);

        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        chatContainer = findViewById(R.id.chatContainer);
        chatScroll = findViewById(R.id.chatScroll);

        mainExecutor = command -> runOnUiThread(command);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please login first.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        userId = user.getUid();
        db = FirebaseFirestore.getInstance();

        chatContainer.removeAllViews();
        addClearChatControl();

        btnSend.setEnabled(false);
        btnSend.setText("Loading...");

        initializeAI();
        loadChatHistory();

        btnSend.setOnClickListener(v -> sendMessage());
    }

    // Initialize Gemini AI. If initialization fails, offline mode remains available.
    private void initializeAI() {
        try {
            GenerativeModel ai = FirebaseAI
                    .getInstance(GenerativeBackend.googleAI())
                    .generativeModel("gemini-4-hydrogen");

            GenerativeModelFutures model = GenerativeModelFutures.from(ai);
            chat = model.startChat();

        } catch (Exception e) {
            chat = null;
        }
    }

    private com.google.firebase.firestore.CollectionReference getChatCollection() {
        return db.collection("users")
                .document(userId)
                .collection("chatMessages");
    }

    // Load saved chat history from Firestore.
    private void loadChatHistory() {
        getChatCollection()
                .orderBy("createdAt")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    chatContainer.removeAllViews();
                    addClearChatControl();

                    if (querySnapshot.isEmpty()) {
                        addMessage(
                                "Hello! I am your PrepMate AI study assistant. Ask me about your subjects, concepts, assignments, or exam preparation.",
                                false
                        );
                    } else {
                        for (DocumentSnapshot document : querySnapshot.getDocuments()) {
                            String text = document.getString("text");
                            String role = document.getString("role");

                            if (text != null && role != null) {
                                addMessage(text, role.equals("user"), document.getId());
                            }
                        }
                    }

                    historyLoaded = true;
                    btnSend.setEnabled(true);
                    btnSend.setText("Send");
                    scrollToBottom();
                })
                .addOnFailureListener(e -> {
                    chatContainer.removeAllViews();
                    historyLoaded = true;
                    btnSend.setEnabled(true);
                    btnSend.setText("Send");
                    addClearChatControl();

                    addMessage(
                            "I could not load your previous chat. You can still ask a question; messages may not be saved until the connection is restored.",
                            false
                    );
                });
    }

    // Save a message and connect its bubble to its Firestore document.
    private void saveMessage(String role, String text, TextView bubble) {
        Map<String, Object> message = new HashMap<>();
        message.put("role", role);
        message.put("text", text);
        message.put("createdAt", FieldValue.serverTimestamp());

        getChatCollection()
                .add(message)
                .addOnSuccessListener(documentReference -> {
                    bubble.setTag(documentReference.getId());
                    View parent = (View) bubble.getParent();
                    if (parent instanceof LinearLayout) {
                        LinearLayout row = (LinearLayout) parent;
                        if (row.getChildCount() > 1) {
                            row.getChildAt(1).setVisibility(View.VISIBLE);
                        }
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(
                                AIAssistantActivity.this,
                                "Message could not be saved. Check your internet connection.",
                                Toast.LENGTH_SHORT
                        ).show()
                );
    }

    // Add a clear-history control without changing the existing XML layout.
    private void addClearChatControl() {
        Button clearButton = new Button(this);
        clearButton.setText("Clear Chat History");
        clearButton.setTextSize(12);
        clearButton.setTextColor(Color.rgb(105, 75, 155));
        clearButton.setAllCaps(false);
        clearButton.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.gravity = Gravity.END;
        params.setMargins(4, 4, 8, 8);
        clearButton.setLayoutParams(params);
        clearButton.setOnClickListener(v -> confirmClearChat());
        chatContainer.addView(clearButton);
    }

    private void confirmClearChat() {
        new AlertDialog.Builder(this)
                .setTitle("Clear chat history?")
                .setMessage("This will permanently delete all your saved questions and answers.")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Delete All", (dialog, which) -> clearChatHistory())
                .show();
    }

    private void clearChatHistory() {
        btnSend.setEnabled(false);
        getChatCollection().get().addOnSuccessListener(snapshot -> {
            com.google.firebase.firestore.WriteBatch batch = db.batch();
            for (DocumentSnapshot document : snapshot.getDocuments()) {
                batch.delete(document.getReference());
            }
            batch.commit().addOnSuccessListener(unused -> {
                chatContainer.removeAllViews();
                addClearChatControl();
                addMessage("Your chat history is now clear. Ask me a new question!", false);
                btnSend.setEnabled(true);
                Toast.makeText(this, "Chat history deleted.", Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(e -> {
                btnSend.setEnabled(true);
                Toast.makeText(this, "Could not clear chat history. Please try again.", Toast.LENGTH_LONG).show();
            });
        }).addOnFailureListener(e -> {
            btnSend.setEnabled(true);
            Toast.makeText(this, "Could not access chat history. Check your internet connection.", Toast.LENGTH_LONG).show();
        });
    }

    private void deleteSingleMessage(String documentId, View messageRow) {
        if (documentId == null || documentId.trim().isEmpty()) return;

        new AlertDialog.Builder(this)
                .setTitle("Delete message?")
                .setMessage("This message will be permanently deleted from your chat history.")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Delete", (dialog, which) ->
                        getChatCollection().document(documentId).delete()
                                .addOnSuccessListener(unused -> {
                                    chatContainer.removeView(messageRow);
                                    Toast.makeText(this, "Message deleted.", Toast.LENGTH_SHORT).show();
                                })
                                .addOnFailureListener(e ->
                                        Toast.makeText(this, "Message could not be deleted.", Toast.LENGTH_SHORT).show()
                                )
                ).show();
    }

    // Send to Gemini first. If Gemini is unavailable or quota is exceeded,
    // provide a prepared offline study response.
    private void sendMessage() {
        if (isSending) {
            return;
        }

        String question = etMessage.getText().toString().trim();

        if (question.isEmpty()) {
            etMessage.setError("Please enter your question");
            etMessage.requestFocus();
            return;
        }

        if (!historyLoaded) {
            Toast.makeText(this, "Please wait, chat history is loading.", Toast.LENGTH_SHORT).show();
            return;
        }

        TextView userBubble = addMessage(question, true);
        saveMessage("user", question, userBubble);
        etMessage.setText("");

        isSending = true;
        btnSend.setEnabled(false);
        btnSend.setText("Wait...");

        TextView loading = addMessage("PrepMate is thinking...", false);

        if (chat == null) {
            showOfflineAnswer(question, loading,
                    "Gemini could not be initialized.");
            return;
        }

        Content message = new Content.Builder()
                .setRole("user")
                .addText(
                        "You are PrepMate AI, a friendly and professional university study tutor. " +
                                "Your answers MUST be easy for a beginner to understand. " +
                                "Use simple everyday words and short sentences. Avoid difficult vocabulary and unnecessary technical terms. " +
                                "Keep the answer around 80 to 120 words unless the student asks for a detailed explanation. " +
                                "Start with a one-line direct answer, then give 3 to 5 short key points, and one simple example when useful. " +
                                "Explain any necessary technical word in brackets. Do not add long introductions or repeat the question. " +
                                "If the student writes in Roman Urdu or Urdu, reply in the same language and keep it simple. " +
                                "Use a neat, respectful, teacher-like tone. If you are unsure, say so honestly. Student question: " + question
                )
                .build();

        try {
            ListenableFuture<GenerateContentResponse> response = chat.sendMessage(message);

            Futures.addCallback(
                    response,
                    new FutureCallback<GenerateContentResponse>() {
                        @Override
                        public void onSuccess(GenerateContentResponse result) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            String answer = result.getText();

                            if (answer == null || answer.trim().isEmpty()) {
                                showOfflineAnswer(
                                        question,
                                        loading,
                                        "Gemini returned an empty response."
                                );
                                return;
                            }

                            chatContainer.removeView(loading);
                            TextView answerBubble = addMessage(answer.trim(), false);
                            saveMessage("assistant", answer.trim(), answerBubble);
                            finishSending();
                        }

                        @Override
                        public void onFailure(Throwable t) {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }

                            String reason = t.getMessage() == null
                                    ? "Gemini service is unavailable."
                                    : t.getMessage();

                            showOfflineAnswer(question, loading, reason);
                        }
                    },
                    mainExecutor
            );

        } catch (Exception e) {
            String reason = e.getMessage() == null
                    ? "Gemini service is unavailable."
                    : e.getMessage();

            showOfflineAnswer(question, loading, reason);
        }
    }

    private void showOfflineAnswer(String question, TextView loading, String reason) {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        chatContainer.removeView(loading);

        String answer = getOfflineStudyAnswer(question);

        String finalAnswer =
                "OFFLINE STUDY MODE\n" +
                        "Gemini is currently unavailable, so I am using saved study guidance instead.\n\n" +
                        answer +
                        "\n\nNote: This is a prepared offline response, not a live AI-generated answer.";

        TextView answerBubble = addMessage(finalAnswer, false);
        saveMessage("assistant", finalAnswer, answerBubble);

        Toast.makeText(
                this,
                "Offline study mode activated.",
                Toast.LENGTH_SHORT
        ).show();

        finishSending();
    }

    private void finishSending() {
        isSending = false;
        btnSend.setEnabled(true);
        btnSend.setText("Send");
        scrollToBottom();
    }

    // Local prepared responses for common university subjects.
    // These work without Gemini API access.
    private String getOfflineStudyAnswer(String question) {
        String q = question == null ? "" : question.toLowerCase(Locale.ROOT);

        if (containsAny(q, "hello", "hi", "salam", "assalam", "hey")) {
            return "Hello! I can help with common study topics in offline mode. " +
                    "Ask me about Data Structures, Java/OOP, DBMS, Operating Systems, " +
                    "Web Technology, AI, HCI, Android development, or exam preparation.";
        }

        if (containsAny(q, "data structure", "dsa", "algorithm", "stack", "queue",
                "linked list", "binary search", "tree", "graph", "sorting")) {
            if (containsAny(q, "stack")) {
                return "STACK\n\n" +
                        "A stack is a linear data structure that follows LIFO (Last In, First Out). " +
                        "The last item inserted is the first item removed.\n\n" +
                        "Main operations:\n" +
                        "• Push: insert an item.\n" +
                        "• Pop: remove the top item.\n" +
                        "• Peek: view the top item.\n\n" +
                        "Example: A stack of plates. The last plate placed on top is removed first.";
            }
            if (containsAny(q, "queue")) {
                return "QUEUE\n\n" +
                        "A queue is a linear data structure that follows FIFO (First In, First Out). " +
                        "The first item inserted is the first item removed.\n\n" +
                        "Main operations:\n" +
                        "• Enqueue: insert an item at the rear.\n" +
                        "• Dequeue: remove an item from the front.\n" +
                        "• Front/Peek: view the first item.\n\n" +
                        "Example: People standing in a ticket line.";
            }
            if (containsAny(q, "binary search")) {
                return "BINARY SEARCH\n\n" +
                        "Binary search finds an item in a sorted array by repeatedly dividing the search range into two halves.\n\n" +
                        "Steps:\n1. Check the middle element.\n2. If it matches, stop.\n" +
                        "3. If the target is smaller, search the left half.\n" +
                        "4. Otherwise, search the right half.\n\n" +
                        "Time complexity: O(log n). The array must be sorted.";
            }
            if (containsAny(q, "linked list")) {
                return "LINKED LIST\n\n" +
                        "A linked list is a linear data structure made of nodes. Each node stores data and a reference to the next node.\n\n" +
                        "Types include singly, doubly, and circular linked lists.\n" +
                        "Advantage: insertion and deletion can be efficient when the required node position is known.\n" +
                        "Disadvantage: accessing an item by index usually requires traversal.";
            }
            if (containsAny(q, "tree", "graph")) {
                return "TREES AND GRAPHS\n\n" +
                        "A tree is a hierarchical, connected structure with nodes and edges. It has a root and contains no cycles.\n\n" +
                        "A graph consists of vertices (nodes) and edges connecting them. Graphs may be directed or undirected.\n\n" +
                        "Common traversals: DFS (Depth-First Search) and BFS (Breadth-First Search). BFS commonly uses a queue; iterative DFS commonly uses a stack.";
            }
            if (containsAny(q, "sorting")) {
                return "SORTING\n\n" +
                        "Sorting arranges data in a particular order, such as ascending or descending.\n\n" +
                        "Common algorithms:\n" +
                        "• Bubble Sort: repeatedly swaps adjacent out-of-order items; average O(n²).\n" +
                        "• Selection Sort: repeatedly selects the minimum item; O(n²).\n" +
                        "• Insertion Sort: inserts each item into its correct position; average O(n²).\n" +
                        "• Merge Sort: divide-and-conquer algorithm; O(n log n).";
            }
            return "DATA STRUCTURES AND ALGORITHMS\n\n" +
                    "A data structure organizes data so it can be accessed and modified efficiently. " +
                    "An algorithm is a step-by-step procedure for solving a problem.\n\n" +
                    "Common structures include arrays, linked lists, stacks, queues, trees, and graphs. " +
                    "Common algorithm topics include searching, sorting, recursion, and time complexity.\n\n" +
                    "Tip: When studying an algorithm, learn its working, a small example, and its time complexity.";
        }

        if (containsAny(q, "java", "oop", "object oriented", "inheritance",
                "polymorphism", "encapsulation", "abstraction")) {
            if (containsAny(q, "inheritance")) {
                return "INHERITANCE IN JAVA\n\n" +
                        "Inheritance is an OOP feature in which one class acquires accessible fields and methods of another class.\n\n" +
                        "The existing class is called the parent or superclass. The new class is called the child or subclass.\n\n" +
                        "Java uses the 'extends' keyword for class inheritance.\n" +
                        "Example: class Dog extends Animal { }\n\n" +
                        "Benefit: code reuse and a clear class hierarchy.";
            }
            if (containsAny(q, "polymorphism")) {
                return "POLYMORPHISM\n\n" +
                        "Polymorphism means 'many forms'. It allows the same method name or parent type to work with different implementations.\n\n" +
                        "Two common forms in Java:\n" +
                        "• Compile-time polymorphism: method overloading.\n" +
                        "• Runtime polymorphism: method overriding.\n\n" +
                        "It makes code more flexible and reusable.";
            }
            if (containsAny(q, "encapsulation")) {
                return "ENCAPSULATION\n\n" +
                        "Encapsulation means combining data and methods inside a class and controlling direct access to the data.\n\n" +
                        "In Java, fields are often declared private and accessed through public getter and setter methods.\n\n" +
                        "Benefit: data protection, controlled updates, and easier maintenance.";
            }
            if (containsAny(q, "abstraction")) {
                return "ABSTRACTION\n\n" +
                        "Abstraction means showing essential features while hiding unnecessary implementation details.\n\n" +
                        "Java supports abstraction through abstract classes and interfaces.\n\n" +
                        "Example: A user drives a car using steering and pedals without needing to understand every internal engine operation.";
            }
            return "OBJECT-ORIENTED PROGRAMMING (OOP)\n\n" +
                    "OOP is a programming approach based on objects and classes.\n\n" +
                    "Four main concepts:\n" +
                    "1. Encapsulation: protects and controls access to data.\n" +
                    "2. Inheritance: allows a class to reuse another class's features.\n" +
                    "3. Polymorphism: one interface can have different implementations.\n" +
                    "4. Abstraction: hides implementation details and shows essential features.\n\n" +
                    "A class is a blueprint; an object is an instance of that class.";
        }

        if (containsAny(q, "dbms", "database", "sql", "mongodb", "crud",
                "primary key", "foreign key", "normalization")) {
            if (containsAny(q, "crud")) {
                return "CRUD OPERATIONS\n\n" +
                        "CRUD represents the four basic operations used to manage data:\n" +
                        "• Create: add new data.\n" +
                        "• Read: retrieve existing data.\n" +
                        "• Update: modify existing data.\n" +
                        "• Delete: remove data.\n\n" +
                        "In SQL, examples include INSERT, SELECT, UPDATE, and DELETE.";
            }
            if (containsAny(q, "primary key", "foreign key")) {
                return "PRIMARY KEY AND FOREIGN KEY\n\n" +
                        "Primary Key:\n• Uniquely identifies each row in a table.\n" +
                        "• Must contain unique values and cannot be NULL.\n\n" +
                        "Foreign Key:\n• Refers to a key in another (or the same) table.\n" +
                        "• Helps maintain relationships and referential integrity between tables.";
            }
            if (containsAny(q, "normalization")) {
                return "DATABASE NORMALIZATION\n\n" +
                        "Normalization organizes relational tables to reduce unnecessary data repetition and update problems.\n\n" +
                        "Common normal forms:\n" +
                        "• 1NF: each field contains an atomic value; no repeating groups.\n" +
                        "• 2NF: in 1NF and no partial dependency on a part of a candidate key.\n" +
                        "• 3NF: in 2NF and no transitive dependency of non-key attributes on a key.\n\n" +
                        "The goal is a well-structured database.";
            }
            return "DBMS AND SQL\n\n" +
                    "A DBMS (Database Management System) is software used to create, store, retrieve, and manage data.\n\n" +
                    "SQL is a language used to work with relational databases.\n" +
                    "Important commands:\n" +
                    "• SELECT: retrieve data.\n" +
                    "• INSERT: add data.\n" +
                    "• UPDATE: modify data.\n" +
                    "• DELETE: remove data.\n\n" +
                    "MongoDB is a NoSQL database that stores records as documents in collections.";
        }

        if (containsAny(q, "operating system", " os ", "process", "thread",
                "round robin", "scheduling", "deadlock", "paging", "memory management")) {
            if (containsAny(q, "round robin")) {
                return "ROUND ROBIN SCHEDULING\n\n" +
                        "Round Robin is a preemptive CPU scheduling algorithm. Each ready process receives a fixed time slice called a time quantum.\n\n" +
                        "If a process is not finished when its quantum ends, it moves to the back of the ready queue.\n\n" +
                        "It is commonly used in time-sharing systems. A very small quantum causes more context switching; a very large quantum makes it similar to FCFS.";
            }
            if (containsAny(q, "deadlock")) {
                return "DEADLOCK\n\n" +
                        "A deadlock occurs when processes are permanently waiting for resources held by one another, so none can proceed.\n\n" +
                        "Four necessary conditions:\n" +
                        "1. Mutual exclusion.\n2. Hold and wait.\n3. No preemption.\n4. Circular wait.\n\n" +
                        "An operating system can use prevention, avoidance, detection, and recovery strategies.";
            }
            if (containsAny(q, "process", "thread")) {
                return "PROCESS AND THREAD\n\n" +
                        "A process is a program in execution with its own process resources and address space.\n\n" +
                        "A thread is a smaller execution unit within a process. Threads of the same process share many process resources.\n\n" +
                        "A process may contain one or more threads.";
            }
            return "OPERATING SYSTEM\n\n" +
                    "An Operating System (OS) is system software that manages computer hardware and provides services to applications.\n\n" +
                    "Main responsibilities include process management, memory management, file management, device management, and security.\n\n" +
                    "Examples: Windows, Linux, macOS, and Android.";
        }

        if (containsAny(q, "web technology", "html", "css", "javascript",
                "react", "frontend", "backend", "http", "api")) {
            if (containsAny(q, "html")) {
                return "HTML\n\n" +
                        "HTML (HyperText Markup Language) defines the structure and content of a web page.\n\n" +
                        "Common elements include headings, paragraphs, links, images, forms, and buttons.\n" +
                        "HTML provides structure; CSS handles presentation and JavaScript adds behavior.";
            }
            if (containsAny(q, "css")) {
                return "CSS\n\n" +
                        "CSS (Cascading Style Sheets) controls the appearance of web pages.\n\n" +
                        "It is used for colors, fonts, spacing, borders, layouts, and responsive design.\n" +
                        "Common ways to add CSS are inline, internal, and external stylesheets.";
            }
            if (containsAny(q, "api", "http")) {
                return "API AND HTTP\n\n" +
                        "An API (Application Programming Interface) defines how software components communicate.\n\n" +
                        "HTTP is a protocol used for communication on the web.\n" +
                        "Common HTTP methods:\n• GET: retrieve a resource.\n• POST: submit or create data.\n• PUT/PATCH: update data.\n• DELETE: remove a resource.";
            }
            if (containsAny(q, "react")) {
                return "REACT\n\n" +
                        "React is a JavaScript library for building user interfaces.\n\n" +
                        "Its interface is built from reusable components. Components can receive data through props and manage changing data through state.\n\n" +
                        "React commonly uses JSX to describe UI elements.";
            }
            return "WEB TECHNOLOGY\n\n" +
                    "Web development commonly has three main parts:\n" +
                    "• Frontend: the user-facing interface, often built with HTML, CSS, and JavaScript.\n" +
                    "• Backend: server-side logic and APIs.\n" +
                    "• Database: stores application data.\n\n" +
                    "A browser sends requests to a server, and the server returns responses, often using HTTP.";
        }

        if (containsAny(q, "artificial intelligence", "machine learning",
                "neural network", "dataset", "supervised learning",
                "unsupervised learning", " ai ")) {
            if (containsAny(q, "supervised")) {
                return "SUPERVISED LEARNING\n\n" +
                        "Supervised learning is a machine learning approach in which a model learns from labeled examples.\n\n" +
                        "The training data includes input features and the correct target output.\n" +
                        "Common tasks:\n• Classification: predict a category.\n• Regression: predict a numerical value.";
            }
            if (containsAny(q, "unsupervised")) {
                return "UNSUPERVISED LEARNING\n\n" +
                        "Unsupervised learning finds patterns in data that does not have target labels.\n\n" +
                        "Common tasks include clustering, dimensionality reduction, and association analysis.\n" +
                        "Example: grouping customers by similar behavior.";
            }
            return "ARTIFICIAL INTELLIGENCE AND MACHINE LEARNING\n\n" +
                    "Artificial Intelligence (AI) is the broader field of building systems that perform tasks associated with human intelligence.\n\n" +
                    "Machine Learning (ML) is a part of AI in which systems learn patterns from data.\n\n" +
                    "Common ML types:\n• Supervised learning: uses labeled data.\n• Unsupervised learning: finds patterns in unlabeled data.\n• Reinforcement learning: learns through actions and rewards.";
        }

        if (containsAny(q, "hci", "human computer interaction", "usability",
                "user centered design", "interface design", "heuristic", "affordance")) {
            if (containsAny(q, "usability")) {
                return "USABILITY\n\n" +
                        "Usability describes how effectively, efficiently, and satisfactorily users can achieve their goals with a system.\n\n" +
                        "A usable interface is easy to learn, efficient to use, easy to remember, and helps users recover from errors.";
            }
            if (containsAny(q, "user centered", "ucd")) {
                return "USER-CENTERED DESIGN (UCD)\n\n" +
                        "User-Centered Design is an approach that involves users and their needs throughout the design process.\n\n" +
                        "Typical steps:\n1. Understand users and their context.\n2. Define requirements.\n3. Create design solutions.\n4. Evaluate designs with users.\n5. Improve based on feedback.";
            }
            return "HUMAN-COMPUTER INTERACTION (HCI)\n\n" +
                    "HCI is the study and design of interaction between people and computer systems.\n\n" +
                    "Its goal is to create systems that are useful, usable, accessible, and satisfying.\n\n" +
                    "Important topics include user-centered design, usability, interface design, feedback, consistency, accessibility, and usability testing.";
        }

        if (containsAny(q, "mobile app", "android", "activity", "firebase",
                "firestore", "android studio", "xml layout")) {
            if (containsAny(q, "activity")) {
                return "ANDROID ACTIVITY\n\n" +
                        "An Android Activity is an application component that usually represents one screen with which a user can interact.\n\n" +
                        "Common lifecycle callbacks include onCreate(), onStart(), onResume(), onPause(), onStop(), and onDestroy().\n\n" +
                        "An Intent can be used to navigate from one Activity to another.";
            }
            if (containsAny(q, "firebase", "firestore")) {
                return "FIREBASE IN ANDROID\n\n" +
                        "Firebase is a platform that provides backend services for mobile and web applications.\n\n" +
                        "Common services:\n" +
                        "• Firebase Authentication: user sign-in and account management.\n" +
                        "• Cloud Firestore: cloud NoSQL database.\n" +
                        "• Firebase Storage: file storage.\n" +
                        "• Firebase AI Logic: access to supported generative AI models from an app.\n\n" +
                        "Never place private server credentials directly in a public app.";
            }
            return "MOBILE APP DEVELOPMENT\n\n" +
                    "Mobile app development is the process of designing, building, testing, and maintaining applications for mobile devices.\n\n" +
                    "In native Android development:\n" +
                    "• Java or Kotlin can be used for application logic.\n" +
                    "• XML can define screen layouts.\n" +
                    "• Activities represent screens.\n" +
                    "• Intents support navigation.\n" +
                    "• Firebase can provide authentication and cloud database services.";
        }

        if (containsAny(q, "english", "grammar", "parts of speech", "tenses",
                "noun", "verb", "adjective")) {
            return "ENGLISH GRAMMAR QUICK GUIDE\n\n" +
                    "Parts of speech:\n" +
                    "• Noun: names a person, place, thing, or idea.\n" +
                    "• Pronoun: replaces a noun.\n" +
                    "• Verb: shows an action or state.\n" +
                    "• Adjective: describes a noun.\n" +
                    "• Adverb: describes a verb, adjective, or another adverb.\n\n" +
                    "Tense tells us when an action happens: present, past, or future. Each has simple, continuous, perfect, and perfect continuous forms.";
        }

        if (containsAny(q, "urdu", "اردو", "اسم", "فعل", "صفت", "متضاد", "واحد", "جمع")) {
            return "اردو قواعد — مختصر رہنمائی\n\n" +
                    "• اسم: کسی شخص، جگہ، چیز یا کیفیت کا نام۔ مثال: علی، کتاب، لاہور۔\n" +
                    "• فعل: کسی کام یا حالت کو ظاہر کرتا ہے۔ مثال: پڑھنا، لکھنا، جانا۔\n" +
                    "• صفت: اسم کی خوبی یا حالت بیان کرتی ہے۔ مثال: خوبصورت پھول۔\n" +
                    "• واحد: ایک کے لیے، جیسے کتاب۔\n" +
                    "• جمع: ایک سے زیادہ کے لیے، جیسے کتابیں۔\n" +
                    "• متضاد: الٹ معنی والے الفاظ، جیسے دن اور رات۔";
        }

        if (containsAny(q, "study plan", "exam preparation", "prepare for exam",
                "how to study", "revision", "time management")) {
            return "STUDY AND EXAM PREPARATION PLAN\n\n" +
                    "1. Divide the topic into small sections.\n" +
                    "2. Study one section for 25–30 minutes with full focus.\n" +
                    "3. Close your notes and recall the main points.\n" +
                    "4. Solve practice questions without looking at answers.\n" +
                    "5. Review mistakes and revise weak areas.\n" +
                    "6. Take short breaks and get enough sleep.\n\n" +
                    "For programming subjects, write and run small examples instead of only reading theory.";
        }

        return "I am currently in offline study mode, and I do not have a prepared answer for this exact question.\n\n" +
                "I can provide saved guidance about:\n" +
                "• Data Structures and Algorithms\n" +
                "• Java and OOP\n" +
                "• DBMS, SQL, and MongoDB\n" +
                "• Operating Systems\n" +
                "• Web Technology, HTML, CSS, JavaScript, and React\n" +
                "• Artificial Intelligence and Machine Learning\n" +
                "• HCI and Usability\n" +
                "• Mobile App Development, Android, and Firebase\n" +
                "• Basic English and Urdu grammar\n" +
                "• Study planning and exam preparation\n\n" +
                "Try asking a more specific question, such as: 'Explain inheritance in Java' or 'What is Round Robin scheduling?' When Gemini is available, I can answer a much wider range of questions.";
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    // Display a message with its own Delete action.
    private TextView addMessage(String message, boolean isUser) {
        return addMessage(message, isUser, null);
    }

    private TextView addMessage(String message, boolean isUser, String documentId) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(isUser ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.setMargins(4, 4, 4, 8);
        row.setLayoutParams(rowParams);

        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setTextSize(15);
        textView.setTextColor(Color.rgb(48, 32, 75));
        textView.setPadding(16, 12, 16, 12);
        textView.setTypeface(null, Typeface.NORMAL);
        textView.setTextIsSelectable(true);

        GradientDrawable shape = new GradientDrawable();
        shape.setColor(isUser ? Color.rgb(220, 205, 245) : Color.WHITE);
        shape.setCornerRadius(22);
        textView.setBackground(shape);

        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(
                (int) (getResources().getDisplayMetrics().widthPixels * 0.78),
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        textView.setLayoutParams(bubbleParams);
        textView.setTag(documentId);
        row.addView(textView);

        TextView deleteButton = new TextView(this);
        deleteButton.setText("Delete");
        deleteButton.setTextSize(12);
        deleteButton.setTextColor(Color.rgb(170, 55, 75));
        deleteButton.setPadding(8, 5, 8, 5);
        deleteButton.setVisibility(documentId == null ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        deleteParams.gravity = isUser ? Gravity.END : Gravity.START;
        deleteButton.setLayoutParams(deleteParams);
        deleteButton.setOnClickListener(v ->
                deleteSingleMessage((String) textView.getTag(), row)
        );
        row.addView(deleteButton);

        chatContainer.addView(row);
        scrollToBottom();
        return textView;
    }

    private void scrollToBottom() {
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }
}
