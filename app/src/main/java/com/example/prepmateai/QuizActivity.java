package com.example.prepmateai;

import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.text.style.AbsoluteSizeSpan;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;

public class QuizActivity extends AppCompatActivity {

    // UI COMPONENTS

    private EditText etTopic;
    private Spinner spQuestionCount;

    private Button btnGenerate, btnNext, btnRestart;

    private LinearLayout setupLayout, quizLayout, resultLayout;

    private RadioGroup rgOptions;

    private TextView tvProgress, tvQuestion, tvScore, tvReview;

    // FIREBASE

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    // QUIZ DATA

    private final ArrayList<JSONObject> questions = new ArrayList<>();
    private final ArrayList<Integer> userAnswers = new ArrayList<>();

    private int currentQuestion = 0;
    private int score = 0;
    private int selectedAnswer = -1;

    private String currentTopic = "";
    private int requestedQuestionCount = 5;

    private Executor mainExecutor;

    private boolean isGenerating = false;
    private boolean isSaving = false;

    // COLORS

    private final int DARK_PURPLE = Color.rgb(48, 32, 75);
    private final int PURPLE = Color.rgb(112, 75, 170);
    private final int GREEN = Color.rgb(34, 139, 84);
    private final int RED = Color.rgb(205, 65, 65);
    private final int LIGHT_TEXT = Color.rgb(90, 80, 105);

    // ON CREATE

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        mainExecutor = command -> runOnUiThread(command);

        initializeViews();
        setupQuestionSpinner();
        setupListeners();

