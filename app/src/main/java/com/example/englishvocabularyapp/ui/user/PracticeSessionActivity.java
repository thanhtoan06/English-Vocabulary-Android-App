package com.example.englishvocabularyapp.ui.user;

import static com.example.englishvocabularyapp.ui.user.LearningData.PRACTICE;
import static com.example.englishvocabularyapp.ui.user.LearningData.fields;
import static com.example.englishvocabularyapp.ui.user.LearningData.key;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityPracticeSessionBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Phần III (Trinh): màn làm bài cho 5 dạng luyện tập phản xạ.
 * Danh sách từ lấy từ VocabularyStore.practiceWords() (do màn chọn nguồn của Toản nạp sẵn).
 */
public class PracticeSessionActivity extends AppCompatActivity {
    private static final String EXTRA_MODE = "practice_mode";
    static final int SESSION_SIZE = 20;
    private static final int PAIRS_PER_ROUND = 5;

    private static final int NORMAL = 0;
    private static final int CORRECT = 1;
    private static final int WRONG = 2;
    private static final int SELECTED = 3;

    static Intent intent(Context context, PracticeMode mode) {
        return new Intent(context, PracticeSessionActivity.class).putExtra(EXTRA_MODE, mode.name());
    }

    private ActivityPracticeSessionBinding binding;
    private VocabularyStore store;
    private LeechStore leech;
    private WordSpeaker speaker;
    private StudyClock clock;
    private PracticeMode mode;
    private MaterialButton[] optionButtons;
    private final Random random = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<Word> pool = new ArrayList<>();
    private List<Word> sessionWords = new ArrayList<>();
    private final List<PracticeQuestion> questions = new ArrayList<>();
    private int index;
    private int correct;
    private boolean answered;
    private boolean resultSaved;
    private boolean activityResumed;
    private long sessionElapsedMs;
    private long sessionStartedAt;
    private int hintCount;

