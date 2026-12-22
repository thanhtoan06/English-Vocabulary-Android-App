package com.example.englishvocabularyapp.ui.user;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityFlashcardBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FlashcardActivity extends AppCompatActivity {
    private ActivityFlashcardBinding binding;
    private VocabularyStore store;
    private StudyClock clock;
    private WordSpeaker speaker;
    private DictionaryDefinitionClient definitions;
    private List<Word> words;
    private int index;
    private boolean flipped;
    private ValueAnimator cardFlip;
    // Mức đánh giá của từng thẻ trong phiên hiện tại: wordId -> số ngày hẹn ôn (1 / 3 / 7).
    private final Map<String, Integer> ratings = new LinkedHashMap<>();
    private boolean summaryVisible;
    private String sessionSourceType = "";
    private String sessionSourceName = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        ArrayList<String> summaryIds = state == null ? null : state.getStringArrayList("summary_ids");
        if (summaryIds != null) {
            words = store.wordsForIds(summaryIds);
            sessionSourceType = state.getString("summary_source_type", "");
            sessionSourceName = state.getString("summary_source_name", "");
            Bundle savedRatings = state.getBundle("flashcard_ratings");
            if (savedRatings != null) {
                for (Word word : words) ratings.put(word.id, savedRatings.getInt(word.id));
            }
        } else {
            words = store.lastWords();
            index = Math.min(store.lastIndex(), words.size() - 1);
            sessionSourceType = store.lastSourceType();
            sessionSourceName = store.lastSourceName();
            ratings.putAll(store.sessionRatings(words));
        }
        if (words.isEmpty()) {
            finish();
            return;
        }
        clock = new StudyClock(store.data.uid);
        binding = ActivityFlashcardBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(true);
        setContentView(binding.getRoot());
        definitions = new DictionaryDefinitionClient(this);
        binding.definitionPanel.saveDefinitionWord.setOnClickListener(view -> saveCurrentWord());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            return insets;
        });
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnFavorite.setOnClickListener(view -> toggleFavorite());
        binding.cardSurface.setOnClickListener(view -> flipCard());
        binding.cardSurface.setOnTouchListener(new CardSwipe(binding.cardSurface, this::moveCard));
        binding.btnPrevious.setOnClickListener(view -> moveCard(-1));
        binding.btnNext.setOnClickListener(view -> moveCard(1));
        binding.btnFinish.setOnClickListener(view -> finish());
        binding.btnShuffle.setOnClickListener(view -> shuffleCards());
        binding.btnReviewMissed.setOnClickListener(view -> reviewMissed());
        // Tạo bộ đọc ngay khi mở màn để lần bấm loa đầu tiên không bị trễ.
        speaker = new WordSpeaker(this);
        if (summaryIds != null) {
            showSummary();
        } else if (ratings.size() == words.size()) {
            store.clearSession();
            showSummary();
        } else {
            showCard();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        if (summaryVisible) {
            ArrayList<String> ids = new ArrayList<>();
            Bundle savedRatings = new Bundle();
            for (Word word : words) {
                ids.add(word.id);
                Integer days = ratings.get(word.id);
                if (days != null) savedRatings.putInt(word.id, days);
            }
            state.putStringArrayList("summary_ids", ids);
            state.putString("summary_source_type", sessionSourceType);
            state.putString("summary_source_name", sessionSourceName);
            state.putBundle("flashcard_ratings", savedRatings);
        }
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store == null || clock == null) return;
        if (!store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        clock.resume();
    }

    @Override
    protected void onPause() {
        if (speaker != null) speaker.stop();
        if (clock != null) clock.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (definitions != null) definitions.close();
        if (cardFlip != null) cardFlip.cancel();
        if (speaker != null) speaker.close();
        super.onDestroy();
    }

    private void showCard() {
        summaryVisible = false;
        Word word = words.get(index);
        clock.show(word.id);
        flipped = false;
        binding.tvTitle.setText(R.string.flashcard_title);
        binding.tvDescription.setText(getString(
                R.string.flashcard_description, index + 1, words.size(), word.topic));
        int percent = ratings.size() * 100 / words.size();
        binding.progressFlashcard.setProgressCompat(percent, true);
        binding.tvCardTopic.setText(word.topic.isEmpty()
                ? getString(R.string.flashcard_word_label) : word.topic);
        updateFavoriteIcon(word);
        binding.cardSurface.setVisibility(View.VISIBLE);
        binding.cardSurface.setFocusable(true);
        binding.cardSurface.setCameraDistance(8000f * getResources().getDisplayMetrics().density);
        binding.cardSurface.setRotationY(0f);
        binding.btnPrevious.setEnabled(index > 0);
        binding.btnNext.setEnabled(index < words.size() - 1);
        binding.btnPrevious.setVisibility(View.VISIBLE);
        binding.btnNext.setVisibility(View.VISIBLE);
        binding.btnFinish.setVisibility(View.GONE);
        binding.summaryCard.setVisibility(View.GONE);
        binding.btnReviewMissed.setVisibility(View.GONE);
        binding.btnShuffle.setVisibility(words.size() > 1 ? View.VISIBLE : View.GONE);
        renderCardFace(word);
        loadDefinition(word);
    }

    private void loadDefinition(Word word) {
        binding.definitionPanel.getRoot().setVisibility(View.VISIBLE);
        binding.definitionPanel.definitionText.setText(R.string.flashcard_definition_loading);
        binding.definitionPanel.definitionSource.setVisibility(View.GONE);
        binding.definitionPanel.retryDefinition.setVisibility(View.GONE);
        binding.definitionPanel.retryDefinition.setOnClickListener(view -> loadDefinition(words.get(index)));
        definitions.load(word.english, word.partOfSpeech, (text, unavailable) -> {
            if (summaryVisible || !words.get(index).id.equals(word.id)) return;
            if (!text.isEmpty()) {
                binding.definitionPanel.definitionText.setText(text);
                binding.definitionPanel.definitionSource.setVisibility(View.VISIBLE);
            } else {
                binding.definitionPanel.definitionText.setText(unavailable
                        ? R.string.flashcard_definition_error : R.string.flashcard_definition_empty);
            }
            binding.definitionPanel.retryDefinition.setVisibility(text.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void saveCurrentWord() {
        if (summaryVisible || store == null || index < 0 || index >= words.size()) return;
        Word word = words.get(index);
        store.setSaved(VocabularyStore.FAVORITES, word, true);
        updateFavoriteIcon(word);
    }

    private void flipCard() {
        if (cardFlip != null && cardFlip.isStarted()) return;
        Word word = words.get(index);
        boolean initialFace = flipped;
        float direction = initialFace ? -1f : 1f;
        cardFlip = ValueAnimator.ofFloat(0f, 180f);
        cardFlip.setDuration(280);
        cardFlip.addUpdateListener(animation -> {
            float angle = (float) animation.getAnimatedValue();
            if (angle >= 90f && flipped == initialFace) {
                flipped = !initialFace;
                renderCardFace(word);
            }
            binding.cardSurface.setRotationY(direction * (angle < 90f ? angle : angle - 180f));
        });
        cardFlip.start();
    }

    private void renderCardFace(Word word) {
        binding.frontFace.setVisibility(flipped ? View.GONE : View.VISIBLE);
        binding.backFace.setVisibility(flipped ? View.VISIBLE : View.GONE);
        binding.tvCardWord.setText(word.english);
        binding.cardSurface.setContentDescription(getString(
                flipped ? R.string.flashcard_back_accessibility : R.string.flashcard_front_accessibility,
                flipped ? word.translation() : word.english));
        StringBuilder pronunciation = new StringBuilder();
        if (!word.ipa.isEmpty()) pronunciation.append('/').append(word.ipa).append('/');
        if (!word.partOfSpeech.isEmpty()) {
            if (pronunciation.length() > 0) pronunciation.append(' ');
            pronunciation.append('(').append(word.partOfSpeech).append(')');
        }
        binding.tvCardPronunciation.setText(pronunciation);
        binding.tvCardPronunciation.setVisibility(
                pronunciation.length() == 0 ? View.GONE : View.VISIBLE);
        binding.tvCardMeaning.setText(WordContent.meanings(word.meaning));
        String exampleEn = WordContent.edit(word.exampleEn);
        String exampleVi = WordContent.edit(word.exampleVi);
        binding.tvCardExampleEn.setText(exampleEn);
        binding.tvCardExampleVi.setText(exampleVi);
        binding.tvCardExampleEn.setVisibility(exampleEn.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvCardExampleVi.setVisibility(exampleVi.isEmpty() ? View.GONE : View.VISIBLE);
        boolean hasExamples = !exampleEn.isEmpty() || !exampleVi.isEmpty();
        binding.cardDivider.setVisibility(hasExamples ? View.VISIBLE : View.GONE);
        binding.cardExamples.setVisibility(hasExamples ? View.VISIBLE : View.GONE);
        binding.speechActions.getRoot().setVisibility(flipped ? View.GONE : View.VISIBLE);
        binding.reviewButtons.setVisibility(flipped ? View.VISIBLE : View.GONE);
        binding.speechActions.btnNormalSpeech.setOnClickListener(view -> speak(word, false));
        binding.speechActions.btnSlowSpeech.setOnClickListener(view -> speak(word, true));
        binding.btnForgot.setOnClickListener(view -> rateCard(1));
        binding.btnHard.setOnClickListener(view -> rateCard(3));
        binding.btnRemembered.setOnClickListener(view -> rateCard(7));
    }

    private void toggleFavorite() {
        if (store == null || words == null || index < 0 || index >= words.size()) return;
        Word word = words.get(index);
        boolean saved = store.isSaved(VocabularyStore.FAVORITES, word);
        store.setSaved(VocabularyStore.FAVORITES, word, !saved);
        updateFavoriteIcon(word);
    }

    private void updateFavoriteIcon(Word word) {
        if (store == null) return;
        boolean saved = store.isSaved(VocabularyStore.FAVORITES, word);
        binding.btnFavorite.setImageResource(saved ? R.drawable.ic_star : R.drawable.ic_star_outline);
        binding.btnFavorite.setColorFilter(getColor(saved ? R.color.warning : R.color.text_hint));
        binding.btnFavorite.setContentDescription(getString(
                saved ? R.string.remove_saved_word : R.string.save_word));
        binding.definitionPanel.saveDefinitionWord.setText(saved
                ? R.string.flashcard_word_saved : R.string.flashcard_save_word);
        binding.definitionPanel.saveDefinitionWord.setEnabled(!saved);
    }

    private void rateCard(int days) {
        if (summaryVisible || !flipped || (cardFlip != null && cardFlip.isStarted())) return;
        Word word = words.get(index);
        clock.leave(false, days);
        store.scheduleReview(word, days);
        ratings.put(word.id, days);
        if (cardFlip != null && cardFlip.isStarted()) cardFlip.end();
        binding.cardSurface.setRotationY(0f);
        Toast.makeText(this, getString(R.string.flashcard_review_scheduled, days),
                Toast.LENGTH_SHORT).show();
        for (int offset = 1; offset < words.size(); offset++) {
            int next = (index + offset) % words.size();
            if (!ratings.containsKey(words.get(next).id)) {
                openCard(next);
                return;
            }
        }
        clock.leave(true, 0);
        store.clearSession();
        showSummary();
    }

    // Màn tổng kết cuối phiên: số thẻ Quên / Khó / Nhớ và lối tắt ôn lại các từ chưa nhớ.
    private void showSummary() {
        if (speaker != null) speaker.stop();
        summaryVisible = true;

        int forgot = 0;
        int hard = 0;
        int remembered = 0;
        for (int days : ratings.values()) {
            if (days == 1) forgot++;
            else if (days == 3) hard++;
            else remembered++;
        }
        int missed = forgot + hard;
        binding.tvTitle.setText(R.string.flashcard_finished);
        definitions.cancel();
        binding.definitionPanel.getRoot().setVisibility(View.GONE);
        binding.tvDescription.setText(R.string.flashcard_finished_description);
        binding.progressFlashcard.setProgressCompat(100, true);
        binding.cardSurface.setVisibility(View.GONE);
        binding.speechActions.getRoot().setVisibility(View.GONE);
        binding.reviewButtons.setVisibility(View.GONE);
        binding.btnPrevious.setVisibility(View.GONE);
        binding.btnNext.setVisibility(View.GONE);
        binding.btnShuffle.setVisibility(View.GONE);
        binding.tvSummaryTotal.setText(getString(
                R.string.flashcard_summary_total, ratings.size()));
        binding.tvSummaryForgot.setText(String.valueOf(forgot));
        binding.tvSummaryHard.setText(String.valueOf(hard));
        binding.tvSummaryRemembered.setText(String.valueOf(remembered));
        binding.tvSummaryMessage.setText(missed > 0
                ? R.string.flashcard_summary_missed : R.string.flashcard_summary_all_good);
        binding.summaryCard.setVisibility(View.VISIBLE);
        binding.btnReviewMissed.setVisibility(missed > 0 ? View.VISIBLE : View.GONE);
        if (missed > 0) {
            binding.btnReviewMissed.setText(getString(R.string.flashcard_review_missed, missed));
        }
        binding.btnFinish.setVisibility(View.VISIBLE);
    }

    // Mở lại một phiên mới chỉ gồm các thẻ vừa đánh giá Quên hoặc Khó.
    private void reviewMissed() {
        List<Word> missed = new ArrayList<>();
        for (Word word : words) {
            Integer days = ratings.get(word.id);
            if (days != null && days < 7) missed.add(word);
        }
        if (missed.isEmpty()) return;
        words = missed;
        ratings.clear();
        index = 0;
        store.startSession(words, 0, sessionSourceType, sessionSourceName);
        showCard();
    }

    // Xáo trộn thứ tự các thẻ và học lại từ thẻ đầu tiên.
    private void shuffleCards() {
        if (words.size() < 2 || (cardFlip != null && cardFlip.isRunning())) return;
        clock.leave(false, 0);
        List<Word> shuffled = new ArrayList<>(words);
        Collections.shuffle(shuffled);
        words = shuffled;
        openCard(0);
        Toast.makeText(this, R.string.flashcard_shuffled, Toast.LENGTH_SHORT).show();
    }

    private void moveCard(int step) {
        int target = index + step;
        if (target < 0 || target >= words.size()
                || (cardFlip != null && cardFlip.isRunning())) return;
        clock.leave(false, 0);
        openCard(target);
    }

    private void openCard(int target) {
        if (speaker != null) speaker.stop();
        index = target;
        store.saveSession(words, index, sessionSourceType, sessionSourceName, ratings);
        showCard();
    }

    private void speak(Word word, boolean slow) {
        if (speaker == null) speaker = new WordSpeaker(this);
        speaker.speak(word.english, slow);
    }
}
