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

import java.util.List;

public class FlashcardActivity extends AppCompatActivity {
    private ActivityFlashcardBinding binding;
    private VocabularyStore store;
    private StudyClock clock;
    private WordSpeaker speaker;
    private List<Word> words;
    private int index;
    private boolean flipped;
    private ValueAnimator cardFlip;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        words = store.lastWords();
        if (words.isEmpty()) {
            finish();
            return;
        }
        index = Math.min(store.lastIndex(), words.size() - 1);
        clock = new StudyClock(store.data.uid);
        binding = ActivityFlashcardBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(true);
        setContentView(binding.getRoot());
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
        showCard();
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
        if (clock != null) clock.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (cardFlip != null) cardFlip.cancel();
        if (speaker != null) speaker.close();
        super.onDestroy();
    }

    private void showCard() {
        Word word = words.get(index);
        clock.show(word.id);
        flipped = false;
        binding.tvTitle.setText(R.string.flashcard_title);
        binding.tvDescription.setText(getString(
                R.string.flashcard_description, index + 1, words.size(), word.topic));
        int percent = (index + 1) * 100 / words.size();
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
        renderCardFace(word);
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
    }

    private void rateCard(int days) {
        Word word = words.get(index);
        clock.leave(false, days);
        store.scheduleReview(word, days);
        if (cardFlip != null && cardFlip.isStarted()) cardFlip.end();
        binding.cardSurface.setRotationY(0f);
        Toast.makeText(this, getString(R.string.flashcard_review_scheduled, days),
                Toast.LENGTH_SHORT).show();
        if (index + 1 < words.size()) {
            moveCard(1);
        } else {
            clock.leave(true, 0);
            binding.tvTitle.setText(R.string.flashcard_finished);
            binding.tvDescription.setText(R.string.flashcard_finished_description);
            binding.cardSurface.setVisibility(View.GONE);
            binding.speechActions.getRoot().setVisibility(View.GONE);
            binding.reviewButtons.setVisibility(View.GONE);
            binding.btnPrevious.setVisibility(View.GONE);
            binding.btnNext.setVisibility(View.GONE);
            binding.btnFinish.setVisibility(View.VISIBLE);
        }
    }

    private void moveCard(int step) {
        int target = index + step;
        if (target < 0 || target >= words.size()
                || (cardFlip != null && cardFlip.isRunning())) return;
        clock.leave(false, 0);
        index = target;
        store.updateSessionPosition(words, index);
        showCard();
    }

    private void speak(Word word, boolean slow) {
        if (speaker == null) speaker = new WordSpeaker(this);
        speaker.speak(word.english, slow);
    }
}