    // Dạng 4 - nối cặp
    private final List<List<Word>> rounds = new ArrayList<>();
    private final Set<MaterialButton> matchedButtons = new HashSet<>();
    private final Set<String> missed = new HashSet<>();
    private int round;
    private int matchedPairs;
    private MaterialButton selectedButton;
    private Word selectedWord;
    private long roundStart;
    private long roundElapsedMs;
    private long matchTotalMs;
    private boolean timerRunning;
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!timerRunning) return;
            long elapsed = roundElapsedMs + (roundStart == 0L
                    ? 0L : SystemClock.elapsedRealtime() - roundStart);
            binding.tvMatchTimer.setText(clock(elapsed));
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        mode = PracticeMode.from(getIntent().getStringExtra(EXTRA_MODE));
        store = new VocabularyStore(this);
        pool = store.practiceWords();
        if (pool.isEmpty()) {
            Toast.makeText(this, R.string.practice_need_words, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (mode == PracticeMode.MATCH && pool.size() < 2) {
            Toast.makeText(this, R.string.practice_need_two_words, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        leech = new LeechStore(store);
        speaker = new WordSpeaker(this);
        clock = new StudyClock(store.data.uid);

        binding = ActivityPracticeSessionBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(binding.getRoot());
        new WindowInsetsControllerCompat(getWindow(), binding.getRoot())
                .setAppearanceLightStatusBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            return insets;
        });

        optionButtons = new MaterialButton[]{binding.btnOption0, binding.btnOption1,
                binding.btnOption2, binding.btnOption3};
        binding.tvTitle.setText(mode.title);
        binding.btnBack.setOnClickListener(view -> finish());
        for (int i = 0; i < optionButtons.length; i++) {
            final int position = i;
            optionButtons[i].setOnClickListener(view -> chooseOption(position));
        }
        binding.speech.btnNormalSpeech.setOnClickListener(view -> speakCurrent(false));
        binding.speech.btnSlowSpeech.setOnClickListener(view -> speakCurrent(true));
        binding.btnCheck.setOnClickListener(view -> checkFill());
        binding.btnHint.setOnClickListener(view -> giveHint());
        binding.inputAnswer.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                checkFill();
                return true;
            }
            return false;
        });
        binding.btnNext.setOnClickListener(view -> next());
        binding.btnRetry.setOnClickListener(view -> startSession());
        binding.btnLeech.setOnClickListener(view ->
                startActivity(new Intent(this, LeechWordsActivity.class)));
        binding.btnDone.setOnClickListener(view -> finish());

        startSession();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store != null && !store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        activityResumed = true;
        if (!resultSaved && sessionStartedAt == 0L) {
            sessionStartedAt = SystemClock.elapsedRealtime();
        }
        if (clock != null) clock.resume();
        if (timerRunning) {
            roundStart = SystemClock.elapsedRealtime();
            handler.removeCallbacks(ticker);
            handler.post(ticker);
        }
    }

    @Override
    protected void onPause() {
        long now = SystemClock.elapsedRealtime();
        if (sessionStartedAt != 0L) {
            sessionElapsedMs += now - sessionStartedAt;
            sessionStartedAt = 0L;
        }
        if (timerRunning && roundStart != 0L) {
            roundElapsedMs += now - roundStart;
            roundStart = 0L;
        }
        activityResumed = false;
        if (clock != null) clock.pause();
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (speaker != null) speaker.close();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ phiên luyện tập

    private void startSession() {
        if (clock != null) clock.leave(false, 0);
        List<Word> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, random);
        sessionWords = shuffled;
        index = 0;
        round = 0;
        correct = 0;
        matchTotalMs = 0;
        resultSaved = false;
        sessionElapsedMs = 0L;
        sessionStartedAt = activityResumed ? SystemClock.elapsedRealtime() : 0L;
        binding.sectionResult.setVisibility(View.GONE);

        if (mode == PracticeMode.MATCH) {
            buildRounds();
            showRound();
        } else {
            questions.clear();
            for (Word word : sessionWords) {
                questions.add(PracticeQuestion.create(typeOf(mode), word, pool, store, random));
            }
            showQuestion();
        }
    }

    private static PracticeQuestion.Type typeOf(PracticeMode mode) {
        switch (mode) {
            case VI_EN:
                return PracticeQuestion.Type.VI_EN;
            case FILL:
                return PracticeQuestion.Type.FILL;
            case LISTEN:
                return PracticeQuestion.Type.LISTEN;
            default:
                return PracticeQuestion.Type.EN_VI;
        }
    }

    private void next() {
        if (clock != null) clock.leave(false, 0);
        if (mode == PracticeMode.MATCH) {
            if (round + 1 < rounds.size()) {
                round++;
                showRound();
            } else {
                showResult();
            }
        } else if (index + 1 < questions.size()) {
            index++;
            showQuestion();
        } else {
            showResult();
        }
    }

    private void finishAnswer(Word word, boolean ok) {
        if (ok) correct++;
        else leech.recordWrong(word); // ghi vào Sổ tay từ hay sai
        boolean last = mode == PracticeMode.MATCH ? round + 1 >= rounds.size() : index + 1 >= questions.size();
        binding.btnNext.setText(last ? R.string.practice_finish : R.string.practice_next);
        binding.btnNext.setVisibility(View.VISIBLE);
    }

    private void speakCurrent(boolean slow) {
        if (mode == PracticeMode.MATCH || questions.isEmpty()) return;
        speaker.speak(questions.get(index).word.english, slow);
    }

    // ------------------------------------------------------------------ dạng 1, 2, 5 (trắc nghiệm)

    private void showExplanation(Word word, boolean ok) {
        binding.cardExplanation.setVisibility(View.VISIBLE);
        int oneDp = Math.round(1 * getResources().getDisplayMetrics().density);
        int radiusDp = Math.round(16 * getResources().getDisplayMetrics().density);
        binding.cardExplanation.setStrokeWidth(oneDp);
        binding.cardExplanation.setRadius(radiusDp);
        binding.cardExplanation.setCardElevation(0f);
        binding.cardExplanation.setCardBackgroundColor(ContextCompat.getColor(this,
                ok ? R.color.secondary_light : R.color.rose));
        binding.cardExplanation.setStrokeColor(ContextCompat.getColor(this,
                ok ? R.color.secondary : R.color.error));

        binding.tvExplanationStatus.setText(ok ? "Đáp án đúng" : "Cần xem lại");
        binding.tvExplanationStatus.setTextColor(ContextCompat.getColor(this,
                ok ? R.color.secondary : R.color.error));
        binding.tvExplanationWord.setText(word.english);

        StringBuilder meta = new StringBuilder();
        if (!word.ipa.isEmpty()) meta.append('/').append(word.ipa).append('/');
        if (!word.partOfSpeech.isEmpty()) {
            if (meta.length() > 0) meta.append(" · ");
            meta.append(word.partOfSpeech);
        }
        if (!word.summary().isEmpty()) {
            if (meta.length() > 0) meta.append("\n");
            meta.append(word.summary());
        }
        binding.tvExplanationMeta.setText(meta);

        String examples = WordContent.examples(word.exampleEn, word.exampleVi);
        binding.tvExplanationExample.setVisibility(examples.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvExplanationExample.setText(examples);
    }

    private void showQuestion() {
        PracticeQuestion q = questions.get(index);
        if (clock != null) clock.show(q.word.id);
        answered = false;
        binding.btnNext.setVisibility(View.GONE);
        binding.cardExplanation.setVisibility(View.GONE);
        binding.tvCounter.setText(getString(R.string.practice_counter, index + 1, questions.size()));
        binding.progressPractice.setProgressCompat(index * 100 / questions.size(), true);
        binding.sectionMatch.setVisibility(View.GONE);

        if (q.type == PracticeQuestion.Type.FILL) {
            showFill(q);
            return;
        }
        binding.sectionFill.setVisibility(View.GONE);
        binding.sectionQuiz.setVisibility(View.VISIBLE);

        Word word = q.word;
        boolean listening = q.type == PracticeQuestion.Type.LISTEN;
        binding.tvQuestion.setVisibility(listening ? View.GONE : View.VISIBLE);
        binding.tvSubtitle.setVisibility(View.VISIBLE);
        binding.speech.getRoot().setVisibility(View.GONE);
        switch (q.type) {
            case EN_VI:
                binding.tvInstruction.setText(R.string.practice_ask_en_vi);
                binding.tvQuestion.setText(word.english);
                binding.tvSubtitle.setText(pronunciation(word));
                binding.speech.getRoot().setVisibility(View.VISIBLE);
                break;
            case VI_EN:
                binding.tvInstruction.setText(R.string.practice_ask_vi_en);
                binding.tvQuestion.setText(word.summary());
                binding.tvSubtitle.setText(word.partOfSpeech);
                break;
            default: // LISTEN
                binding.tvInstruction.setText(q.listenEnglish
                        ? R.string.practice_ask_listen_en : R.string.practice_ask_listen_vi);
                binding.tvSubtitle.setText(R.string.practice_listen_replay);
                binding.speech.getRoot().setVisibility(View.VISIBLE);
                speaker.speak(word.english, false); // tự phát khi hiện câu hỏi
                break;
        }
        for (int i = 0; i < optionButtons.length; i++) {
            boolean exists = i < q.options.size();
            optionButtons[i].setVisibility(exists ? View.VISIBLE : View.GONE);
            if (exists) {
                char letter = (char) ('A' + i);
                optionButtons[i].setText(letter + ". " + q.options.get(i));
                optionButtons[i].setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                optionButtons[i].setTextSize(15);
                optionButtons[i].setMinHeight(Math.round(56 * getResources().getDisplayMetrics().density));
                optionButtons[i].setCornerRadius(Math.round(14 * getResources().getDisplayMetrics().density));
                optionButtons[i].setStrokeWidth(Math.round(1.2f * getResources().getDisplayMetrics().density));
                style(optionButtons[i], NORMAL);
            }
        }
    }

    private static String pronunciation(Word word) {
        StringBuilder text = new StringBuilder();
        if (!word.ipa.isEmpty()) text.append('/').append(word.ipa).append('/');
        if (!word.partOfSpeech.isEmpty()) {
            if (text.length() > 0) text.append(" · ");
            text.append(word.partOfSpeech);
        }
        return text.toString();
    }

    private void chooseOption(int position) {
        if (answered) return;
        answered = true;
        PracticeQuestion q = questions.get(index);
        for (int i = 0; i < q.options.size(); i++) {
            if (i == q.correctIndex) style(optionButtons[i], CORRECT);
            else if (i == position) style(optionButtons[i], WRONG);
        }
        boolean ok = position == q.correctIndex;
        showExplanation(q.word, ok);
        finishAnswer(q.word, ok);
    }

    // ------------------------------------------------------------------ dạng 3 (điền từ)

    private void showFill(PracticeQuestion q) {
        Word word = q.word;
        hintCount = 0;
        binding.cardExplanation.setVisibility(View.GONE);
        binding.sectionQuiz.setVisibility(View.GONE);
        binding.sectionFill.setVisibility(View.VISIBLE);
        binding.tvFillMeaning.setText(word.summary());
        binding.tvFillPos.setText(word.partOfSpeech.isEmpty() ? ""
                : getString(R.string.word_detail_part_of_speech_label) + ": " + word.partOfSpeech);
        binding.tvFillExample.setVisibility(q.blankExample == null ? View.GONE : View.VISIBLE);
        binding.tvFillExample.setText(q.blankExample);
        binding.inputAnswer.setText("");
        binding.inputAnswer.setEnabled(true);
        binding.tvFillResult.setVisibility(View.GONE);
        binding.tvFillAnswer.setVisibility(View.GONE);
        binding.btnCheck.setVisibility(View.VISIBLE);
        binding.btnHint.setVisibility(View.VISIBLE);
    }

    private void giveHint() {
        if (answered) return;
        String target = cleanText(questions.get(index).word.english);
        hintCount = Math.min(target.length(), hintCount + 1);
        binding.inputAnswer.setText(target.substring(0, hintCount));
        binding.inputAnswer.setSelection(hintCount);
    }

    private void checkFill() {
        if (answered) return;
        PracticeQuestion q = questions.get(index);
        String typed = cleanText(binding.inputAnswer.getText().toString());
        if (typed.isEmpty()) {
            Toast.makeText(this, R.string.practice_type_answer, Toast.LENGTH_SHORT).show();
            return;
        }
        answered = true;
        InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(binding.inputAnswer.getWindowToken(), 0);
        }
        String target = cleanText(q.word.english);
        boolean ok = typed.equalsIgnoreCase(target);

        // Tô xanh/đỏ từng ký tự đúng/sai
        SpannableStringBuilder colored = new SpannableStringBuilder(typed);
        int green = ContextCompat.getColor(this, R.color.success);
        int red = ContextCompat.getColor(this, R.color.error);
        for (int i = 0; i < typed.length(); i++) {
            boolean same = i < target.length()
                    && Character.toLowerCase(typed.charAt(i)) == Character.toLowerCase(target.charAt(i));
            colored.setSpan(new ForegroundColorSpan(same ? green : red), i, i + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        binding.tvFillResult.setText(colored);
        binding.tvFillResult.setVisibility(View.VISIBLE);
        if (!ok) {
            binding.tvFillAnswer.setText(getString(R.string.practice_correct_answer, q.word.english));
            binding.tvFillAnswer.setVisibility(View.VISIBLE);
        }
        binding.inputAnswer.setEnabled(false);
        binding.btnCheck.setVisibility(View.GONE);
        binding.btnHint.setVisibility(View.GONE);
        // Dùng gợi ý vẫn tính đúng. Muốn phạt: ok = ok && hintCount == 0;
        showExplanation(q.word, ok);
        finishAnswer(q.word, ok);
    }

    private static String cleanText(String text) {
        return text.trim().replaceAll("\\s+", " ");
    }

    // ------------------------------------------------------------------ dạng 4 (nối cặp)

    private void buildRounds() {
        rounds.clear();
        List<Word> pending = new ArrayList<>(sessionWords);
        while (!pending.isEmpty()) {
            List<Word> currentRound = new ArrayList<>();
            List<Word> deferred = new ArrayList<>();
            Set<String> meanings = new HashSet<>();
            Set<String> englishWords = new HashSet<>();
            for (Word word : pending) {
                String meaning = PracticeQuestion.normalize(word.summary());
                String english = PracticeQuestion.normalize(word.english);
                if (currentRound.size() < PAIRS_PER_ROUND
                        && !meanings.contains(meaning) && !englishWords.contains(english)) {
                    currentRound.add(word);
                    meanings.add(meaning);
                    englishWords.add(english);
                } else {
                    deferred.add(word);
                }
            }
            rounds.add(currentRound);
            pending = deferred;
        }
        if (rounds.size() > 1 && rounds.get(rounds.size() - 1).size() == 1) {
            List<Word> lastRound = rounds.get(rounds.size() - 1);
            List<Word> previousRound = rounds.get(rounds.size() - 2);
            String lastMeaning = PracticeQuestion.normalize(lastRound.get(0).summary());
            String lastEnglish = PracticeQuestion.normalize(lastRound.get(0).english);
            for (int i = previousRound.size() - 1; i >= 0; i--) {
                Word candidate = previousRound.get(i);
                if (!lastMeaning.equals(PracticeQuestion.normalize(candidate.summary()))
                        && !lastEnglish.equals(PracticeQuestion.normalize(candidate.english))) {
                    lastRound.add(previousRound.remove(i));
                    break;
                }
            }
        }
    }

    private void showRound() {
        List<Word> words = rounds.get(round);
        if (clock != null && !words.isEmpty()) clock.show(words.get(0).id);
        binding.btnNext.setVisibility(View.GONE);
        binding.cardExplanation.setVisibility(View.GONE);
        binding.sectionQuiz.setVisibility(View.GONE);
        binding.sectionFill.setVisibility(View.GONE);
        binding.sectionMatch.setVisibility(View.VISIBLE);
        binding.tvCounter.setText(getString(R.string.practice_counter, round + 1, rounds.size()));
        binding.progressPractice.setProgressCompat(round * 100 / rounds.size(), true);

        matchedButtons.clear();
        missed.clear();
        matchedPairs = 0;
        selectedButton = null;
        selectedWord = null;
        roundElapsedMs = 0L;
        binding.colEnglish.removeAllViews();
        binding.colMeaning.removeAllViews();

        List<Word> left = new ArrayList<>(words);
        Collections.shuffle(left, random);
        for (Word word : left) {
            MaterialButton button = pairButton(binding.colEnglish, word.english);
            button.setOnClickListener(view -> onLeft(button, word));
        }
        List<Word> right = new ArrayList<>(words);
        Collections.shuffle(right, random);
        for (Word word : right) {
            MaterialButton button = pairButton(binding.colMeaning, word.summary());
            button.setOnClickListener(view -> onRight(button, word, words.size()));
        }

        roundStart = SystemClock.elapsedRealtime();
        timerRunning = true;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    private MaterialButton pairButton(android.widget.LinearLayout column, String text) {
        MaterialButton button = (MaterialButton) getLayoutInflater()
                .inflate(R.layout.item_match_card, column, false);
        button.setText(text);
        style(button, NORMAL);
        column.addView(button);
        return button;
    }

    private void onLeft(MaterialButton button, Word word) {
        if (matchedButtons.contains(button)) return;
        if (selectedButton != null) style(selectedButton, NORMAL);
        selectedButton = button;
        selectedWord = word;
        style(button, SELECTED);
    }

    private void onRight(MaterialButton button, Word word, int roundSize) {
        if (matchedButtons.contains(button) || selectedButton == null) return;
        MaterialButton left = selectedButton;
        Word picked = selectedWord;
        selectedButton = null;
        selectedWord = null;

        if (picked.id.equals(word.id)) {
            style(left, CORRECT);
            style(button, CORRECT);
            matchedButtons.add(left);
            matchedButtons.add(button);
            matchedPairs++;
            if (!missed.contains(picked.id)) correct++; // chỉ tính đúng nếu chưa nối nhầm từ này
            if (matchedPairs == roundSize) completeRound();
        } else {
            if (missed.add(picked.id)) leech.recordWrong(picked);
            style(left, WRONG);
            style(button, WRONG);
            handler.postDelayed(() -> {
                if (!matchedButtons.contains(left)) style(left, NORMAL);
                if (!matchedButtons.contains(button)) style(button, NORMAL);
            }, 500);
        }
    }

    private void completeRound() {
        if (roundStart != 0L) {
            roundElapsedMs += SystemClock.elapsedRealtime() - roundStart;
            roundStart = 0L;
        }
        timerRunning = false;
        handler.removeCallbacks(ticker);
        matchTotalMs += roundElapsedMs;
        roundElapsedMs = 0L;
        boolean last = round + 1 >= rounds.size();
        binding.btnNext.setText(last ? R.string.practice_finish : R.string.practice_next_round);
        binding.btnNext.setVisibility(View.VISIBLE);
        List<Word> words = rounds.get(round);
        if (!words.isEmpty()) showExplanation(words.get(0), missed.isEmpty());
    }

    // ------------------------------------------------------------------ kết quả

    private void showResult() {
        sessionElapsedMs += sessionStartedAt == 0L ? 0L
                : SystemClock.elapsedRealtime() - sessionStartedAt;
        sessionStartedAt = 0L;
        if (clock != null) clock.leave(true, 0);
        binding.sectionQuiz.setVisibility(View.GONE);
        binding.sectionFill.setVisibility(View.GONE);
        binding.sectionMatch.setVisibility(View.GONE);
        binding.btnNext.setVisibility(View.GONE);
        binding.sectionResult.setVisibility(View.VISIBLE);
        binding.progressPractice.setProgressCompat(100, true);

        int total = sessionWords.size();
        int percent = total == 0 ? 0 : correct * 100 / total;
        binding.tvResultScore.setText(correct + "/" + total);
        binding.tvResultPercent.setText(percent + "%");
        binding.tvResultMessage.setText(percent >= 80 ? R.string.practice_result_great
                : percent >= 50 ? R.string.practice_result_ok : R.string.practice_result_low);
        boolean match = mode == PracticeMode.MATCH;
        binding.tvResultTime.setVisibility(match ? View.VISIBLE : View.GONE);
        if (match) {
            binding.tvResultTime.setText(getString(R.string.practice_result_time, clock(matchTotalMs)));
        }

        if (!resultSaved) {
            resultSaved = true;
            long now = System.currentTimeMillis();
            // Lưu lịch sử mỗi phiên để Sang làm thống kê "tỷ lệ đúng theo từng chế độ".
            store.data.put(key(PRACTICE, UUID.randomUUID().toString()), fields(
                    "mode", mode.name(),
                    "total", (long) total,
                    "correct", (long) correct,
                    "durationMs", sessionElapsedMs,
                    "finishedAt", now,
                    "date", StudyClock.date(now)));
        }
    }

    // ------------------------------------------------------------------ tiện ích giao diện

    private void style(MaterialButton button, int state) {
        int background = R.color.surface;
        int text = R.color.text_primary;
        int stroke = R.color.border;
        if (state == CORRECT) {
            background = R.color.mint;
            text = R.color.success;
            stroke = R.color.success;
        } else if (state == WRONG) {
            background = R.color.rose;
            text = R.color.error;
            stroke = R.color.error;
        } else if (state == SELECTED) {
            background = R.color.primary_light;
            text = R.color.primary;
            stroke = R.color.primary;
        }
        button.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, background)));
        button.setTextColor(ContextCompat.getColor(this, text));
        button.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, stroke)));
    }

    private static String clock(long millis) {
        long seconds = millis / 1000;
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }
}