        showSetupScreen();
    }

    // INITIALIZE VIEWS

    private void initializeViews() {

        etTopic = findViewById(R.id.etTopic);
        spQuestionCount = findViewById(R.id.spQuestionCount);

        btnGenerate = findViewById(R.id.btnGenerate);
        btnNext = findViewById(R.id.btnNext);
        btnRestart = findViewById(R.id.btnRestart);

        setupLayout = findViewById(R.id.setupLayout);
        quizLayout = findViewById(R.id.quizLayout);
        resultLayout = findViewById(R.id.resultLayout);

        rgOptions = findViewById(R.id.rgOptions);

        tvProgress = findViewById(R.id.tvProgress);
        tvQuestion = findViewById(R.id.tvQuestion);
        tvScore = findViewById(R.id.tvScore);
        tvReview = findViewById(R.id.tvReview);
    }

    // QUESTION COUNT SPINNER

    private void setupQuestionSpinner() {

        String[] counts = {"5", "10", "15"};

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this,
                android.R.layout.simple_spinner_item,
                counts
        ) {

            @Override
            public View getView(
                    int position,
                    View convertView,
                    ViewGroup parent
            ) {

                TextView textView = (TextView) super.getView(
                        position, convertView, parent
                );

                textView.setTextColor(DARK_PURPLE);
                textView.setTextSize(16);
                textView.setTypeface(null, Typeface.BOLD);

                return textView;
            }

            @Override
            public View getDropDownView(
                    int position,
                    View convertView,
                    ViewGroup parent
            ) {

                TextView textView = (TextView) super.getDropDownView(
                        position, convertView, parent
                );

                textView.setTextColor(DARK_PURPLE);
                textView.setTextSize(16);
                textView.setTypeface(null, Typeface.BOLD);
                textView.setPadding(24, 20, 24, 20);
                textView.setBackgroundColor(Color.WHITE);

                return textView;
            }
        };

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spQuestionCount.setAdapter(adapter);
        spQuestionCount.setSelection(0);
    }

    // BUTTON LISTENERS

    private void setupListeners() {

        btnGenerate.setOnClickListener(v -> generateQuiz());

        btnNext.setOnClickListener(v -> nextQuestion());

        btnRestart.setOnClickListener(v -> restartQuiz());
    }

    // SCREEN MANAGEMENT

    private void showSetupScreen() {

        setupLayout.setVisibility(View.VISIBLE);
        quizLayout.setVisibility(View.GONE);
        resultLayout.setVisibility(View.GONE);
    }

    private void showQuizScreen() {

        setupLayout.setVisibility(View.GONE);
        quizLayout.setVisibility(View.VISIBLE);
        resultLayout.setVisibility(View.GONE);
    }

    private void showResultScreen() {

        setupLayout.setVisibility(View.GONE);
        quizLayout.setVisibility(View.GONE);
        resultLayout.setVisibility(View.VISIBLE);
    }

    // GENERATE QUIZ

    private void generateQuiz() {

        if (isGenerating) {
            return;
        }

        String topic = etTopic.getText().toString().trim();

        if (topic.isEmpty()) {
            etTopic.setError("Please enter a topic");
            etTopic.requestFocus();
            return;
        }

        if (spQuestionCount.getSelectedItem() == null) {

            Toast.makeText(
                    this,
                    "Please select question count.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        int count = Integer.parseInt(
                spQuestionCount.getSelectedItem().toString()
        );

        currentTopic = topic;
        requestedQuestionCount = count;

        isGenerating = true;

        btnGenerate.setEnabled(false);
        btnGenerate.setText("Generating Quiz...");

        try {

            GenerativeModel model = FirebaseAI
                    .getInstance(GenerativeBackend.googleAI())
                    .generativeModel("gemini-4-hydrogen");

            GenerativeModelFutures futureModel =
                    GenerativeModelFutures.from(model);

            String prompt =
                    "Create exactly " + count + " multiple choice questions about "
                            + topic + ". "
                            + "Return only valid JSON without markdown. "
                            + "Use this exact structure: "
                            + "{\"questions\":["
                            + "{\"question\":\"Question text\","
                            + "\"options\":[\"A\",\"B\",\"C\",\"D\"],"
                            + "\"answer\":0,"
                            + "\"explanation\":\"Short explanation\"}"
                            + "]}. "
                            + "Every question must have exactly four options. "
                            + "The answer must be an integer from 0 to 3. "
                            + "Ensure all answers are factually correct. "
                            + "Keep explanations short and useful.";

            Content content = new Content.Builder()
                    .setRole("user")
                    .addText(prompt)
                    .build();

            ListenableFuture<GenerateContentResponse> response =
                    futureModel.generateContent(content);

            Futures.addCallback(
                    response,
                    new FutureCallback<GenerateContentResponse>() {

                        @Override
                        public void onSuccess(GenerateContentResponse result) {

                            isGenerating = false;

                            btnGenerate.setEnabled(true);
                            btnGenerate.setText("Generate Quiz");

                            try {

                                String output = result.getText();

                                if (output == null || output.trim().isEmpty()) {
                                    throw new Exception("Empty AI response.");
                                }

                                output = output.trim();

                                output = output.replaceFirst(
                                        "(?s)^```(?:json)?\\s*", ""
                                );

                                output = output.replaceFirst(
                                        "(?s)\\s*```$", ""
                                );

                                JSONObject json = new JSONObject(output);

                                JSONArray array =
                                        json.getJSONArray("questions");

                                if (array.length() != count) {
                                    throw new Exception(
                                            "Unexpected number of questions."
                                    );
                                }

                                ArrayList<JSONObject> newQuestions =
                                        new ArrayList<>();

                                for (int i = 0; i < array.length(); i++) {

                                    JSONObject question =
                                            array.getJSONObject(i);

                                    String questionText =
                                            question.getString("question").trim();

                                    JSONArray options =
                                            question.getJSONArray("options");

                                    int answer =
                                            question.getInt("answer");

                                    if (questionText.isEmpty()) {
                                        throw new Exception(
                                                "Question " + (i + 1) + " is empty."
                                        );
                                    }

                                    if (options.length() != 4) {
                                        throw new Exception(
                                                "Question " + (i + 1)
                                                        + " must have four options."
                                        );
                                    }

                                    for (int j = 0; j < 4; j++) {

                                        if (options.getString(j).trim().isEmpty()) {
                                            throw new Exception(
                                                    "An option is empty."
                                            );
                                        }
                                    }

                                    if (answer < 0 || answer > 3) {
                                        throw new Exception(
                                                "Invalid correct answer."
                                        );
                                    }

                                    newQuestions.add(question);
                                }

                                questions.clear();
                                questions.addAll(newQuestions);

                                userAnswers.clear();

                                currentQuestion = 0;
                                score = 0;
                                selectedAnswer = -1;

                                showQuizScreen();
                                showQuestion();

                            } catch (Exception e) {
                                startOfflineFallback(
                                        requestedQuestionCount,
                                        "The AI response could not be processed."
                                );
                            }
                        }

                        @Override
                        public void onFailure(Throwable t) {

                            isGenerating = false;

                            btnGenerate.setEnabled(true);
                            btnGenerate.setText("Generate Quiz");

                            String error = t.getMessage();

                            startOfflineFallback(
                                    requestedQuestionCount,
                                    error == null ? "AI service is unavailable." : error
                            );
                        }
                    },
                    mainExecutor
            );

        } catch (Exception e) {

            isGenerating = false;

            btnGenerate.setEnabled(true);
            btnGenerate.setText("Generate Quiz");

            startOfflineFallback(
                    requestedQuestionCount,
                    e.getMessage() == null ? "AI service is unavailable." : e.getMessage()
            );
        }
    }

    // OFFLINE BACKUP QUIZ MODE
    // These are pre-written practice questions, not live AI-generated questions.

    private void startOfflineFallback(int requestedCount, String reason) {

        isGenerating = false;
        btnGenerate.setEnabled(true);
        btnGenerate.setText("Generate Quiz");

        ArrayList<JSONObject> backupQuestions = getOfflineQuestions(currentTopic);

        if (backupQuestions.isEmpty()) {
            Toast.makeText(
                    this,
                    "AI is unavailable and no saved backup questions match this topic. " +
                            "Try Java, OOP, DBMS, SQL, Data Structures, Algorithms, " +
                            "Operating Systems, Web Technology, AI, HCI, Mobile App Development, " +
                            "English, or Urdu.",
                    Toast.LENGTH_LONG
            ).show();
            showSetupScreen();
            return;
        }

        questions.clear();
        userAnswers.clear();

        int available = Math.min(requestedCount, backupQuestions.size());

        for (int i = 0; i < available; i++) {
            questions.add(backupQuestions.get(i));
        }

        currentQuestion = 0;
        score = 0;
        selectedAnswer = -1;

        showQuizScreen();
        showQuestion();

        String message = "AI is unavailable (quota/network limit). " +
                "Offline backup quiz loaded: " + available + " questions. " +
                "These are saved practice questions, not live AI questions.";

        if (available < requestedCount) {
            message += " Only " + available + " saved questions are available for this topic.";
        }

        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private ArrayList<JSONObject> getOfflineQuestions(String topic) {

        ArrayList<JSONObject> bank = new ArrayList<>();
        String value = topic == null ? "" : topic.toLowerCase(Locale.ROOT);

        if (value.contains("mobile app") || value.contains("mobile application")
                || value.equals("mad") || value.contains("android")
                || value.contains("firebase")) {

            addBankQuestion(bank, "Which language is commonly used to develop native Android apps in this project?",
                    "Java", "PHP", "SQL", "HTML", 0,
                    "This PrepMate AI Android project uses Java with XML layouts.");

            addBankQuestion(bank, "What is the main purpose of an Android Activity?",
                    "To represent a single app screen", "To store images only",
                    "To replace the database", "To compile Java code", 0,
                    "An Activity generally represents a screen with which the user can interact.");

            addBankQuestion(bank, "Which file is commonly used to define an Android screen layout?",
                    "activity_main.xml", "settings.gradle", "google-services.json", "proguard-rules.pro", 0,
                    "Android XML layout files describe views and their arrangement on a screen.");

            addBankQuestion(bank, "Which Firebase service is used for email and password sign-in?",
                    "Firebase Authentication", "Firebase Hosting", "Cloud Storage only", "Firebase Crashlytics", 0,
                    "Firebase Authentication provides email/password and other sign-in methods.");

            addBankQuestion(bank, "What is the purpose of Firestore in an Android application?",
                    "To store and sync application data", "To design XML screens",
                    "To create app icons", "To replace AndroidManifest.xml", 0,
                    "Cloud Firestore is a NoSQL cloud database for storing and syncing app data.");

            addBankQuestion(bank, "Which Android component receives user interaction on a screen?",
                    "Activity", "Manifest", "Gradle", "Drawable", 0,
                    "An Activity hosts a screen and handles user interaction.");
            addBankQuestion(bank, "What is the purpose of AndroidManifest.xml?",
                    "Declare app components and permissions", "Store user passwords", "Design database tables", "Write CSS styles", 0,
                    "The manifest declares app components, permissions, and important app configuration.");
            addBankQuestion(bank, "Which layout arranges views in a single horizontal or vertical direction?",
                    "LinearLayout", "Table only", "WebView", "Frame animation", 0,
                    "LinearLayout arranges its child views in one direction.");
            addBankQuestion(bank, "What does CRUD represent in app development?",
                    "Create, Read, Update, Delete", "Compile, Run, Upload, Download", "Connect, Reset, Use, Deploy", "Copy, Remove, Undo, Debug", 0,
                    "CRUD operations allow users to create, view, edit, and delete data.");
            addBankQuestion(bank, "Which Firebase feature manages user sign-in?",
                    "Firebase Authentication", "Firebase Hosting", "Firebase Analytics only", "Cloud Messaging", 0,
                    "Firebase Authentication handles identity and sign-in methods.");
            addBankQuestion(bank, "What is an APK?",
                    "Android application package", "Android programming keyword", "A database query", "An XML layout", 0,
                    "An APK is an installable package for an Android application.");
            addBankQuestion(bank, "Which Android view is designed for displaying a scrollable list efficiently?",
                    "RecyclerView", "ImageView", "TextView", "ProgressBar", 0,
                    "RecyclerView efficiently displays and reuses item views in lists.");
            addBankQuestion(bank, "Why should an API key be protected in a production app?",
                    "To prevent unauthorized use", "To improve font size", "To change screen orientation", "To create XML files", 0,
                    "Exposed keys can be copied and misused by other people.");
            addBankQuestion(bank, "What is the purpose of input validation?",
                    "Check user input before processing", "Change the app icon", "Increase screen brightness", "Delete all records", 0,
                    "Validation helps prevent invalid or incomplete data from being submitted.");
            addBankQuestion(bank, "Which file commonly contains Android app dependency configuration?",
                    "build.gradle", "activity_main.xml", "AndroidManifest.xml only", "README image", 0,
                    "Gradle build files declare plugins, dependencies, and build settings.");

        } else if (value.equals("english") || value.contains("english grammar")
                || value.contains("english language") || value.contains("english vocabulary")
                || value.contains("tenses") || value.contains("parts of speech")) {

            addBankQuestion(bank, "Choose the grammatically correct sentence.",
                    "She go to school every day.", "She goes to school every day.",
                    "She going to school every day.", "She gone to school every day.", 1,
                    "With he, she, or it in the simple present, the verb usually takes -s or -es.");

            addBankQuestion(bank, "Which word is a noun in the sentence: 'The student reads a book.'?",
                    "Reads", "The", "Student", "A", 2,
                    "Student names a person, so it is a noun. Book is also a noun.");

            addBankQuestion(bank, "What is the past tense of 'write'?",
                    "Writed", "Written", "Wrote", "Writing", 2,
                    "The simple past form of write is wrote; written is the past participle.");

            addBankQuestion(bank, "Choose the correct article: 'She ate ___ apple.'",
                    "a", "an", "the", "no article", 1,
                    "An is used before a vowel sound; apple begins with a vowel sound.");

            addBankQuestion(bank, "What is a synonym of 'begin'?",
                    "Finish", "Start", "Close", "Stop", 1,
                    "Start has the same or a very similar meaning to begin.");

            addBankQuestion(bank, "Choose the correct plural of 'child'.",
                    "Childs", "Children", "Childes", "Childrens", 1,
                    "Children is the irregular plural form of child.");
            addBankQuestion(bank, "Which part of speech describes a noun?",
                    "Adjective", "Adverb", "Preposition", "Conjunction", 0,
                    "An adjective describes or gives more information about a noun.");
            addBankQuestion(bank, "Choose the correct form: 'They ___ playing cricket.'",
                    "is", "am", "are", "was", 2,
                    "They is plural, so the correct present form is are.");
            addBankQuestion(bank, "What is the opposite of 'ancient'?",
                    "Old", "Modern", "Historic", "Past", 1,
                    "Modern means relating to the present or recent times.");
            addBankQuestion(bank, "Which sentence is in the past tense?",
                    "I eat breakfast.", "I am eating breakfast.", "I ate breakfast.", "I will eat breakfast.", 2,
                    "Ate is the simple past form of eat.");
            addBankQuestion(bank, "Choose the correct preposition: 'The book is ___ the table.'",
                    "on", "at", "by", "from", 0,
                    "On indicates that the book is resting on the surface of the table.");
            addBankQuestion(bank, "What is the comparative form of 'good'?",
                    "Gooder", "More good", "Best", "Better", 3,
                    "Better is the comparative form; best is the superlative.");
            addBankQuestion(bank, "Which punctuation mark ends a direct question?",
                    "Comma", "Question mark", "Colon", "Apostrophe", 1,
                    "A question mark is placed at the end of a direct question.");
            addBankQuestion(bank, "Choose the correct spelling.",
                    "Beautifull", "Beutiful", "Beautiful", "Beautifal", 2,
                    "Beautiful is the correct spelling.");
            addBankQuestion(bank, "What is the plural of 'mouse' when referring to the animal?",
                    "Mouses", "Mouse", "Mices", "Mice", 3,
                    "Mice is the irregular plural of mouse.");

        } else if (value.equals("urdu") || value.contains("اردو") || value.contains("urdu grammar")
                || value.contains("urdu language") || value.contains("urdu adab")
                || value.contains("urdu vocabulary")) {

            addBankQuestion(bank, "لفظ 'کتاب' کی جمع کیا ہے؟",
                    "کتابیں", "کتابوں", "کتابی", "کتابہ", 0,
                    "کتاب کی عام جمع کتابیں ہے۔");

            addBankQuestion(bank, "لفظ 'خوشی' کا متضاد کیا ہے؟",
                    "مسرت", "غم", "شادمانی", "مسکراہٹ", 1,
                    "خوشی کا متضاد غم ہے۔");

            addBankQuestion(bank, "جملہ 'علی اسکول جاتا ہے' میں اسم کون سا ہے؟",
                    "جاتا", "ہے", "علی", "اسکول جاتا", 2,
                    "علی ایک شخص کا نام ہے، اس لیے یہ اسمِ خاص ہے۔");

            addBankQuestion(bank, "لفظ 'خوبصورت' کس قسم کا لفظ ہے؟",
                    "اسم", "فعل", "صفت", "حرف", 2,
                    "خوبصورت کسی شخص یا چیز کی خوبی بیان کرتا ہے، اس لیے صفت ہے۔");

            addBankQuestion(bank, "'صبح' کا متضاد کیا ہے؟",
                    "دن", "شام", "دوپہر", "سحر", 1,
                    "صبح کے مقابل وقت کو شام کہتے ہیں۔");

            addBankQuestion(bank, "لفظ 'دن' کا متضاد کیا ہے؟",
                    "رات", "صبح", "دوپہر", "سحر", 0,
                    "دن کا متضاد رات ہے۔");
            addBankQuestion(bank, "لفظ 'استاد' کی مؤنث کیا ہے؟",
                    "شاگرد", "استانی", "استادی", "استادان", 1,
                    "استاد کی مؤنث کے لیے استانی کا لفظ استعمال ہوتا ہے۔");
            addBankQuestion(bank, "لفظ 'دوڑنا' کس قسم کا لفظ ہے؟",
                    "اسم", "صفت", "فعل", "حرف", 2,
                    "دوڑنا ایک کام یا عمل ظاہر کرتا ہے، اس لیے فعل ہے۔");
            addBankQuestion(bank, "لفظ 'بہادر' کا متضاد کیا ہے؟",
                    "دلیر", "نڈر", "بزدل", "جری", 2,
                    "بہادر کا متضاد بزدل ہے۔");
            addBankQuestion(bank, "جملے کے آخر میں عام طور پر کون سی علامت لگائی جاتی ہے؟",
                    "،", "۔", "؟", ":", 1,
                    "عام بیانیہ جملے کے آخر میں ختمہ (۔) لگایا جاتا ہے۔");
            addBankQuestion(bank, "لفظ 'پھول' کی جمع کیا ہے؟",
                    "پھولا", "پھولیں", "پھولوں", "پھولی", 2,
                    "پھولوں جمع کی ایک عام صورت ہے، خاص طور پر حالتِ اضافی میں۔");
            addBankQuestion(bank, "'پاکستان ہمارا وطن ہے' میں فعل کون سا ہے؟",
                    "پاکستان", "ہمارا", "وطن", "ہے", 3,
                    "ہے جملے میں حالت یا نسبت ظاہر کرنے والا فعل ہے۔");
            addBankQuestion(bank, "لفظ 'سچ' کا متضاد کیا ہے؟",
                    "حق", "جھوٹ", "درست", "حقیقت", 1,
                    "سچ کا متضاد جھوٹ ہے۔");
            addBankQuestion(bank, "'قلم' کس چیز کا نام ہے؟",
                    "اسم", "فعل", "صفت", "حرف", 0,
                    "قلم ایک چیز کا نام ہے، اس لیے اسم ہے۔");
            addBankQuestion(bank, "لفظ 'تیز' کا مترادف کون سا ہے؟",
                    "آہستہ", "سست", "فوری", "مدھم", 2,
                    "تیز کے معنی جلد یا فوری بھی ہو سکتے ہیں۔");

        } else if (value.contains("data structure") || value.contains("algorithm")
                || value.equals("dsa") || value.contains("stack")
                || value.contains("queue") || value.contains("linked list")
                || value.contains("tree") || value.contains("graph")) {

            addBankQuestion(bank, "Which data structure follows the LIFO principle?",
                    "Queue", "Stack", "Linked List", "Tree", 1,
                    "A stack removes the most recently inserted item first.");

            addBankQuestion(bank, "Which data structure is commonly used to implement a FIFO queue?",
                    "Stack", "Queue", "Binary Tree", "Graph", 1,
                    "A queue follows First In, First Out.");

            addBankQuestion(bank, "What is the time complexity of binary search on a sorted array?",
                    "O(n)", "O(log n)", "O(n²)", "O(1) in every case", 1,
                    "Binary search halves the remaining search range at each step.");

            addBankQuestion(bank, "Which traversal of a binary search tree visits keys in sorted order?",
                    "Preorder", "Postorder", "Inorder", "Level order", 2,
                    "Inorder traversal visits left subtree, root, then right subtree.");

            addBankQuestion(bank, "Which data structure is most suitable for breadth-first search?",
                    "Stack", "Queue", "Heap", "Hash table", 1,
                    "BFS explores vertices level by level using a queue.");

            addBankQuestion(bank, "Which operation inserts an item onto a stack?",
                    "Enqueue", "Push", "Dequeue", "Traverse", 1,
                    "Push adds a new item to the top of a stack.");
            addBankQuestion(bank, "Which operation removes the top item from a stack?",
                    "Pop", "Push", "Peek only", "Enqueue", 0,
                    "Pop removes the top element from a stack.");
            addBankQuestion(bank, "Which data structure stores elements as nodes connected by links?",
                    "Array", "Linked List", "Stack frame", "Matrix", 1,
                    "A linked list consists of nodes connected through references or links.");
            addBankQuestion(bank, "What is the first node of a linked list commonly called?",
                    "Tail", "Root", "Head", "Leaf", 2,
                    "The head reference points to the first node of a linked list.");
            addBankQuestion(bank, "Which structure represents hierarchical relationships?",
                    "Queue", "Tree", "Stack", "Array index", 1,
                    "A tree organizes data in parent-child relationships.");
            addBankQuestion(bank, "In a graph, what is a vertex?",
                    "A node", "A sorting method", "An array size", "A queue operation", 0,
                    "Vertices are the nodes of a graph; edges connect them.");
            addBankQuestion(bank, "Which sorting algorithm repeatedly compares adjacent elements?",
                    "Merge Sort", "Bubble Sort", "Quick Sort", "Heap Sort", 1,
                    "Bubble sort repeatedly compares neighboring elements and swaps them when needed.");
            addBankQuestion(bank, "What is the worst-case time complexity of linear search?",
                    "O(1)", "O(log n)", "O(n)", "O(n log n)", 2,
                    "Linear search may inspect every element, giving O(n) time.");
            addBankQuestion(bank, "Which traversal visits the root before its subtrees?",
                    "Inorder", "Postorder", "Preorder", "Level order only", 2,
                    "Preorder traversal visits root, then left and right subtrees.");
            addBankQuestion(bank, "Which data structure is used by recursive function calls?",
                    "Queue", "Call stack", "Graph", "Hash set", 1,
                    "Function calls and their local state are managed using the call stack.");

        } else if (value.contains("java") || value.contains("oop")
                || value.contains("object oriented") || value.contains("programming")) {

            addBankQuestion(bank, "Which OOP concept allows one class to acquire properties of another class?",
                    "Encapsulation", "Inheritance", "Polymorphism", "Abstraction", 1,
                    "Inheritance lets a subclass reuse and extend a parent class.");

            addBankQuestion(bank, "Which keyword is used to create an object in Java?",
                    "class", "this", "new", "static", 2,
                    "The new keyword creates an object and allocates memory for it.");

            addBankQuestion(bank, "Which method is the usual entry point of a Java application?",
                    "start()", "main()", "runApp()", "init()", 1,
                    "Java applications commonly start execution from public static void main(String[] args).");

            addBankQuestion(bank, "What is encapsulation in OOP?",
                    "Combining data and methods while controlling access",
                    "Creating many unrelated classes",
                    "Executing code repeatedly",
                    "Converting source code into machine code", 0,
                    "Encapsulation bundles state and behavior and controls access to internal data.");

            addBankQuestion(bank, "Which OOP concept allows the same interface to have different implementations?",
                    "Inheritance", "Polymorphism", "Compilation", "Iteration", 1,
                    "Polymorphism allows one interface or parent type to represent different implementations.");

            addBankQuestion(bank, "Which keyword is used to inherit a class in Java?",
                    "implements", "extends", "inherits", "superclass", 1,
                    "A Java class uses extends to inherit from another class.");
            addBankQuestion(bank, "Which keyword refers to the current object in Java?",
                    "this", "super", "static", "final", 0,
                    "The this keyword refers to the current object instance.");
            addBankQuestion(bank, "Which access modifier makes a member accessible only inside its class?",
                    "public", "protected", "private", "default public", 2,
                    "Private members can be accessed directly only within their declaring class.");
            addBankQuestion(bank, "What is a constructor in Java?",
                    "A special method-like member used to initialize objects", "A loop", "A package", "A return type", 0,
                    "A constructor initializes a new object and has the class name.");
            addBankQuestion(bank, "Which keyword prevents a variable from being reassigned?",
                    "static", "final", "void", "return", 1,
                    "A final variable can be assigned only once.");
            addBankQuestion(bank, "What is method overloading?",
                    "Same method name with different parameter lists", "Deleting a method", "Changing a class name", "Calling a method once", 0,
                    "Overloaded methods share a name but have different parameter lists.");
            addBankQuestion(bank, "Which Java type stores true or false values?",
                    "int", "char", "boolean", "double", 2,
                    "The boolean primitive type stores true or false.");
            addBankQuestion(bank, "Which loop checks its condition before each iteration?",
                    "while", "do-while only", "switch", "try-catch", 0,
                    "A while loop checks its condition before executing the loop body.");
            addBankQuestion(bank, "Which keyword is used to create a subclass object reference to a parent type?",
                    "new", "super", "A parent class type", "static", 2,
                    "A parent reference can refer to an object of a child class through polymorphism.");
            addBankQuestion(bank, "What does JVM stand for?",
                    "Java Variable Method", "Java Virtual Machine", "Joint Version Manager", "Java Verified Mode", 1,
                    "The JVM executes Java bytecode.");

        } else if (value.contains("dbms") || value.contains("database")
                || value.contains("sql") || value.contains("mongodb")) {

            addBankQuestion(bank, "Which SQL command is used to retrieve data from a table?",
                    "GET", "SELECT", "FETCH TABLE", "OPEN", 1,
                    "SELECT retrieves rows and columns from database tables.");

            addBankQuestion(bank, "Which key uniquely identifies each row in a relational table?",
                    "Foreign key", "Primary key", "Candidate value", "Duplicate key", 1,
                    "A primary key uniquely identifies each record in a table.");

            addBankQuestion(bank, "What does CRUD stand for?",
                    "Create, Read, Update, Delete",
                    "Connect, Run, Upload, Download",
                    "Copy, Remove, Undo, Deploy",
                    "Create, Rename, Use, Display", 0,
                    "CRUD describes the four basic data operations.");

            addBankQuestion(bank, "Which SQL clause filters rows based on a condition?",
                    "ORDER BY", "GROUP BY", "WHERE", "JOIN", 2,
                    "WHERE selects rows that satisfy a condition.");

            addBankQuestion(bank, "In MongoDB, a group of documents is stored in a:",
                    "Table", "Collection", "Worksheet", "Column", 1,
                    "MongoDB stores documents in collections.");

            addBankQuestion(bank, "Which SQL command adds a new row to a table?",
                    "INSERT", "UPDATE", "DELETE", "SELECT", 0,
                    "INSERT adds new records to a table.");
            addBankQuestion(bank, "Which SQL command changes existing records?",
                    "CREATE", "UPDATE", "DROP", "SELECT", 1,
                    "UPDATE modifies existing rows in a table.");
            addBankQuestion(bank, "Which SQL command removes rows from a table?",
                    "ALTER", "DELETE", "GRANT", "SELECT", 1,
                    "DELETE removes selected rows from a table.");
            addBankQuestion(bank, "What is a foreign key used for?",
                    "To link related tables", "To sort a table", "To encrypt a database", "To rename columns", 0,
                    "A foreign key references a key in another or the same table to establish a relationship.");
            addBankQuestion(bank, "Which clause sorts query results?",
                    "WHERE", "ORDER BY", "HAVING", "VALUES", 1,
                    "ORDER BY sorts the returned rows by one or more columns.");
            addBankQuestion(bank, "What does DBMS stand for?",
                    "Database Management System", "Data Backup Memory Store", "Digital Base Machine Setup", "Database Method Syntax", 0,
                    "A DBMS is software used to define, create, maintain, and control databases.");
            addBankQuestion(bank, "Which normal form removes repeating groups and requires atomic values?",
                    "1NF", "2NF", "3NF", "BCNF only", 0,
                    "First Normal Form requires each field to contain an atomic value.");
            addBankQuestion(bank, "In MongoDB, data is commonly stored as which format?",
                    "JSON-like BSON documents", "CSV rows only", "HTML pages", "Plain text paragraphs", 0,
                    "MongoDB stores records as BSON documents, a binary JSON-like format.");
            addBankQuestion(bank, "Which SQL function counts rows?",
                    "SUM()", "AVG()", "COUNT()", "ROUND()", 2,
                    "COUNT returns the number of rows or non-null values, depending on its argument.");
            addBankQuestion(bank, "What is a database transaction expected to satisfy under ACID?",
                    "Atomicity, Consistency, Isolation, Durability", "Access, Control, Index, Data", "Array, Class, Inheritance, Design", "Accuracy, Cache, Input, Delete", 0,
                    "ACID describes four key properties of reliable database transactions.");

        } else if (value.contains("operating system") || value.equals("os")
                || value.contains("process") || value.contains("scheduling")) {

            addBankQuestion(bank, "Which part of an operating system manages processes?",
                    "Process scheduler", "Text editor", "Web browser", "Compiler only", 0,
                    "The process scheduler decides which ready process gets CPU time.");

            addBankQuestion(bank, "Which scheduling algorithm gives each process a fixed time slice?",
                    "FCFS", "SJF", "Round Robin", "Priority only", 2,
                    "Round Robin assigns each ready process a time quantum.");

            addBankQuestion(bank, "What is a deadlock?",
                    "A process finishing normally",
                    "Processes waiting indefinitely for resources held by each other",
                    "A computer restarting",
                    "A file being copied", 1,
                    "Deadlock can occur when processes wait in a cycle for resources.");

            addBankQuestion(bank, "Which memory management technique divides memory into fixed-size blocks?",
                    "Paging", "Spooling", "Scheduling", "Parsing", 0,
                    "Paging divides virtual memory into pages and physical memory into frames.");

            addBankQuestion(bank, "A program in execution is called a:",
                    "File", "Process", "Folder", "Thread queue", 1,
                    "A process is an instance of a program that is currently executing.");

            addBankQuestion(bank, "Which state means a process is waiting to be assigned the CPU?",
                    "Ready", "Terminated", "Blocked only", "New only", 0,
                    "A ready process is in memory and waiting for CPU allocation.");
            addBankQuestion(bank, "What is a thread?",
                    "A lightweight unit of execution within a process", "A storage device", "A file system", "A network address", 0,
                    "Threads are execution paths that share a process's resources.");
            addBankQuestion(bank, "Which scheduling algorithm serves processes in arrival order?",
                    "Round Robin", "First Come First Served", "Shortest Remaining Time", "Priority preemption only", 1,
                    "FCFS schedules processes in the order they arrive in the ready queue.");
            addBankQuestion(bank, "What is a semaphore commonly used for?",
                    "Process synchronization", "Image editing", "Disk formatting", "File compression", 0,
                    "Semaphores coordinate access to shared resources among concurrent processes.");
            addBankQuestion(bank, "Which condition occurs when processes wait forever due to resource dependencies?",
                    "Deadlock", "Compilation", "Paging", "Booting", 0,
                    "Deadlock is a state where processes cannot proceed because each waits for resources held by others.");
            addBankQuestion(bank, "What is virtual memory?",
                    "A technique that gives processes an address space beyond physical RAM", "A faster CPU", "A backup battery", "A type of keyboard", 0,
                    "Virtual memory uses address translation and storage to provide a large logical memory space.");
            addBankQuestion(bank, "Which memory is usually volatile?",
                    "RAM", "ROM", "SSD", "DVD", 0,
                    "RAM normally loses its contents when power is removed.");
            addBankQuestion(bank, "What is the role of a file system?",
                    "Organize and manage files on storage", "Schedule CPU processes", "Translate Java code", "Control screen brightness", 0,
                    "A file system organizes, stores, retrieves, and manages files and directories.");
            addBankQuestion(bank, "Which technique moves inactive memory pages to secondary storage?",
                    "Swapping", "Parsing", "Threading", "Formatting", 0,
                    "Swapping moves processes or pages between main memory and secondary storage.");
            addBankQuestion(bank, "What is the kernel?",
                    "The core part of an operating system", "A web browser", "A database table", "A text document", 0,
                    "The kernel manages core system resources such as CPU, memory, and devices.");

        } else if (value.contains("web") || value.contains("html")
                || value.contains("css") || value.contains("javascript")
                || value.contains("react") || value.contains("frontend")) {

            addBankQuestion(bank, "What is the primary purpose of HTML?",
                    "Styling a page", "Structuring web content", "Managing a database", "Hosting a server", 1,
                    "HTML defines the structure and content of a web page.");

            addBankQuestion(bank, "Which technology is mainly used to style web pages?",
                    "SQL", "CSS", "JVM", "HTTP", 1,
                    "CSS controls presentation, layout, colors, and typography.");

            addBankQuestion(bank, "Which HTTP method is commonly used to retrieve a resource?",
                    "POST", "DELETE", "GET", "PATCH", 2,
                    "GET requests a representation of a resource from a server.");

            addBankQuestion(bank, "In React, what is a component?",
                    "A reusable part of the user interface",
                    "A database table",
                    "A network cable",
                    "An operating system process", 0,
                    "React components are reusable building blocks of user interfaces.");

            addBankQuestion(bank, "Which language is primarily used to add behavior to web pages in the browser?",
                    "JavaScript", "SQL", "XML only", "C", 0,
                    "JavaScript adds interactivity and behavior to browser-based pages.");

            addBankQuestion(bank, "Which HTML element creates a hyperlink?",
                    "<a>", "<p>", "<img>", "<table>", 0,
                    "The anchor element creates links to other pages or resources.");
            addBankQuestion(bank, "Which HTML element is used to display an image?",
                    "<image>", "<img>", "<picture-src>", "<media>", 1,
                    "The img element embeds an image in an HTML page.");
            addBankQuestion(bank, "Which CSS property changes text color?",
                    "font-style", "background", "color", "display", 2,
                    "The color property sets the foreground color of text.");
            addBankQuestion(bank, "Which CSS layout system is designed for one-dimensional layouts?",
                    "Flexbox", "SQL", "DOM", "HTTP", 0,
                    "Flexbox is commonly used to arrange items in a row or column.");
            addBankQuestion(bank, "What does DOM stand for?",
                    "Document Object Model", "Data Output Method", "Digital Order Map", "Document Oriented Module", 0,
                    "The DOM represents a web document as a tree of objects.");
            addBankQuestion(bank, "Which JavaScript keyword declares a block-scoped variable that can be reassigned?",
                    "const", "let", "static", "package", 1,
                    "let declares a block-scoped variable that can be reassigned.");
            addBankQuestion(bank, "What is the purpose of an API?",
                    "Allow software systems to communicate", "Style a web page", "Store only images", "Replace the operating system", 0,
                    "An API defines how software components or services communicate.");
            addBankQuestion(bank, "Which HTTP status code commonly means 'Not Found'?",
                    "200", "301", "404", "500", 2,
                    "HTTP 404 indicates that the requested resource was not found.");
            addBankQuestion(bank, "In React, which hook is commonly used to manage component state?",
                    "useState", "useRouteOnly", "useTable", "useServer", 0,
                    "useState adds state to a functional React component.");
            addBankQuestion(bank, "Which tool is commonly used to install JavaScript project packages?",
                    "npm", "JVM", "SQLite", "ADB only", 0,
                    "npm is a package manager commonly used in JavaScript and Node.js projects.");

        } else if (value.contains("artificial intelligence") || value.equals("ai")
                || value.contains("machine learning") || value.contains("neural network")) {

            addBankQuestion(bank, "What is the main goal of machine learning?",
                    "To make systems learn patterns from data",
                    "To replace all databases",
                    "To increase screen brightness",
                    "To remove computer networks", 0,
                    "Machine learning algorithms learn patterns from data to make predictions or decisions.");

            addBankQuestion(bank, "Which type of learning uses labeled training examples?",
                    "Unsupervised learning", "Supervised learning",
                    "Reinforcement learning only", "Random search", 1,
                    "Supervised learning trains on examples that include target labels.");

            addBankQuestion(bank, "What is a dataset?",
                    "A collection of data used for analysis or training",
                    "A programming language",
                    "A computer processor",
                    "A network protocol", 0,
                    "A dataset is an organized collection of data.");

            addBankQuestion(bank, "Which metric is commonly used to evaluate classification accuracy?",
                    "Accuracy", "Page size", "CPU temperature", "Pixel density", 0,
                    "Accuracy is the proportion of predictions that are correct.");

            addBankQuestion(bank, "What does AI stand for?",
                    "Automated Internet", "Artificial Intelligence",
                    "Advanced Interface", "Applied Information", 1,
                    "AI stands for Artificial Intelligence.");

            addBankQuestion(bank, "Which learning approach finds patterns in data without labels?",
                    "Supervised learning", "Unsupervised learning", "Manual coding", "Rule compilation", 1,
                    "Unsupervised learning explores data without provided target labels.");
            addBankQuestion(bank, "What is a feature in machine learning?",
                    "An input variable used by a model", "A monitor setting", "A programming error", "A database password", 0,
                    "Features are measurable input attributes used to make predictions.");
            addBankQuestion(bank, "What is a label in supervised learning?",
                    "The target value to predict", "The file extension", "The CPU model", "The dataset folder name", 0,
                    "A label is the known target output associated with a training example.");
            addBankQuestion(bank, "Which task predicts a continuous numeric value?",
                    "Classification", "Regression", "Clustering", "Tokenization", 1,
                    "Regression models predict continuous values such as price or temperature.");
            addBankQuestion(bank, "Which task assigns an input to a category?",
                    "Regression", "Classification", "Compression", "Sorting only", 1,
                    "Classification predicts a discrete class or category.");
            addBankQuestion(bank, "What is overfitting?",
                    "A model learns training data too closely and generalizes poorly", "A model has no parameters", "A dataset is deleted", "A computer overheats", 0,
                    "An overfit model performs well on training data but poorly on unseen data.");
            addBankQuestion(bank, "Why is a test dataset used?",
                    "To evaluate performance on unseen data", "To train the model repeatedly", "To change labels", "To store source code", 0,
                    "Test data estimates how well a trained model performs on new examples.");
            addBankQuestion(bank, "What is an epoch in model training?",
                    "One complete pass through the training dataset", "One feature", "A database row", "A type of neural network", 0,
                    "An epoch means the model has processed the full training dataset once.");
            addBankQuestion(bank, "Which neural network layer commonly applies learned weights to inputs?",
                    "Dense layer", "Input file", "Folder layer", "Network cable", 0,
                    "A dense layer computes weighted combinations of its input values.");
            addBankQuestion(bank, "What is the purpose of a confusion matrix?",
                    "Summarize classification predictions and errors", "Compress a model", "Create a user interface", "Store images", 0,
                    "A confusion matrix compares predicted classes with actual classes.");

        } else if (value.contains("hci") || value.contains("human computer")
                || value.contains("usability") || value.contains("interface design")) {

            addBankQuestion(bank, "What is the main focus of Human-Computer Interaction (HCI)?",
                    "Interaction between people and computer systems",
                    "Only computer hardware repair",
                    "Database backup only",
                    "Network routing only", 0,
                    "HCI studies and improves how people interact with interactive systems.");

            addBankQuestion(bank, "What does usability mainly describe?",
                    "How easy and effective a system is to use",
                    "How expensive a computer is",
                    "How fast a network cable is",
                    "How many files a disk stores", 0,
                    "Usability concerns effectiveness, efficiency, and user satisfaction.");

            addBankQuestion(bank, "Which design approach involves users throughout the design process?",
                    "User-Centered Design", "Waterfall coding only",
                    "Hardware abstraction", "Batch processing", 0,
                    "User-Centered Design considers users and their needs throughout development.");

            addBankQuestion(bank, "What is a prototype in interface design?",
                    "An early model used to explore and test a design",
                    "The final production database",
                    "A network firewall",
                    "A compiled operating system", 0,
                    "A prototype helps evaluate ideas before the final product is built.");

            addBankQuestion(bank, "Which principle helps users understand what actions are possible?",
                    "Affordance", "Encryption", "Normalization", "Fragmentation", 0,
                    "Affordances suggest how an object or interface element can be used.");

            addBankQuestion(bank, "What does feedback mean in interface design?",
                    "The system informs users about the result of their actions", "The app deletes user input", "The screen hides all controls", "The system changes its password", 0,
                    "Feedback communicates system status and the outcome of user actions.");
            addBankQuestion(bank, "Which usability heuristic encourages consistent words and actions?",
                    "Consistency and standards", "Aesthetic only", "Memory overload", "Random behavior", 0,
                    "Consistency helps users recognize familiar patterns across an interface.");
            addBankQuestion(bank, "What is a user persona?",
                    "A research-based representation of a user group", "A programming language", "A database key", "A screen resolution", 0,
                    "Personas summarize common goals, needs, and behaviors of target users.");
            addBankQuestion(bank, "Why is accessibility important in interface design?",
                    "It helps people with different abilities use the system", "It makes all text smaller", "It removes navigation", "It limits users", 0,
                    "Accessible design reduces barriers for people with different abilities and needs.");
            addBankQuestion(bank, "What is a wireframe?",
                    "A basic layout sketch of an interface", "A finished database", "A network protocol", "A programming compiler", 0,
                    "Wireframes show structure and content placement before detailed visual design.");
            addBankQuestion(bank, "Which evaluation method asks users to perform tasks while observed?",
                    "Usability testing", "Code compilation", "Database normalization", "Load balancing", 0,
                    "Usability testing observes users completing tasks to identify design problems.");
            addBankQuestion(bank, "What does error prevention aim to do?",
                    "Reduce the chance of users making mistakes", "Hide all messages", "Increase the number of steps", "Disable validation", 0,
                    "Good design prevents errors through constraints, clear choices, and validation.");
            addBankQuestion(bank, "What is a mental model?",
                    "A user's understanding of how a system works", "A system backup", "A screen animation", "A database schema", 0,
                    "Mental models are users' internal expectations about system behavior.");
            addBankQuestion(bank, "Which design principle makes system status visible?",
                    "Visibility of system status", "Data encryption", "Code reuse", "Normalization", 0,
                    "Users should receive timely information about what the system is doing.");
            addBankQuestion(bank, "What is the purpose of user-centered design?",
                    "Design around users, their needs, and context", "Design only for developers", "Avoid user feedback", "Remove usability testing", 0,
                    "User-centered design involves users and focuses on their needs throughout development.");

        } else {
            return bank;
        }

        return bank;
    }

    private void addBankQuestion(
            ArrayList<JSONObject> bank,
            String question,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            int correctAnswer,
            String explanation
    ) {
        try {
            JSONObject item = new JSONObject();
            JSONArray options = new JSONArray();

            options.put(optionA);
            options.put(optionB);
            options.put(optionC);
            options.put(optionD);

            item.put("question", question);
            item.put("options", options);
            item.put("answer", correctAnswer);
            item.put("explanation", explanation);

            bank.add(item);

        } catch (Exception ignored) {
            // Skip a malformed local backup item.
        }
    }

    // DISPLAY QUESTION

    private void showQuestion() {

        if (currentQuestion < 0 || currentQuestion >= questions.size()) {
            return;
        }

        try {

            JSONObject question = questions.get(currentQuestion);

            tvProgress.setText(
                    "QUESTION " + (currentQuestion + 1)
                            + " OF " + questions.size()
            );

            tvProgress.setTextColor(PURPLE);
            tvProgress.setTypeface(null, Typeface.BOLD);
            tvProgress.setTextSize(15);

            tvQuestion.setText(
                    question.getString("question")
            );

            tvQuestion.setTextColor(DARK_PURPLE);
            tvQuestion.setTypeface(null, Typeface.BOLD);
            tvQuestion.setTextSize(19);

            rgOptions.removeAllViews();
            rgOptions.clearCheck();

            selectedAnswer = -1;

            JSONArray options = question.getJSONArray("options");

            for (int i = 0; i < options.length(); i++) {

                RadioButton radioButton = new RadioButton(this);

                radioButton.setId(View.generateViewId());

                radioButton.setText(options.getString(i));
                radioButton.setTextColor(DARK_PURPLE);
                radioButton.setTextSize(16);
                radioButton.setPadding(16, 18, 16, 18);
                radioButton.setButtonTintList(
                        android.content.res.ColorStateList.valueOf(PURPLE)
                );

                rgOptions.addView(radioButton);
            }

            rgOptions.setOnCheckedChangeListener(
                    (group, checkedId) -> {

                        selectedAnswer = -1;

                        for (int i = 0; i < group.getChildCount(); i++) {

                            View child = group.getChildAt(i);

                            if (child.getId() == checkedId) {
                                selectedAnswer = i;
                                break;
                            }
                        }
                    }
            );

            btnNext.setText(
                    currentQuestion == questions.size() - 1
                            ? "Finish Quiz"
                            : "Next Question"
            );

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Unable to display question.",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // CHECK ANSWER

    private void nextQuestion() {

        if (selectedAnswer == -1) {

            Toast.makeText(
                    this,
                    "Please select an answer first.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        try {

            JSONObject question = questions.get(currentQuestion);

            int correctAnswer = question.getInt("answer");

            userAnswers.add(selectedAnswer);

            if (selectedAnswer == correctAnswer) {
                score++;
            }

            currentQuestion++;

            if (currentQuestion < questions.size()) {

                showQuestion();

            } else {

                showResult();
            }

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Error checking answer.",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // RESULT SCREEN

    private void showResult() {

        showResultScreen();

        int total = questions.size();

        int percentage = total > 0
                ? Math.round((score * 100f) / total)
                : 0;

        String performance;

        if (percentage >= 80) {

            performance = "Excellent Performance!";

        } else if (percentage >= 60) {

            performance = "Good Job! Keep Practicing.";

        } else if (percentage >= 40) {

            performance = "Good Effort! You Can Improve.";

        } else {

            performance = "Keep Learning and Try Again!";
        }

        saveQuizResult(total, percentage);

        // SCORE DESIGN

        SpannableStringBuilder scoreText =
                new SpannableStringBuilder();

        appendStyled(
                scoreText,
                "QUIZ COMPLETED\n\n",
                PURPLE,
                true,
                true,
                22
        );

        appendStyled(
                scoreText,
                score + " / " + total + "\n",
                DARK_PURPLE,
                true,
                false,
                34
        );

        appendStyled(
                scoreText,
                percentage + "% SCORE\n\n",
                GREEN,
                true,
                false,
                24
        );

        appendStyled(
                scoreText,
                performance,
                PURPLE,
                true,
                false,
                18
        );

        tvScore.setText(scoreText);
        tvScore.setGravity(Gravity.CENTER);
        tvScore.setTextColor(DARK_PURPLE);
        tvScore.setPadding(16, 28, 16, 28);

        // ANSWER REVIEW

        SpannableStringBuilder review =
                new SpannableStringBuilder();

        appendStyled(
                review,
                "DETAILED ANSWER REVIEW\n\n",
                PURPLE,
                true,
                true,
                21
        );

        for (int i = 0; i < questions.size(); i++) {

            try {

                JSONObject question = questions.get(i);

                JSONArray options =
                        question.getJSONArray("options");

                int correct = question.getInt("answer");

                int selected = userAnswers.get(i);

                boolean isCorrect = selected == correct;

                appendStyled(
                        review,
                        "QUESTION " + String.format(Locale.getDefault(),
                                "%02d", i + 1) + "\n",
                        PURPLE,
                        true,
                        true,
                        16
                );

                appendStyled(
                        review,
                        question.getString("question") + "\n\n",
                        DARK_PURPLE,
                        true,
                        false,
                        17
                );

                appendStyled(
                        review,
                        "YOUR ANSWER\n",
                        DARK_PURPLE,
                        true,
                        true,
                        14
                );

                appendStyled(
                        review,
                        options.getString(selected) + "\n",
                        isCorrect ? GREEN : RED,
                        true,
                        false,
                        16
                );

                appendStyled(
                        review,
                        isCorrect
                                ? "✓ CORRECT ANSWER\n\n"
                                : "✗ INCORRECT ANSWER\n\n",
                        isCorrect ? GREEN : RED,
                        true,
                        false,
                        15
                );

                appendStyled(
                        review,
                        "CORRECT ANSWER\n",
                        DARK_PURPLE,
                        true,
                        true,
                        14
                );

                appendStyled(
                        review,
                        options.getString(correct) + "\n\n",
                        GREEN,
                        true,
                        false,
                        16
                );

                appendStyled(
                        review,
                        "EXPLANATION\n",
                        PURPLE,
                        true,
                        true,
                        14
                );

                appendStyled(
                        review,
                        question.optString(
                                "explanation",
                                "No explanation available."
                        ) + "\n\n",
                        LIGHT_TEXT,
                        false,
                        false,
                        15
                );

                appendStyled(
                        review,
                        "────────────────────────\n\n",
                        PURPLE,
                        false,
                        false,
                        14
                );

            } catch (Exception ignored) {
                // Continue displaying remaining review items.
            }
        }

        tvReview.setText(review);
        tvReview.setTextColor(DARK_PURPLE);
        tvReview.setTextSize(15);
        tvReview.setPadding(16, 20, 16, 24);
    }

    // SAVE RESULT TO FIRESTORE

    private void saveQuizResult(int total, int percentage) {

        if (isSaving) {
            return;
        }

        if (auth.getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login to save quiz result.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        isSaving = true;

        String uid = auth.getCurrentUser().getUid();

        Map<String, Object> quizData = new HashMap<>();

        quizData.put("topic", currentTopic);
        quizData.put("score", score);
        quizData.put("totalQuestions", total);
        quizData.put("percentage", percentage);
        quizData.put("createdAt", FieldValue.serverTimestamp());

        db.collection("users")
                .document(uid)
                .collection("quizResults")
                .add(quizData)
                .addOnSuccessListener(documentReference -> {

                    isSaving = false;

                    Toast.makeText(
                            QuizActivity.this,
                            "Quiz result saved successfully!",
                            Toast.LENGTH_SHORT
                    ).show();

                })
                .addOnFailureListener(e -> {

                    isSaving = false;

                    Toast.makeText(
                            QuizActivity.this,
                            "Could not save result: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // TEXT STYLING HELPER

    private void appendStyled(
            SpannableStringBuilder builder,
            String text,
            int color,
            boolean bold,
            boolean underline,
            int size
    ) {

        int start = builder.length();

        builder.append(text);

        int end = builder.length();

        builder.setSpan(
                new ForegroundColorSpan(color),
                start,
                end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );

        if (bold) {

            builder.setSpan(
                    new StyleSpan(Typeface.BOLD),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        if (underline) {

            builder.setSpan(
                    new UnderlineSpan(),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        builder.setSpan(
                new AbsoluteSizeSpan(size, true),
                start,
                end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );
    }

    // RESTART QUIZ

    private void restartQuiz() {

        questions.clear();
        userAnswers.clear();

        currentQuestion = 0;
        score = 0;
        selectedAnswer = -1;

        currentTopic = "";

        isGenerating = false;

        rgOptions.removeAllViews();

        etTopic.setText("");
        spQuestionCount.setSelection(0);

        btnGenerate.setEnabled(true);
        btnGenerate.setText("Generate Quiz");

        showSetupScreen();
    }
}