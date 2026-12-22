package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.ui.components.ExamCelebration;

import com.example.englishvocabularyapp.domain.exam.ExamPolicy;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.view.View;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class VocabularyExamActivity extends LearningSectionActivity {
    private static final String EXTRA_PRACTICE_EXAM = "practice_exam";
    static final String EXTRA_PICK_WORDS_FIRST = "pick_words_first";
    static final String EXTRA_PRESELECTED_IDS = "preselected_ids";
    private static final String EXTRA_RETRY_PRACTICE = "retry_practice";
    private static final String EXTRA_RETRY_NAME = "retry_name";
    private static final String EXTRA_RETRY_THRESHOLD = "retry_threshold";
    private static final String EXTRA_RETRY_TIME = "retry_time";
    private String uid;
    private VocabularyStore store;
    private WordSpeaker speaker;
    private ListenerRegistration catalog;
    private ArrayList<ExamQuestion> questions;
    private String[] answers;
    private int index;
    private long deadline;
    private CountDownTimer timer;
    private TextView time;
    private boolean submitted;
    private long studyStartedAt = -1;
    private String checkpoint;
    private boolean keepCheckpointOnFinish;
    private boolean checkedSavedCheckpoint;
    private boolean practiceExam;
    private final ExamSetupForm setupForm = new ExamSetupForm(this);

    static Intent intent(Context context, boolean pickWordsFirst) {
        return new Intent(context, VocabularyExamActivity.class)
                .putExtra(EXTRA_PICK_WORDS_FIRST, pickWordsFirst);
    }

    static Intent intentWithWords(Context context, ArrayList<String> wordIds) {
        return new Intent(context, VocabularyExamActivity.class)
                .putExtra(EXTRA_PICK_WORDS_FIRST, true)
                .putStringArrayListExtra(EXTRA_PRESELECTED_IDS, wordIds);
    }

    static Intent intentRetry(Context context, long time, boolean practice, String name, int threshold) {
        return new Intent(context, VocabularyExamActivity.class)
                .putExtra(EXTRA_RETRY_PRACTICE, practice)
                .putExtra(EXTRA_RETRY_NAME, name)
                .putExtra(EXTRA_RETRY_THRESHOLD, threshold)
                .putExtra(EXTRA_RETRY_TIME, time);
    }

    String examTitle() {
        return getString(practiceExam ? R.string.exam_training_exam_title : R.string.mock_test);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        practiceExam = getIntent().getBooleanExtra(EXTRA_PRACTICE_EXAM, false);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        store = new VocabularyStore(this);
        setupForm.initialize(store);
        speaker = new WordSpeaker(this);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                confirmExamExit(VocabularyExamActivity.this::finish);
            }
        });
        long retryTime = getIntent().getLongExtra(EXTRA_RETRY_TIME, -1L);
        if (retryTime > 0L) {
            screen(getString(R.string.exam_restore_title), R.layout.activity_exam_restore);
            String recordKey = LearningData.key(LearningData.EXAMS, String.valueOf(retryTime));
            String recordId = recordKey.substring(recordKey.indexOf('/') + 1);
            DocumentReference examRecord = FirebaseManager.getInstance().getUsersRef()
                    .document(uid).collection(LearningData.EXAMS)
                    .document(recordId);
            examRecord.get().addOnCompleteListener(this, task -> {
                if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) {
                    Toast.makeText(this, R.string.exam_retry_load_firebase_error, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                Object payload = task.getResult().get("payload");
                if (!(payload instanceof String)) {
                    Toast.makeText(this, R.string.exam_retry_missing_data, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                try {
                    JSONObject record = new JSONObject((String) payload);
                    JSONArray retryQuestions = record.optJSONArray("questions");
                    if (retryQuestions == null || !restoreRetryQuestions(retryQuestions)) {
                        Toast.makeText(this, R.string.exam_retry_missing_data, Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    practiceExam = getIntent().getBooleanExtra(EXTRA_RETRY_PRACTICE, false);
                    setupForm.examName = getIntent().getStringExtra(EXTRA_RETRY_NAME);
                    if (setupForm.examName == null) setupForm.examName = "";
                    setupForm.passThreshold = getIntent().getIntExtra(EXTRA_RETRY_THRESHOLD, 80);
                    deadline = 0L;
                    setupForm.hideKeyboard();
                    try { question(); } catch (RuntimeException error) {
                        Toast.makeText(this, R.string.exam_retry_display_error, Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    startTimer();
                } catch (JSONException ignored) {
                    Toast.makeText(this, R.string.exam_retry_invalid_data, Toast.LENGTH_LONG).show();
                    finish();
                }
            });
            return;
        }
        if (state != null && state.getString("checkpoint") != null) {
            restoreCheckpoint(state);
        } else {
            setupForm.restoreSelection(state);
            setupForm.show(state);
            catalog = CatalogRepository.watch(this, () -> {
                store.reload();
                refreshSourceCount();
            });
            if (state == null && !setupForm.hasSelection()) {
                checkSavedCheckpoint();
            }
        }
    }

    private void checkSavedCheckpoint() {
        if (checkedSavedCheckpoint || uid == null || questions != null) return;
        checkedSavedCheckpoint = true;
        checkpointReference().get().addOnCompleteListener(this, task -> {
            if (isFinishing() || isDestroyed() || questions != null) return;
            if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
            if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) return;
            DocumentSnapshot doc = task.getResult();
            if (Boolean.TRUE.equals(doc.getBoolean("submitted"))) return;
            View content = getLayoutInflater().inflate(R.layout.dialog_exam_resume, null);
            Object rawAnswers = doc.get("answers");
            Object rawQuestions = doc.get("questions");
            int totalQ = rawQuestions instanceof List ? ((List<?>) rawQuestions).size() : 0;
            int doneQ = 0;
            if (rawAnswers instanceof List) {
                for (Object a : (List<?>) rawAnswers) {
                    if (a instanceof String && !((String) a).trim().isEmpty()) doneQ++;
                }
            }
            TextView sub = content.findViewById(R.id.examResumeSubtitle);
            sub.setText(totalQ > 0
                    ? getString(R.string.exam_resume_progress, doneQ, totalQ)
                    : getString(R.string.exam_progress_saved));
            androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                    .setView(content)
                    .create();
            content.findViewById(R.id.examResumeDiscard).setOnClickListener(v -> {
                dialog.dismiss();
                checkpoint = "active";
                deleteCheckpoint();
            });
            content.findViewById(R.id.examResumeContinue).setOnClickListener(v -> {
                dialog.dismiss();
                if (questions != null) return;
                if (restoreCheckpoint(doc)) {
                    checkpoint = "active";
                    if (deadline > 0 && deadline <= System.currentTimeMillis()) {
                        result(true);
                    } else {
                        question();
                        startTimer();
                    }
                } else {
                    message(getString(R.string.exam_resume_restore_error));
                }
            });
            stylePopupDialog(dialog);
            dialog.show();
        });
    }

    private void refreshSourceCount() {
        if (questions != null) return;
        setupForm.updateAvailableCount();
    }

    void beginExam(ArrayList<ExamQuestion> questions, int minutes) {
        this.questions = questions;
        answers = new String[questions.size()];
        deadline = minutes <= 0 ? 0L : System.currentTimeMillis() + minutes * 60000L;
        setupForm.hideKeyboard();
        question();
        startTimer();
    }

    private int answeredCount() {
        if (answers == null) return 0;
        int done = 0;
        for (int i = 0; i < answers.length; i++) if (answered(i)) done++;
        return done;
    }

    private void stylePopupDialog(androidx.appcompat.app.AlertDialog dialog) {
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
                int horizontalMargin = dp(20);
                int width = getResources().getDisplayMetrics().widthPixels - horizontalMargin * 2;
                dialog.getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
    }

    android.graphics.drawable.GradientDrawable roundedRect(int fill, int stroke, int radiusDp) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(radiusDp));
        if (stroke != 0) bg.setStroke(dp(1), stroke);
        return bg;
    }

    private void question() {
        screen(examTitle(), R.layout.activity_exam_question);
        new ExamQuestionRenderer(this).render(questions, answers, index, answeredCount(), speaker);
    }

    void bindTimer(TextView label) {
        time = label;
        updateTimer();
    }

    void moveBy(int offset) {
        move(index + offset);
    }

    private void showRetryConfirmation(JSONArray retryQuestions) {
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_retry, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examRetryCancel).setOnClickListener(v -> dialog.dismiss());
        content.findViewById(R.id.examRetryConfirm).setOnClickListener(v -> {
            dialog.dismiss();
            if (questions == null || questions.isEmpty()) {
                Toast.makeText(this, R.string.exam_retry_missing_data, Toast.LENGTH_LONG).show();
                return;
            }
            answers = new String[questions.size()];
            submitted = false;
            index = 0;
            deadline = 0L;
            keepCheckpointOnFinish = false;
            studyStartedAt = System.currentTimeMillis();
            setupForm.hideKeyboard();
            question();
            startTimer();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        dialog.show();
    }

    void showSubmitDialog() {
        int done = answeredCount();
        int totalQ = questions.size();
        int remaining = totalQ - done;
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_submit, null);
        TextView subtitle = content.findViewById(R.id.examSubmitSubtitle);
        subtitle.setText(getString(R.string.exam_answered_count, done, totalQ));
        TextView messageTv = content.findViewById(R.id.examSubmitMessage);
        if (remaining > 0) {
            messageTv.setText(getString(R.string.exam_submit_remaining_message, remaining));
        } else {
            messageTv.setText(R.string.exam_submit_complete_message);
        }
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examSubmitCancel).setOnClickListener(v -> dialog.dismiss());
        content.findViewById(R.id.examSubmitConfirm).setOnClickListener(v -> {
            dialog.dismiss();
            result(true);
        });
        stylePopupDialog(dialog);
        dialog.show();
    }

    void showQuestionList() {
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_question_list, null);
        int done = answeredCount();
        int totalQ = answers.length;
        TextView countBadge = content.findViewById(R.id.examListCount);
        countBadge.setText(getString(R.string.exam_progress_count, done, totalQ));

        content.findViewById(R.id.currentDot).setBackground(roundedRect(0xFF3453C6, 0, 999));
        content.findViewById(R.id.answeredDot).setBackground(roundedRect(0xFF087960, 0, 999));
        content.findViewById(R.id.pendingDot).setBackground(roundedRect(0xFFD6DCE9, 0, 999));

        LinearLayout grid = content.findViewById(R.id.examListGrid);
        grid.removeAllViews();
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();

        int columns = 5;
        int rows = (totalQ + columns - 1) / columns;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (r > 0) rowParams.topMargin = dp(8);
            for (int c = 0; c < columns; c++) {
                int pos = r * columns + c;
                if (pos >= totalQ) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(42), 1);
                    if (c > 0) sp.setMarginStart(dp(8));
                    row.addView(spacer, sp);
                    continue;
                }
                boolean isCurrent = pos == index;
                boolean isDone = answered(pos);
                TextView cell = new TextView(this);
                cell.setText(String.valueOf(pos + 1));
                cell.setTextSize(14);
                cell.setTypeface(null, android.graphics.Typeface.BOLD);
                cell.setGravity(Gravity.CENTER);
                if (isCurrent) {
                    cell.setBackground(roundedRect(0xFF3453C6, 0xFF3453C6, 12));
                    cell.setTextColor(0xFFFFFFFF);
                } else if (isDone) {
                    cell.setBackground(roundedRect(0xFFE8F7F2, 0xFF087960, 12));
                    cell.setTextColor(0xFF087960);
                } else {
                    cell.setBackground(roundedRect(0xFFF6F8FC, 0xFFE2E8F4, 12));
                    cell.setTextColor(0xFF585F79);
                }
                cell.setClickable(true);
                cell.setFocusable(true);
                cell.setOnClickListener(v -> {
                    dialog.dismiss();
                    move(pos);
                });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(42), 1);
                if (c > 0) cp.setMarginStart(dp(8));
                row.addView(cell, cp);
            }
            grid.addView(row, rowParams);
        }

        content.findViewById(R.id.examListClose).setOnClickListener(v -> dialog.dismiss());
        stylePopupDialog(dialog);
        dialog.show();
    }

    static String[] matchSelections(String answer) {
        if (answer == null) return new String[]{"", ""};
        String[] parts = answer.split("\n", -1);
        return parts.length == 2 ? parts : new String[]{"", ""};
    }

    String instruction(ExamQuestion question) {
        if (question.instruction != null) return question.instruction;
        switch (question.type) {
            case 0: return getString(R.string.practice_ask_en_vi);
            case 1: return getString(R.string.practice_ask_vi_en);
            case 2: return getString(R.string.practice_ask_fill);
            case 3: return getString(R.string.practice_listen_replay);
            default: return getString(R.string.exam_match_instruction);
        }
    }

    private boolean answered(int i) {
        if (answers[i] == null || answers[i].trim().isEmpty()) return false;
        if (questions.get(i).type != 4) return true;
        String[] meanings = matchSelections(answers[i]);
        return !meanings[0].isEmpty() && !meanings[1].isEmpty();
    }
    private void move(int next) {
        if (submitted) return;
        ScrollView scroll =
                findViewById(R.id.sectionScroll);
        int scrollY = scroll == null ? 0 : scroll.getScrollY();
        speaker.stop();
        index = next;
        question();
        if (scroll == null) return;
        ScrollView rebuilt = findViewById(R.id.sectionScroll);
        if (rebuilt != null) rebuilt.post(() -> rebuilt.scrollTo(0, scrollY));
    }
    private void startTimer() {
        if (deadline == 0) return;
        timer = new CountDownTimer(Math.max(1, deadline - System.currentTimeMillis()), 250) {
            public void onTick(long left) { updateTimer(); }
            public void onFinish() { result(true); }
        }.start();
    }
    private void updateTimer() {
        if (time == null) return;
        if (deadline == 0) {
            time.setText(R.string.exam_time_unlimited);
            time.setTextColor(0xFF087960);
            time.setBackground(roundedRect(0xFFE8F7F2, 0xFFC6E8DC, 12));
            return;
        }
        long seconds = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        time.setText(getString(R.string.exam_time_remaining, seconds / 60, seconds % 60));
        boolean urgent = seconds < 60;
        time.setTextColor(urgent ? 0xFFBC3045 : 0xFF087960);
        time.setBackground(roundedRect(urgent ? 0xFFFFE9EF : 0xFFE8F7F2,
                urgent ? 0xFFF5CBD2 : 0xFFC6E8DC, 12));
    }

    private void result(boolean save) {
        if (save && submitted) return;
        flushStudyTime();
        submitted = true;
        if (timer != null) timer.cancel();
        speaker.stop();
        deleteCheckpoint();
        int correct = 0, skipped = 0;
        JSONArray rows = new JSONArray();
        int[] modeTotal = new int[ExamModeStyle.count()], modeRight = new int[ExamModeStyle.count()];
        for (int i = 0; i < answers.length; i++) {
            ExamQuestion q = questions.get(i);
            boolean hasAnswer = answered(i);
            boolean right = hasAnswer && (q.type == 2 ? PracticeQuestion.normalize(answers[i])
                    .equals(PracticeQuestion.normalize(q.correct)) : q.correct.equals(answers[i]));
            modeTotal[q.type]++;
            if (right) { correct++; modeRight[q.type]++; }
            if (!hasAnswer) skipped++;
            String prompt = q.audio == null ? q.prompt
                    : getString(R.string.exam_review_audio, q.audio);
            String answer = hasAnswer ? formatReviewAnswer(q, answers[i]) : "";
            rows.put(new ExamAnswerReview(prompt, instruction(q), answer,
                    formatReviewAnswer(q, q.correct), right).toJson());
        }
        int percent = correct * 100 / answers.length;
        boolean celebrate = ExamPolicy.passes(percent, setupForm.passThreshold);
        String score = getString(R.string.exam_result_score, correct, answers.length, percent + "%");
        if (setupForm.examName == null || setupForm.examName.trim().isEmpty()) setupForm.examName = examTitle();
        if (save && uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            try {
                long time = System.currentTimeMillis();
                JSONArray totals = new JSONArray(), right = new JSONArray();
                JSONArray retryQuestions = new JSONArray();
                for (int i = 0; i < ExamModeStyle.count(); i++) {
                    totals.put(modeTotal[i]);
                    right.put(modeRight[i]);
                }
                for (ExamQuestion question : questions) retryQuestions.put(ExamQuestionCodec.toJson(question));
                JSONObject record = new JSONObject()
                        .put("time", time)
                        .put("score", score)
                        .put("percent", percent)
                        .put("mode", examTitle())
                        .put("rows", rows)
                        .put("totals", totals)
                        .put("right", right)
                        .put("questions", retryQuestions)
                        .put("practice", practiceExam)
                        .put("name", setupForm.examName)
                        .put("threshold", setupForm.passThreshold)
                        .put("passed", ExamPolicy.passes(percent, setupForm.passThreshold));
                LearningData data = LearningData.get(this);
                if (data != null) {
                    data.put(LearningData.key(LearningData.EXAMS, String.valueOf(time)),
                            LearningData.fields(
                                    "time", time,
                                    "score", score,
                                    "percent", (long) percent,
                                    "mode", examTitle(),
                                    "payload", record.toString()
                            ));
                }
            } catch (JSONException error) {
                message(getString(R.string.exam_result_history_error));
            }
        }
        screen(getString(R.string.exam_result_title), R.layout.activity_exam_result);
        int wrong = answers.length - correct - skipped;
        int accent = celebrate ? 0xFF087960 : percent >= 50 ? 0xFF3453C6 : 0xFFBC3045;
        int badgeBg = celebrate ? 0xFFE8F7F2 : percent >= 50 ? 0xFFEDF2FF : 0xFFFFE9EF;
        int badgeStroke = celebrate ? 0xFFC6E8DC : percent >= 50 ? 0xFFD6E0FA : 0xFFF5CBD2;

        TextView percentBadge = body.findViewById(R.id.resultPercent);
        percentBadge.setText(percent + "%");
        percentBadge.setTextColor(accent);
        percentBadge.setBackground(roundedRect(badgeBg, badgeStroke, 999));

        TextView heading = body.findViewById(R.id.resultHeading);
        if (celebrate) heading.setText(R.string.exam_result_congratulations);
        else heading.setText(R.string.exam_result_completed);
        TextView scoreLabel = body.findViewById(R.id.resultScore);
        scoreLabel.setText(getString(R.string.exam_result_score_label, correct, answers.length));
        TextView status = body.findViewById(R.id.resultStatus);
        status.setText(getString(R.string.exam_result_status,
                getString(celebrate ? R.string.exam_result_passed : R.string.exam_result_not_passed),
                setupForm.passThreshold + "%"));
        status.setTextColor(accent);
        status.setBackground(roundedRect(badgeBg, badgeStroke, 12));

        bindResultStat(R.id.correctTile, R.id.correctCount, correct, 0xFFE8F7F2);
        bindResultStat(R.id.wrongTile, R.id.wrongCount, wrong, 0xFFFFE9EF);
        bindResultStat(R.id.skippedTile, R.id.skippedCount, skipped, 0xFFF1F4F9);
        body.findViewById(R.id.openExamHistory).setOnClickListener(view -> open(ExamHistoryActivity.class));
        body.findViewById(R.id.retryExam).setOnClickListener(v -> {
            try {
                JSONArray retryQuestions = new JSONArray();
                for (ExamQuestion question : questions) retryQuestions.put(ExamQuestionCodec.toJson(question));
                showRetryConfirmation(retryQuestions);
            } catch (JSONException error) {
                message(getString(R.string.exam_result_history_error));
            }
        });
        body.removeView(body.findViewById(R.id.answerPreview));
        ExamAnswerReview.render(this, rows);
        if (celebrate && save) ExamCelebration.play(findViewById(android.R.id.content));
    }

    private void bindResultStat(int tileId, int countId, int value, int background) {
        body.findViewById(tileId).setBackground(roundedRect(background, 0, 14));
        TextView count = body.findViewById(countId);
        count.setText(String.valueOf(value));
    }

    private static String formatReviewAnswer(ExamQuestion question, String answer) {
        if (question.type != 4 || question.matchWords == null) return answer;
        String[] meanings = answer.split("\n", 2);
        if (meanings.length != 2) return answer;
        return question.matchWords[0] + " → " + meanings[0] + "\n"
                + question.matchWords[1] + " → " + meanings[1];
    }

    private DocumentReference checkpointReference() {
        return FirebaseManager.getInstance().getUsersRef().document(uid)
                .collection(Constants.COLLECTION_EXAM_CHECKPOINTS).document("active");
    }

    private void restoreCheckpoint(Bundle state) {
        checkpoint = state.getString("checkpoint");
        screen(getString(R.string.exam_restore_title), R.layout.activity_exam_restore);
        showNotice(getString(R.string.exam_restore_title),
                getString(R.string.exam_restore_loading), R.color.primary_light);
        checkpointReference().get().addOnCompleteListener(this, task -> {
            if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
                finish();
                return;
            }
            if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()
                    || !restoreCheckpoint(task.getResult())) {
                screen(getString(R.string.exam_restore_failed_title), R.layout.activity_exam_restore);
                showNotice(getString(R.string.exam_restore_unavailable),
                        getString(R.string.exam_restore_failed_message), R.color.rose);
                showAction(R.id.sectionRetry, getString(R.string.exam_retry_restore),
                        () -> restoreCheckpoint(state));
                showAction(R.id.discardRestore, getString(R.string.exam_discard_restore), () -> {
                    deleteCheckpoint();
                    checkpoint = null;
                    setupForm.show(null);
                    catalog = CatalogRepository.watch(this, () -> {
                        store.reload();
                        refreshSourceCount();
                    });
                });
                return;
            }
            if (submitted) result(false);
            else if (deadline > 0 && deadline <= System.currentTimeMillis()) result(true);
            else {
                question();
                startTimer();
            }
        });
    }

    private boolean restoreCheckpoint(DocumentSnapshot document) {
        ExamCheckpointCodec.State state = ExamCheckpointCodec.read(document, ExamModeStyle.count());
        if (state == null) return false;
        questions = state.questions;
        answers = state.answers;
        index = state.index;
        deadline = state.deadline;
        submitted = state.submitted;
        return true;
    }

    private boolean restoreRetryQuestions(JSONArray rawQuestions) {
        ArrayList<ExamQuestion> restored = ExamQuestionCodec.readRetry(rawQuestions, ExamModeStyle.count());
        if (restored == null) return false;
        questions = restored;
        answers = new String[questions.size()];
        submitted = false;
        index = 0;
        studyStartedAt = System.currentTimeMillis();
        keepCheckpointOnFinish = false;
        return true;
    }

    private void saveCheckpoint() {
        if (questions == null || submitted || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        checkpoint = "active";
        checkpointReference().set(ExamCheckpointCodec.write(
                        uid, questions, answers, index, deadline, submitted))
                .addOnFailureListener(error ->
                        android.util.Log.e("VocabularyExam", "Could not save the active exam to Firebase", error));
    }

    private void deleteCheckpoint() {
        if (checkpoint == null || uid == null
                || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        checkpointReference().delete().addOnFailureListener(error ->
                android.util.Log.e("VocabularyExam", "Could not delete the completed exam checkpoint", error));
        checkpoint = null;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (questions == null) {
            setupForm.saveState(state);
            return;
        }
        saveCheckpoint();
        state.putString("checkpoint", checkpoint);
        state.putLong("deadline", deadline); state.putInt("index", index);
        state.putBoolean("submitted", submitted);
    }

    private void confirmExamExit(Runnable navigate) {
        if (questions == null || submitted) { navigate.run(); return; }
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_leave, null);
        TextView subtitle = content.findViewById(R.id.examLeaveSubtitle);
        subtitle.setText(getString(R.string.exam_resume_progress, answeredCount(), questions.size()));
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examLeaveSave).setOnClickListener(v -> {
            dialog.dismiss();
            keepCheckpointOnFinish = true;
            saveCheckpoint();
            navigate.run();
            if (!isFinishing()) finish();
        });
        content.findViewById(R.id.examLeaveSubmit).setOnClickListener(v -> {
            dialog.dismiss();
            keepCheckpointOnFinish = false;
            result(true);
        });
        content.findViewById(R.id.examLeaveResume).setOnClickListener(v -> dialog.dismiss());
        stylePopupDialog(dialog);
        dialog.show();
    }

    @Override protected void onResume() {
        super.onResume();
        if (studyStartedAt < 0 && !submitted) {
            studyStartedAt = SystemClock.elapsedRealtime();
        }
    }

    @Override protected void onPause() {
        flushStudyTime();
        saveCheckpoint();
        if (speaker != null) speaker.stop();
        super.onPause();
    }

    private void flushStudyTime() {
        if (studyStartedAt < 0 || submitted) {
            studyStartedAt = -1;
            return;
        }
        long elapsed = SystemClock.elapsedRealtime() - studyStartedAt;
        studyStartedAt = -1;
        if (questions != null && !questions.isEmpty() && elapsed > 0) {
            StudyClock.recordDuration(uid, elapsed);
        }
    }
    @Override protected void onDestroy() {
        if (timer != null) timer.cancel();
        if (speaker != null) speaker.close();
        if (catalog != null) catalog.remove();
        if (isFinishing() && !keepCheckpointOnFinish) deleteCheckpoint();
        super.onDestroy();
    }
}
