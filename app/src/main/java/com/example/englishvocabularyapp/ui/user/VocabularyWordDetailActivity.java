package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyWordDetailBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public class VocabularyWordDetailActivity extends AppCompatActivity {

    private static final String EXTRA_WORD_ID = "word_id";
    private static final String EXTRA_DECK_KEY = "deck_key";
    private static final String EXTRA_PREVIEW_MODE = "preview_mode";
    private static final String EXTRA_PREVIEW_TOPIC = "preview_topic";
    private static final String EXTRA_PREVIEW_ENGLISH = "preview_english";
    private static final String EXTRA_PREVIEW_MEANING = "preview_meaning";
    private static final String EXTRA_PREVIEW_IPA = "preview_ipa";
    private static final String EXTRA_PREVIEW_POS = "preview_pos";
    private static final String EXTRA_PREVIEW_EX_EN = "preview_ex_en";
    private static final String EXTRA_PREVIEW_EX_VI = "preview_ex_vi";

    private ActivityVocabularyWordDetailBinding binding;
    private VocabularyStore store;
    private WordSpeaker speaker;
    private Word word;
    private String deckKey;
    private boolean previewMode;
    private final Runnable changed = this::loadWord;
    private com.google.firebase.firestore.ListenerRegistration catalogWatch;
    private final ActivityResultLauncher<Intent> wordEditorLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) loadWord();
            });

    static Intent intent(Context context, String wordId) {
        return new Intent(context, VocabularyWordDetailActivity.class).putExtra(EXTRA_WORD_ID, wordId);
    }

    static Intent intent(Context context, String wordId, String deckKey) {
        return intent(context, wordId).putExtra(EXTRA_DECK_KEY, deckKey);
    }

    public static Intent previewIntent(Context context, String topic, String english, String meaning,
            String ipa, String partOfSpeech, String exampleEn, String exampleVi) {
        return new Intent(context, VocabularyWordDetailActivity.class)
                .putExtra(EXTRA_PREVIEW_MODE, true)
                .putExtra(EXTRA_PREVIEW_TOPIC, topic)
                .putExtra(EXTRA_PREVIEW_ENGLISH, english)
                .putExtra(EXTRA_PREVIEW_MEANING, meaning)
                .putExtra(EXTRA_PREVIEW_IPA, ipa)
                .putExtra(EXTRA_PREVIEW_POS, partOfSpeech)
                .putExtra(EXTRA_PREVIEW_EX_EN, exampleEn)
                .putExtra(EXTRA_PREVIEW_EX_VI, exampleVi);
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
        binding.btnSpeak.setOnClickListener(view -> speak(word == null ? null : word.english, false));
        binding.btnSpeakSlow.setOnClickListener(view -> speak(word == null ? null : word.english, true));
        binding.btnAddToDeck.setOnClickListener(view -> addToDeck());
        binding.btnEditPersonal.setOnClickListener(view -> editPersonalWord());
        binding.btnRemoveFromDeck.setOnClickListener(view -> confirmRemoveFromDeck());
        deckKey = getIntent().getStringExtra(EXTRA_DECK_KEY);
        previewMode = getIntent().getBooleanExtra(EXTRA_PREVIEW_MODE, false);
        speaker = new WordSpeaker(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadWord();
        if (store != null) store.data.observe(changed);
        catalogWatch = CatalogRepository.watch(this, changed);
    }

    @Override
    protected void onPause() {
        if (speaker != null) speaker.stop();
        if (catalogWatch != null) catalogWatch.remove();
        if (store != null) store.data.remove(changed);
        super.onPause();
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
        if (previewMode) {
            Intent intent = getIntent();
            word = new Word("preview",
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_TOPIC)),
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_ENGLISH)),
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_MEANING)),
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_IPA)),
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_POS)),
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_EX_EN)),
                    nonNull(intent.getStringExtra(EXTRA_PREVIEW_EX_VI)));
            showWord();
            return;
        }
        if (FirebaseManager.getInstance().getCurrentUid() != null) {
            if (store == null) store = new VocabularyStore(this);
            else store.reload();
        }
        List<Word> words = store == null ? VocabularyStore.readWords() : store.allWords();
        String wordId = getIntent().getStringExtra(EXTRA_WORD_ID);
        for (Word item : words) {
            if (item.id.equals(wordId)
                    && (deckKey == null || store != null && store.isSaved(deckKey, item))) {
                word = item;
                showWord();
                return;
            }
        }
        if (!isFinishing()) {
            Toast.makeText(this, R.string.missing_word, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void showWord() {
        binding.tvEnglish.setText(word.english);
        if (word.topic == null || word.topic.trim().isEmpty()) {
            binding.tvTopic.setVisibility(View.GONE);
        } else {
            binding.tvTopic.setVisibility(View.VISIBLE);
            binding.tvTopic.setText(getString(R.string.word_detail_topic, word.topic));
        }
        if (word.ipa == null || word.ipa.trim().isEmpty()) {
            binding.tvIpa.setVisibility(View.GONE);
        } else {
            binding.tvIpa.setVisibility(View.VISIBLE);
            binding.tvIpa.setText("/" + word.ipa.trim() + "/");
        }
        if (word.partOfSpeech == null || word.partOfSpeech.trim().isEmpty()) {
            binding.tvPartOfSpeech.setVisibility(View.GONE);
        } else {
            binding.tvPartOfSpeech.setVisibility(View.VISIBLE);
            binding.tvPartOfSpeech.setText(word.partOfSpeech.trim());
        }
        binding.tvMeaning.setText(valueOrPlaceholder(WordContent.meanings(word.meaning)));
        VocabularyWordAdapter.bindStatus(this, binding.tvStudyStatus, store, word);
        bindProgressSchedule();
        LinearLayout pairs = findViewById(R.id.examplePairs);
        pairs.removeAllViews();
        List<String> english = WordContent.items(word.exampleEn);
        List<String> vietnamese = WordContent.items(word.exampleVi);
        int pairCount = Math.max(english.size(), vietnamese.size());
        binding.tvExamplesHeader.setVisibility(pairCount > 0 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < pairCount; i++) {
            View pair = getLayoutInflater().inflate(R.layout.item_example_pair, pairs, false);
            TextView label = pair.findViewById(R.id.exampleLabel);
            TextView en = pair.findViewById(R.id.exampleEnglish);
            TextView vi = pair.findViewById(R.id.exampleVietnamese);
            View speakExample = pair.findViewById(R.id.btnSpeakExample);
            label.setText(R.string.word_example_label);
            en.setText(i < english.size() ? english.get(i) : getString(R.string.placeholder_value));
            vi.setText(i < vietnamese.size() ? vietnamese.get(i) : getString(R.string.placeholder_value));
            if (i < english.size() && !english.get(i).trim().isEmpty()) {
                String sentence = english.get(i);
                speakExample.setOnClickListener(view -> speak(sentence, false));
            } else {
                speakExample.setVisibility(View.GONE);
            }
            pairs.addView(pair);
        }
        refreshSaveButton();
        if (previewMode) {
            binding.btnSave.setVisibility(View.GONE);
            binding.tvStudyStatus.setVisibility(View.GONE);
            binding.btnAddToDeck.setVisibility(View.GONE);
            binding.personalActions.setVisibility(View.GONE);
            binding.dividerProgress.setVisibility(View.GONE);
            binding.rowProgressSchedule.setVisibility(View.GONE);
            return;
        }
        boolean fromDeck = deckKey != null;
        binding.btnAddToDeck.setVisibility(fromDeck ? View.GONE : View.VISIBLE);
        binding.personalActions.setVisibility(fromDeck ? View.VISIBLE : View.GONE);
        binding.btnEditPersonal.setVisibility(
                fromDeck && VocabularyStore.isPersonalWord(word) ? View.VISIBLE : View.GONE);
        binding.btnRemoveFromDeck.setVisibility(fromDeck ? View.VISIBLE : View.GONE);
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }

    private void bindProgressSchedule() {
        if (store == null) {
            binding.dividerProgress.setVisibility(View.GONE);
            binding.rowProgressSchedule.setVisibility(View.GONE);
            return;
        }
        binding.dividerProgress.setVisibility(View.VISIBLE);
        binding.rowProgressSchedule.setVisibility(View.VISIBLE);
        long dueDay = store.dueDay(word);
        long today = StudyClock.today();
        if (dueDay == Long.MAX_VALUE) {
            binding.tvProgressSchedule.setText(R.string.word_detail_not_studied);
            binding.tvProgressSchedule.setTextColor(getColor(R.color.text_secondary));
        } else if (dueDay < today) {
            binding.tvProgressSchedule.setText(getString(R.string.word_detail_due_overdue, today - dueDay));
            binding.tvProgressSchedule.setTextColor(getColor(R.color.error));
        } else if (dueDay == today) {
            binding.tvProgressSchedule.setText(R.string.word_detail_due_today);
            binding.tvProgressSchedule.setTextColor(getColor(R.color.primary));
        } else {
            binding.tvProgressSchedule.setText(getString(R.string.word_detail_due_in_days, dueDay - today));
            binding.tvProgressSchedule.setTextColor(getColor(R.color.secondary));
        }
    }

    private String valueOrPlaceholder(String value) {
        return value == null || value.trim().isEmpty() ? getString(R.string.placeholder_value) : value;
    }

    private void refreshSaveButton() {
        boolean saved = store != null && store.isSaved(VocabularyStore.FAVORITES, word);
        binding.btnSave.setIconResource(saved ? R.drawable.ic_star : R.drawable.ic_star_outline);
        binding.btnSave.setText(saved ? R.string.word_detail_saved_short : R.string.word_detail_save_short);
        binding.btnSave.setSelected(saved);
        binding.btnSave.setContentDescription(getString(saved ? R.string.remove_saved_word : R.string.save_word));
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

    // Dùng chung bộ đọc của ứng dụng: slow = true để đọc chậm.
    private void speak(String text, boolean slow) {
        if (text == null || text.trim().isEmpty()) return;
        if (speaker == null) {
            speaker = new WordSpeaker(this);
        }
        speaker.speak(text, slow);
    }

    private void addToDeck() {
        if (store == null) {
            Toast.makeText(this, R.string.word_detail_login_to_add_deck, Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> decks = store.decks();
        if (decks.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.word_detail_add_to_deck)
                    .setMessage(R.string.word_detail_create_deck_first)
                    .setPositiveButton(R.string.personal_decks, (dialog, which) ->
                            startActivity(VocabularyDecksActivity.intent(this)))
                    .setNegativeButton(R.string.catalog_cancel, null)
                    .show();
            return;
        }
        String[] labels = new String[decks.size()];
        for (int i = 0; i < decks.size(); i++) {
            String deck = decks.get(i);
            boolean exists = store.isSaved(VocabularyStore.deckKey(deck), word);
            labels[i] = exists ? deck + " (Đã có)" : deck;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.word_detail_choose_deck)
                .setItems(labels, (dialog, position) -> {
                    String deck = decks.get(position);
                    if (!store.decks().contains(deck)) {
                        Toast.makeText(this, R.string.word_detail_deck_missing, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String deckKey = VocabularyStore.deckKey(deck);
                    if (store.isSaved(deckKey, word)) {
                        Toast.makeText(this, "Từ này đã có trong bộ từ " + deck + ".", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    store.setSaved(deckKey, word, true);
                    if (!store.isSaved(deckKey, word)) {
                        Toast.makeText(this, R.string.word_detail_deck_missing, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(this, getString(R.string.word_detail_added_to_deck, deck),
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void editPersonalWord() {
        if (deckKey == null || !VocabularyStore.isPersonalWord(word)) return;
        wordEditorLauncher.launch(VocabularyWordEditorActivity.intent(this, deckKey, word));
    }

    private void confirmRemoveFromDeck() {
        if (deckKey == null || word == null || store == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_remove_word_title)
                .setMessage(getString(R.string.vocabulary_remove_word_message, word.english))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, (dialog, which) -> {
                    store.data.remove(changed);
                    store.setSaved(deckKey, word, false);
                    finish();
                })
                .show();
    }
}
