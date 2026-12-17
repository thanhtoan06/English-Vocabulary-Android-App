package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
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
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyWordDetailBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;

import java.util.List;

public class VocabularyWordDetailActivity extends AppCompatActivity {

    private static final String EXTRA_WORD_ID = "word_id";

    private ActivityVocabularyWordDetailBinding binding;
    private VocabularyStore store;
    private WordSpeaker speaker;
    private Word word;

    static Intent intent(Context context, String wordId) {
        return new Intent(context, VocabularyWordDetailActivity.class).putExtra(EXTRA_WORD_ID, wordId);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityVocabularyWordDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets();
        binding.btnBack.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        binding.btnSave.setOnClickListener(view -> toggleSaved());
        binding.btnSpeak.setOnClickListener(view -> speak());
        loadWord();
        CatalogRepository.refresh(this, this::loadWord);
    }

    @Override
    protected void onDestroy() {
        if (speaker != null) {
            speaker.close();
        }
        super.onDestroy();
    }

    private void applySystemBarInsets() {
        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), binding.getRoot());
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(
                    binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(),
                    binding.header.getPaddingBottom()
            );
            return insets;
        });
    }

    private void loadWord() {
        if (FirebaseManager.getInstance().getCurrentUid() != null) {
            store = new VocabularyStore(this);
        }
        List<Word> words = store == null ? VocabularyStore.readWords(this) : store.words;
        String wordId = getIntent().getStringExtra(EXTRA_WORD_ID);
        for (Word item : words) {
            if (item.id.equals(wordId)) {
                word = item;
                showWord();
                return;
            }
        }
        if (word == null && !isFinishing()) {
            Toast.makeText(this, R.string.missing_word, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void showWord() {
        binding.tvEnglish.setText(word.english);
        binding.tvTopic.setText(getString(R.string.word_detail_topic, word.topic));
        binding.tvIpa.setText(valueOrPlaceholder(word.ipa));
        binding.tvPartOfSpeech.setText(valueOrPlaceholder(word.partOfSpeech));
        binding.tvMeaning.setText(valueOrPlaceholder(word.meaning));
        binding.tvExampleEn.setText(valueOrPlaceholder(word.exampleEn));
        binding.tvExampleVi.setText(valueOrPlaceholder(word.exampleVi));
        refreshSaveButton();
    }

    private String valueOrPlaceholder(String value) {
        return value == null || value.trim().isEmpty() ? getString(R.string.placeholder_value) : value;
    }

    private void refreshSaveButton() {
        boolean saved = store != null && store.isSaved(VocabularyStore.FAVORITES, word);
        binding.btnSave.setText(saved ? R.string.remove_saved_word : R.string.save_word);
    }

    private void toggleSaved() {
        if (store == null) {
            Toast.makeText(this, R.string.word_detail_login_to_save, Toast.LENGTH_SHORT).show();
            return;
        }
        boolean saved = store.isSaved(VocabularyStore.FAVORITES, word);
        store.setSaved(VocabularyStore.FAVORITES, word, !saved);
        refreshSaveButton();
    }

    private void speak() {
        if (speaker == null) {
            speaker = new WordSpeaker(this);
        }
        speaker.speak(word.english, false);
    }
}
