package com.example.englishvocabularyapp.ui.user;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyBinding;
import com.example.englishvocabularyapp.databinding.ItemVocabularyWordBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.button.MaterialButton;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;

public class VocabularyActivity extends AppCompatActivity {

    private static final ExecutorService CSV_WORKER = Executors.newSingleThreadExecutor();
    private static final String STATE_CSV_DECK = "csv_deck";
    static final String DUE = "due";
    static final String RECENT = "recent";
    static final String PRACTICE_SOURCE = "practice_source";
    static final String DAILY = "daily";
    static final String DECKS = "decks";
    static final String FLASH = "flash";
    static final String FAVORITES = "favorites";
    private static final String EXTRA_MODE = "mode";
    private static final String EXTRA_TOPIC = "topic";
    private static final String EXTRA_WORD = "word";
    private static final String TOPIC_FLASH = "topic_flash";
    private static final String DETAIL = "detail";

    private ActivityVocabularyBinding binding;
    private VocabularyStore store;
    private WordSpeaker speaker;
    private final Deque<Runnable> history = new ArrayDeque<>();
    private int flashIndex;
    private boolean flipped;
    private ValueAnimator cardFlip;
    private int screenGeneration;
    private boolean practiceSource;
    private String csvDeck;
    private final ActivityResultLauncher<String[]> importPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::readCsvPreview);
    private final ActivityResultLauncher<String> exportPicker = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), this::writeCsvFile);

    static Intent intent(Context context, String mode) {
        return new Intent(context, VocabularyActivity.class).putExtra(EXTRA_MODE, mode);
    }

    static Intent forTopic(Context context, String topic) {
        return intent(context, TOPIC_FLASH).putExtra(EXTRA_TOPIC, topic);
    }

    static Intent forWord(Context context, String wordId) {
        return intent(context, DETAIL).putExtra(EXTRA_WORD, wordId);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        csvDeck = state == null ? null : state.getString(STATE_CSV_DECK);
        binding = ActivityVocabularyBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(binding.getRoot());
        WindowCompat.getInsetsController(getWindow(), binding.getRoot()).setAppearanceLightStatusBars(false);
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
        binding.btnBack.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (history.isEmpty()) {
                    finish();
                } else {
                    history.pop().run();
                }
            }
        });

        String mode = getIntent().getStringExtra(EXTRA_MODE);
        practiceSource = PRACTICE_SOURCE.equals(mode);
        if (DETAIL.equals(mode)) {
            String wordId = getIntent().getStringExtra(EXTRA_WORD);
            for (Word word : store.words) {
                if (word.id.equals(wordId)) {
                    showWord(word, null);
                    return;
                }
            }
            finish();
            return;
        } else if (TOPIC_FLASH.equals(mode)) {
            List<Word> words = wordsInTopic(getIntent().getStringExtra(EXTRA_TOPIC));
            if (words.isEmpty()) {
                finish();
                return;
            }
            flashIndex = state != null ? Math.min(store.lastIndex(), words.size() - 1) : 0;
            flipped = false;
            store.startSession(words, flashIndex);
            showFlash(words);
            return;
        } else if (DAILY.equals(mode)) {
            showDaily();
        } else if (DECKS.equals(mode)) {
            showDecks();
        } else if (FAVORITES.equals(mode)) {
            showFavorites();
        } else if (DUE.equals(mode)) {
            showDue();
        } else if (RECENT.equals(mode)) {
            showRecent();
        } else {
            showSources();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_CSV_DECK, csvDeck);
    }

    @Override
    protected void onDestroy() {
        if (cardFlip != null) {
            cardFlip.cancel();
        }
        if (speaker != null) {
            speaker.close();
        }
        super.onDestroy();
    }

    private void speak(Word word, boolean slow) {
        if (speaker == null) {
            speaker = new WordSpeaker(this);
        }
        speaker.speak(word.english, slow);
    }

    private void resetScreen(String title, String description) {
        if (cardFlip != null) {
            cardFlip.cancel();
            cardFlip = null;
            binding.tvCard.setRotationY(0f);
        }
        if (screenGeneration > 0) {
            binding.content.setAlpha(0.55f);
            binding.content.animate().alpha(1f).setDuration(160).start();
        }
        screenGeneration++;
        binding.tvTitle.setText(title);
        binding.tvDescription.setText(description);
        binding.tvCard.setVisibility(View.GONE);
        binding.tvCard.setOnClickListener(null);
        binding.tvCard.setClickable(false);
        binding.tvCard.setFocusable(false);
        binding.tvCard.setContentDescription(null);
        binding.reviewButtons.setVisibility(View.GONE);
        binding.editDescription.setVisibility(View.GONE);
        binding.editFolder.setVisibility(View.GONE);
        binding.wordForm.setVisibility(View.GONE);
        binding.editDeck.setVisibility(View.GONE);
        binding.listWords.clearChoices();
        binding.listWords.setChoiceMode(ListView.CHOICE_MODE_NONE);
        binding.listWords.setOnItemClickListener(null);
        binding.listWords.setAdapter(null);
        binding.listWords.setVisibility(View.GONE);
        hideButton(binding.btnPrimary);
        hideButton(binding.btnSecondary);
        hideButton(binding.btnThird);
        hideButton(binding.btnFourth);
        hideButton(binding.btnFifth);
        hideButton(binding.btnNormalSpeech);
        hideButton(binding.btnSlowSpeech);
    }

    private void hideButton(MaterialButton button) {
        button.setVisibility(View.GONE);
        button.setOnClickListener(null);
    }

    private void showButton(MaterialButton button, String label, Runnable action) {
        button.setText(label);
        button.setEnabled(true);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(view -> action.run());
    }

    private void showRows(List<String> labels, IntConsumer onSelect) {
        binding.listWords.setVisibility(View.VISIBLE);
        binding.listWords.setAdapter(new ArrayAdapter<>(this, R.layout.item_topic_text, labels));
        binding.listWords.setOnItemClickListener(onSelect == null ? null
                : (parent, view, position, id) -> onSelect.accept(position));
    }

    private void showWordRows(List<Word> words, IntConsumer onSelect) {
        List<String> labels = new ArrayList<>();
        for (Word word : words) {
            labels.add(getString(R.string.topics_word_row, word.english, word.meaning));
        }
        showVocabularyRows(words, labels, onSelect);
    }

    private void showVocabularyRows(List<Word> words, List<String> labels, IntConsumer onSelect) {
        binding.listWords.setVisibility(View.VISIBLE);
        binding.listWords.setAdapter(new ArrayAdapter<String>(this, R.layout.item_vocabulary_word, labels) {
            @Override
            public View getView(int position, View oldView, android.view.ViewGroup parent) {
                ItemVocabularyWordBinding row = oldView == null
                        ? ItemVocabularyWordBinding.inflate(getLayoutInflater(), parent, false)
                        : ItemVocabularyWordBinding.bind(oldView);
                row.tvWord.setText(labels.get(position));
                row.btnDetails.setOnClickListener(view ->
                        startActivity(VocabularyWordDetailActivity.intent(
                                VocabularyActivity.this, words.get(position).id)));
                return row.getRoot();
            }
        });
        binding.listWords.setOnItemClickListener(onSelect == null ? null
                : (parent, view, position, id) -> onSelect.accept(position));
    }

    private void showDaily() {
        int day = store.dayIndex();
        List<Word> words = store.dailyWords(day);
        resetScreen("Từ vựng hằng ngày", words.isEmpty()
                ? "Chưa đọc được dữ liệu CSV."
                : "Ngày " + (day + 1) + " · " + words.size() + " từ");
        if (!words.isEmpty()) {
            showWordRows(words, index -> openWord(words.get(index), null, this::showDaily));
            showButton(binding.btnPrimary, "Học bằng thẻ", () -> openFlash(words, this::showDaily));
        }
    }

    private void showFavorites() {
        List<Word> words = store.savedWords(VocabularyStore.FAVORITES);
        resetScreen("Sổ tay yêu thích", words.isEmpty()
                ? "Mở một từ trong mục Từ vựng hằng ngày và chọn Lưu yêu thích."
                : words.size() + " từ đã lưu");
        if (!words.isEmpty()) {
            showWordRows(words, index -> openWord(words.get(index), null, this::showFavorites));
            showButton(binding.btnPrimary, "Học bằng thẻ", () -> openFlash(words, this::showFavorites));
            showButton(binding.btnSecondary, "Luyện tập", () -> sendToPractice(words));
        }
    }

    private void showDecks() {
        List<String> decks = store.decks();
        decks.sort(Comparator.comparing(store::deckFolder, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(String.CASE_INSENSITIVE_ORDER));
        resetScreen("Bộ từ vựng cá nhân", decks.isEmpty()
                ? "Tạo bộ đầu tiên hoặc nhập CSV vào kho từ."
                : "Chọn một bộ từ để mở.");
        showButton(binding.btnPrimary, "Tạo bộ từ", () -> showDeckEditor(null));
        showButton(binding.btnSecondary, "Nhập CSV", () -> pickCsv(null));
        showButton(binding.btnThird, "Lưu CSV kho từ", () -> saveCsv(null));
        List<String> names = new ArrayList<>();
        for (String name : decks) {
            String folder = store.deckFolder(name);
            names.add(folder.isEmpty() ? name : folder + " / " + name);
        }
        showRows(names, index -> {
            history.push(this::showDecks);
            showDeck(decks.get(index));
        });
    }

    private void showDeckEditor(String oldName) {
        history.push(oldName == null ? this::showDecks : () -> showDeck(oldName));
        resetScreen(oldName == null ? "Tạo bộ từ" : "Sửa bộ từ", "Đặt tên và thư mục lưu.");
        prepareField(binding.editDeck, oldName == null ? "" : oldName);
        prepareField(binding.editDescription, oldName == null ? "" : store.deckDescription(oldName));
        prepareField(binding.editFolder, oldName == null ? "" : store.deckFolder(oldName));
        showButton(binding.btnPrimary, "Lưu bộ từ", () -> {
            String name = text(binding.editDeck);
            if (!store.saveDeck(oldName, name, text(binding.editDescription), text(binding.editFolder))) {
                binding.editDeck.setError("Nhập tên bộ từ chưa được dùng");
                return;
            }
            history.pop();
            if (oldName == null) {
                showDecks();
            } else {
                showDeck(name);
            }
        });
    }

    private void prepareField(EditText field, String value) {
        field.setText(value);
        field.setError(null);
        field.setVisibility(View.VISIBLE);
    }

    private String text(EditText field) {
        return field.getText().toString().trim();
    }

    private void showDeck(String name) {
        String key = VocabularyStore.deckKey(name);
        List<Word> words = store.savedWords(key);
        String description = store.deckDescription(name);
        resetScreen(name, (description.isEmpty() ? "" : description + "\n")
                + (words.isEmpty() ? "Bộ này chưa có từ." : words.size() + " từ"));
        showButton(binding.btnPrimary, "Chọn từ", () -> openWordPicker(name));
        if (!words.isEmpty()) {
            showButton(binding.btnSecondary, "Flashcard", () -> openFlash(words, () -> showDeck(name)));
            showButton(binding.btnFifth, "Luyện tập", () -> sendToPractice(words));
        }
        showButton(binding.btnThird, "Thêm từ tự nhập", () ->
                showPersonalWordEditor(key, null, () -> showDeck(name)));
        showButton(binding.btnFourth, "Quản lý bộ từ", () -> showDeckOptions(name));
        showWordRows(words, index -> openWord(words.get(index), key, () -> showDeck(name)));
    }

    private void showDeckOptions(String name) {
        history.push(() -> showDeck(name));
        renderDeckOptions(name);
    }

    private void renderDeckOptions(String name) {
        resetScreen("Quản lý bộ từ", name);
        showButton(binding.btnPrimary, "Sửa tên và mô tả", () -> {
            history.pop();
            showDeckEditor(name);
        });
        showButton(binding.btnSecondary, "Nhập CSV", () -> pickCsv(name));
        if (!store.savedWords(VocabularyStore.deckKey(name)).isEmpty()) {
            showButton(binding.btnThird, "Lưu CSV của bộ", () -> saveCsv(name));
        }
        showButton(binding.btnFourth, "Xóa bộ từ", () -> {
            resetScreen("Xóa bộ từ", "Xóa bộ “" + name + "” khỏi thiết bị?");
            showButton(binding.btnPrimary, "Xác nhận xóa", () -> {
                store.deleteDeck(name);
                history.pop();
                getOnBackPressedDispatcher().onBackPressed();
            });
        });
    }

    private void showPersonalWordEditor(String key, Word word, Runnable back) {
        history.push(back);
        resetScreen(word == null ? "Thêm từ tự nhập" : "Sửa từ trong bộ",
                "Nhập từ tiếng Anh và nghĩa tiếng Việt.");
        binding.wordForm.setVisibility(View.VISIBLE);
        binding.wordForm.scrollTo(0, 0);
        prepareField(binding.editEnglish, word == null ? "" : word.english);
        prepareField(binding.editMeaning, word == null ? "" : word.meaning);
        prepareField(binding.editIpa, word == null ? "" : word.ipa);
        prepareField(binding.editExampleEn, word == null ? "" : word.exampleEn);
        prepareField(binding.editExampleVi, word == null ? "" : word.exampleVi);
        showButton(binding.btnPrimary, "Lưu từ", () -> {
            String english = text(binding.editEnglish);
            String meaning = text(binding.editMeaning);
            if (english.isEmpty() || meaning.isEmpty()) {
                (english.isEmpty() ? binding.editEnglish : binding.editMeaning)
                        .setError("Không được để trống");
                return;
            }
            try {
                store.savePersonalWord(key, word, english, meaning, text(binding.editIpa),
                        text(binding.editExampleEn), text(binding.editExampleVi));
                getOnBackPressedDispatcher().onBackPressed();
            } catch (IOException error) {
                Toast.makeText(this, error.getLocalizedMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void pickCsv(String deck) {
        csvDeck = deck;
        // Một số trình quản lý tệp gắn CSV với kiểu MIME khác nhau.
        importPicker.launch(new String[]{"*/*"});
    }

    private void saveCsv(String deck) {
        csvDeck = deck;
        exportPicker.launch("tu-vung.csv");
    }

    private void readCsvPreview(Uri uri) {
        if (uri == null || store == null) {
            return;
        }
        int generation = screenGeneration;
        String target = csvDeck;
        CSV_WORKER.execute(() -> {
            try (InputStream stream = getContentResolver().openInputStream(uri)) {
                if (stream == null) {
                    throw new IOException("Không mở được tệp CSV.");
                }
                List<Word> preview = VocabularyCsv.read(
                        new InputStreamReader(stream, StandardCharsets.UTF_8.newDecoder()));
                onCurrentScreen(generation, () -> showCsvPreview(preview, target));
            } catch (IOException | SecurityException error) {
                showCsvError(generation, error);
            }
        });
    }

    private void showCsvPreview(List<Word> preview, String target) {
        history.push(target == null ? this::showDecks : () -> renderDeckOptions(target));
        resetScreen("Xem trước CSV", preview.isEmpty()
                ? "Tệp chỉ có tiêu đề, chưa có từ để nhập."
                : preview.size() + " dòng · " + (target == null ? "Kho từ" : target)
                        + " · Bỏ qua từ trùng");
        if (!preview.isEmpty()) {
            showWordRows(preview, null);
            showButton(binding.btnPrimary, "Xác nhận nhập", () -> {
                binding.btnPrimary.setEnabled(false);
                int generation = screenGeneration;
                CSV_WORKER.execute(() -> {
                    try {
                        int count = store.importWords(preview, target);
                        onCurrentScreen(generation, () -> {
                            Toast.makeText(this, count == 0 ? "Không có từ mới để thêm."
                                    : "Đã thêm " + count + " từ.", Toast.LENGTH_SHORT).show();
                            getOnBackPressedDispatcher().onBackPressed();
                        });
                    } catch (IOException error) {
                        onCurrentScreen(generation, () -> binding.btnPrimary.setEnabled(true));
                        showCsvError(generation, error);
                    }
                });
            });
        }
    }

    private void writeCsvFile(Uri uri) {
        if (uri == null || store == null) {
            return;
        }
        int generation = screenGeneration;
        String deck = csvDeck;
        CSV_WORKER.execute(() -> {
            try {
                try (OutputStream stream = getContentResolver().openOutputStream(uri, "wt")) {
                    if (stream == null) {
                        throw new IOException("Không mở được tệp để ghi.");
                    }
                    try (OutputStreamWriter writer = new OutputStreamWriter(stream,
                            StandardCharsets.UTF_8)) {
                        store.exportCsv(writer, deck);
                    }
                }
                onCurrentScreen(generation, () ->
                        Toast.makeText(this, "Đã lưu CSV.", Toast.LENGTH_SHORT).show());
            } catch (IOException | SecurityException error) {
                showCsvError(generation, error);
            }
        });
    }

    private void showCsvError(int generation, Exception error) {
        Log.w("VocabularyActivity", "CSV operation failed", error);
        onCurrentScreen(generation, () -> Toast.makeText(this,
                "Lỗi CSV: " + error.getLocalizedMessage(), Toast.LENGTH_LONG).show());
    }

    private void onCurrentScreen(int generation, Runnable action) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed() && screenGeneration == generation) {
                action.run();
            }
        });
    }

    private void openWordPicker(String name) {
        history.push(() -> showDeck(name));
        String key = VocabularyStore.deckKey(name);
        resetScreen("Chọn từ vào bộ", "Chạm vào một từ để thêm hoặc bỏ khỏi bộ.");
        renderPicker(key);
    }

    private void renderPicker(String key) {
        List<String> labels = new ArrayList<>();
        Set<String> selected = new HashSet<>();
        for (Word word : store.savedWords(key)) {
            selected.add(word.id);
        }
        List<Word> available = store.words;
        for (Word word : available) {
            labels.add((selected.contains(word.id) ? "Đã thêm · " : "")
                    + getString(R.string.topics_word_row, word.english, word.meaning));
        }
        showVocabularyRows(available, labels, index -> {
            Word word = available.get(index);
            store.setSaved(key, word, !store.isSaved(key, word));
            int first = binding.listWords.getFirstVisiblePosition();
            View row = binding.listWords.getChildAt(0);
            int top = row == null ? 0 : row.getTop();
            renderPicker(key);
            binding.listWords.setSelectionFromTop(first, top);
        });
    }

    private void openWord(Word word, String deckKey, Runnable goBack) {
        history.push(goBack);
        showWord(word, deckKey);
    }

    private void showWord(Word word, String deckKey) {
        resetScreen(word.english, word.topic);
        binding.tvCard.setText(word.translation());
        showSpeechButtons(word);
        binding.tvCard.setVisibility(View.VISIBLE);
        boolean favorite = store.isSaved(VocabularyStore.FAVORITES, word);
        showButton(binding.btnPrimary, favorite ? "Bỏ yêu thích" : "Lưu yêu thích", () -> {
            store.setSaved(VocabularyStore.FAVORITES, word, !favorite);
            showWord(word, deckKey);
        });
        if (deckKey != null) {
            showButton(binding.btnSecondary, "Sửa từ", () -> {
                Runnable goBack = history.pop();
                showPersonalWordEditor(deckKey, word, goBack);
            });
            showButton(binding.btnThird, "Bỏ từ khỏi bộ", () -> {
                store.setSaved(deckKey, word, false);
                getOnBackPressedDispatcher().onBackPressed();
            });
        } else {
            showButton(binding.btnSecondary, "Thêm vào bộ", () -> showCopyTargets(word));
        }
    }

    private void showCopyTargets(Word word) {
        history.push(() -> showWord(word, null));
        List<String> decks = store.decks();
        resetScreen("Thêm “" + word.english + "” vào bộ", decks.isEmpty()
                ? "Tạo bộ cá nhân trước để thêm từ."
                : "Chọn một bộ cá nhân.");
        if (decks.isEmpty()) {
            showButton(binding.btnPrimary, "Mở Bộ từ cá nhân",
                    () -> startActivity(intent(this, DECKS)));
        } else {
            showRows(decks, index -> {
                store.setSaved(VocabularyStore.deckKey(decks.get(index)), word, true);
                Toast.makeText(this, "Đã thêm vào " + decks.get(index), Toast.LENGTH_SHORT).show();
                getOnBackPressedDispatcher().onBackPressed();
            });
        }
    }

    private void showSources() {
        List<String> labels = new ArrayList<>();
        List<List<Word>> sources = new ArrayList<>();
        addSource(labels, sources, "Từ hôm nay", store.dailyWords(store.dayIndex()));
        addSource(labels, sources, "Toàn bộ kho từ", store.words);
        addSource(labels, sources, "Sổ tay yêu thích", store.savedWords(VocabularyStore.FAVORITES));
        for (String deck : store.decks()) {
            addSource(labels, sources, "Bộ cá nhân · " + deck, store.savedWords(VocabularyStore.deckKey(deck)));
        }
        Map<String, List<Word>> topics = new LinkedHashMap<>();
        for (Word word : store.words) {
            topics.computeIfAbsent(word.topic, key -> new ArrayList<>()).add(word);
        }
        for (Map.Entry<String, List<Word>> topic : topics.entrySet()) {
            addSource(labels, sources, "Chủ đề · " + topic.getKey(), topic.getValue());
        }
        resetScreen(practiceSource ? "Chọn nguồn luyện tập" : "Học bằng thẻ", sources.isEmpty()
                ? "Kho từ chưa có dữ liệu. Nhập CSV ở Bộ từ vựng cá nhân."
                : "Chọn bộ từ để học.");
        if (!sources.isEmpty()) {
            showRows(labels, index -> openSelectedSource(sources.get(index)));
            showButton(binding.btnPrimary, "Gộp nhiều nguồn", () -> showMultipleSources(labels, sources));
        }
    }

    private List<Word> wordsInTopic(String topic) {
        List<Word> words = new ArrayList<>();
        for (Word word : store.words) {
            if (word.topic.equals(topic)) {
                words.add(word);
            }
        }
        return words;
    }

    private void showMultipleSources(List<String> labels, List<List<Word>> sources) {
        history.push(this::showSources);
        resetScreen("Gộp nhiều nguồn", "Đánh dấu các bộ muốn học rồi bấm Bắt đầu.");
        binding.listWords.setVisibility(View.VISIBLE);
        binding.listWords.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        binding.listWords.setAdapter(new ArrayAdapter<>(this, R.layout.item_topic_choice, labels));
        showButton(binding.btnPrimary, "Bắt đầu", () -> {
            Map<String, Word> merged = new LinkedHashMap<>();
            for (int i = 0; i < sources.size(); i++) {
                if (binding.listWords.isItemChecked(i)) {
                    for (Word word : sources.get(i)) {
                        merged.putIfAbsent(word.id, word);
                    }
                }
            }
            if (!merged.isEmpty()) {
                history.pop();
                openSelectedSource(new ArrayList<>(merged.values()));
            } else {
                Toast.makeText(this, "Chọn ít nhất một bộ từ.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openSelectedSource(List<Word> words) {
        if (practiceSource) {
            sendToPractice(words);
            finish();
        } else {
            openFlash(words, this::showSources);
        }
    }

    private void sendToPractice(List<Word> words) {
        store.setPracticeWords(words);
        startActivity(PracticeActivity.forSelectedVocabulary(this));
    }

    private void addSource(List<String> labels, List<List<Word>> sources, String name, List<Word> words) {
        if (!words.isEmpty()) {
            labels.add(name + " · " + words.size() + " từ");
            sources.add(words);
        }
    }

    private void showDue() {
        List<Word> due = store.dueWords();
        resetScreen("Ôn từ đến hạn", due.isEmpty()
                ? "Hôm nay chưa có từ đến hạn. Lật thẻ rồi chọn Quên, Khó hoặc Nhớ để lên lịch."
                : due.size() + " từ đang chờ ôn.");
        if (due.isEmpty()) {
            showButton(binding.btnPrimary, "Học bằng thẻ", this::showSources);
        } else {
            showButton(binding.btnPrimary, "Bắt đầu ôn", () -> openFlash(due, this::showDue));
            showWordRows(due, null);
        }
    }

    private void showRecent() {
        List<Word> recent = store.lastWords();
        if (recent.isEmpty()) {
            resetScreen("Tiếp tục học", "Chưa có phiên học nào.");
            showButton(binding.btnPrimary, "Chọn nguồn từ", this::showSources);
            return;
        }
        flashIndex = Math.min(store.lastIndex(), recent.size() - 1);
        flipped = false;
        showFlash(recent);
    }

    private void openFlash(List<Word> words, Runnable goBack) {
        history.push(goBack);
        flashIndex = 0;
        flipped = false;
        store.startSession(words, flashIndex);
        showFlash(words);
    }

    private void showFlash(List<Word> words) {
        Word word = words.get(flashIndex);
        resetScreen("Flashcard", (flashIndex + 1) + " / " + words.size() + " · " + word.topic
                + "\nChạm vào thẻ để lật.");
        binding.tvCard.setVisibility(View.VISIBLE);
        binding.tvCard.setFocusable(true);
        binding.tvCard.setCameraDistance(8000f * getResources().getDisplayMetrics().density);
        binding.tvCard.setOnClickListener(view -> flipCard(word, words));
        showButton(binding.btnPrimary, "Thẻ trước", () -> moveCard(words, -1));
        showButton(binding.btnSecondary, "Thẻ tiếp", () -> moveCard(words, 1));
        binding.btnPrimary.setEnabled(flashIndex > 0);
        binding.btnSecondary.setEnabled(flashIndex < words.size() - 1);
        renderCardFace(word, words);
    }

    private void flipCard(Word word, List<Word> words) {
        if (cardFlip != null && cardFlip.isStarted()) {
            return;
        }
        boolean initialFace = flipped;
        float direction = initialFace ? -1f : 1f;
        cardFlip = ValueAnimator.ofFloat(0f, 180f);
        cardFlip.setDuration(280);
        cardFlip.addUpdateListener(animation -> {
            float angle = (float) animation.getAnimatedValue();
            if (angle >= 90f && flipped == initialFace) {
                flipped = !initialFace;
                renderCardFace(word, words);
            }
            binding.tvCard.setRotationY(direction * (angle < 90f ? angle : angle - 180f));
        });
        cardFlip.start();
    }

    private void renderCardFace(Word word, List<Word> words) {
        binding.tvCard.setText(flipped ? word.translation() : word.english);
        binding.tvCard.setContentDescription((flipped ? "Mặt sau: " : "Mặt trước: ")
                + binding.tvCard.getText() + ". Chạm để lật.");
        hideButton(binding.btnNormalSpeech);
        hideButton(binding.btnSlowSpeech);
        binding.reviewButtons.setVisibility(flipped ? View.VISIBLE : View.GONE);
        if (flipped) {
            showButton(binding.btnForgot, "Quên", () -> rateCard(word, words, 1));
            showButton(binding.btnHard, "Khó", () -> rateCard(word, words, 3));
            showButton(binding.btnRemembered, "Nhớ", () -> rateCard(word, words, 7));
        } else {
            showSpeechButtons(word);
        }
    }

    private void showSpeechButtons(Word word) {
        showButton(binding.btnNormalSpeech, "Đọc từ", () -> speak(word, false));
        showButton(binding.btnSlowSpeech, "Đọc chậm", () -> speak(word, true));
    }

    private void rateCard(Word word, List<Word> words, int days) {
        store.scheduleReview(word, days);
        Toast.makeText(this, "Đã hẹn ôn sau " + days + " ngày.", Toast.LENGTH_SHORT).show();
        if (flashIndex + 1 < words.size()) {
            moveCard(words, 1);
        } else {
            resetScreen("Đã đến cuối bộ", "Đã lưu lịch ôn cho các thẻ đã đánh giá.");
            showButton(binding.btnPrimary, "Kết thúc",
                    () -> getOnBackPressedDispatcher().onBackPressed());
        }
    }

    private void moveCard(List<Word> words, int step) {
        flashIndex += step;
        store.updateSessionPosition(flashIndex);
        flipped = false;
        showFlash(words);
    }
}
