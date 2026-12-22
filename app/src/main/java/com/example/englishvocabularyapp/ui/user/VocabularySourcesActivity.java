package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityVocabularySourcesBinding;
import com.example.englishvocabularyapp.databinding.ItemSourceChoiceBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Màn chọn nguồn từ vựng cho Học Flashcard / Luyện tập.
 *
 * Người dùng chạm để tick MỘT hoặc NHIỀU nguồn (Từ hôm nay, Toàn bộ kho từ, Sổ tay yêu thích,
 * bộ cá nhân, chủ đề mẫu). Thanh dưới cùng hiển thị số nguồn / số từ đã chọn (đã loại trùng)
 * và nút "Bắt đầu" để nạp danh sách từ sang màn Flashcard hoặc Luyện tập.
 */
public class VocabularySourcesActivity extends AppCompatActivity {
    private static final String EXTRA_PRACTICE = "practice";
    private static final String EXTRA_PRACTICE_MODE = "practice_mode";
    private static final String STATE_SELECTED = "selected_sources";
    private static final String STATE_WORDS = "chosen_word_ids";
    private static final String EXTRA_WORD_LIMIT = "word_limit";
    static final String RESULT_WORDS = "result_word_ids";

    private ActivityVocabularySourcesBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private SourceAdapter adapter;
    private List<Row> rows = new ArrayList<>();
    private final Set<String> selectedKeys = new LinkedHashSet<>();
    private final Set<String> chosenWords = new LinkedHashSet<>();
    private boolean practice;
    private int examWordLimit;
    private PracticeMode practiceMode;
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    static Intent intent(Context context, boolean practice) {
        return new Intent(context, VocabularySourcesActivity.class)
                .putExtra(EXTRA_PRACTICE, practice);
    }

    static Intent intentForPractice(Context context, PracticeMode mode) {
        return new Intent(context, VocabularySourcesActivity.class)
                .putExtra(EXTRA_PRACTICE, true)
                .putExtra(EXTRA_PRACTICE_MODE, mode.name());
    }

    static Intent intentForPracticeExam(Context context, int limit, ArrayList<String> selected) {
        return intent(context, false).putExtra(EXTRA_WORD_LIMIT, limit)
                .putStringArrayListExtra(RESULT_WORDS, selected);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        practice = getIntent().getBooleanExtra(EXTRA_PRACTICE, false);
        examWordLimit = getIntent().getIntExtra(EXTRA_WORD_LIMIT, 0);
        ArrayList<String> savedWords = state == null ? getIntent().getStringArrayListExtra(RESULT_WORDS)
                : state.getStringArrayList(STATE_WORDS);
        if (savedWords != null) chosenWords.addAll(savedWords);
        String modeName = getIntent().getStringExtra(EXTRA_PRACTICE_MODE);
        if (modeName != null) {
            practiceMode = PracticeMode.from(modeName);
        }
        store = new VocabularyStore(this);
        binding = ActivityVocabularySourcesBinding.inflate(getLayoutInflater());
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
        binding.tvTitle.setText(examWordLimit > 0 ? getString(R.string.exam_pick_exam_words) : practice
                ? (practiceMode != null ? getString(practiceMode.title) : getString(R.string.vocabulary_choose_practice_source))
                : getString(R.string.vocabulary_study_by_flashcard));
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnStart.setOnClickListener(view -> startSelected());
        if (examWordLimit > 0) binding.btnStart.setText(R.string.exam_apply_exam_words);
        binding.btnClearSelection.setOnClickListener(view -> {
            selectedKeys.clear();
            chosenWords.clear();
            adapter.notifyDataSetChanged();
            updateSelection();
        });

        adapter = new SourceAdapter();
        binding.listSources.setAdapter(adapter);
        binding.listSources.setOnItemClickListener((parent, view, position, id) ->
                toggle(rows.get(position)));

        if (state != null) {
            ArrayList<String> saved = state.getStringArrayList(STATE_SELECTED);
            if (saved != null) selectedKeys.addAll(saved);
        }
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList(STATE_SELECTED, new ArrayList<>(selectedKeys));
        outState.putStringArrayList(STATE_WORDS, new ArrayList<>(chosenWords));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store == null || !store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        store.data.observe(dataChanged);
        dataChanged.run();
        catalogWatch = CatalogRepository.watch(this, dataChanged);
    }

    @Override
    protected void onPause() {
        if (catalogWatch != null) {
            catalogWatch.remove();
            catalogWatch = null;
        }
        if (store != null) store.data.remove(dataChanged);
        super.onPause();
    }

    private void render() {
        rows = buildRows();
        Set<String> available = new HashSet<>();
        for (Row row : rows) {
            if (row.isSource()) available.add(row.key);
        }
        // Bỏ tick những nguồn không còn tồn tại (ví dụ bộ vừa bị xóa).
        selectedKeys.retainAll(available);

        boolean empty = available.isEmpty();
        binding.tvDescription.setText(empty
                ? R.string.vocabulary_sources_empty
                : practice ? R.string.practice_pick_words_description : R.string.flashcard_pick_words_description);
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.tvEmptyMessage.setText(R.string.vocabulary_sources_empty);
        }
        binding.listSources.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.selectionBar.setVisibility(empty ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
        updateSelection();
    }

    private List<Row> buildRows() {
        List<Row> result = new ArrayList<>();
        List<Word> allWords = store.allWords();

        if (!practice) {
            result.add(Row.header(getString(R.string.vocabulary_difficult_section)));
            List<Word> difficult = store.difficultWords(allWords);
            if (difficult.isEmpty()) {
                result.add(Row.header(getString(R.string.vocabulary_difficult_empty)));
            } else {
                addSource(result, "difficult:all", getString(R.string.vocabulary_difficult_all),
                        difficult, R.drawable.ic_flashcard, R.drawable.bg_peach, R.color.warning);
                for (String deck : store.decks()) {
                    addSource(result, "difficult:deck:" + deck,
                            getString(R.string.vocabulary_source_deck, deck),
                            store.difficultWords(store.savedWords(VocabularyStore.deckKey(deck))),
                            R.drawable.ic_folder, R.drawable.bg_peach, R.color.warning);
                }
                Map<String, List<Word>> difficultTopics = new LinkedHashMap<>();
                for (Word word : difficult) {
                    difficultTopics.computeIfAbsent(word.topic, ignored -> new ArrayList<>()).add(word);
                }
                for (Map.Entry<String, List<Word>> topic : difficultTopics.entrySet()) {
                    addSource(result, "difficult:topic:" + topic.getKey(),
                            getString(R.string.vocabulary_source_topic, topic.getKey()), topic.getValue(),
                            R.drawable.ic_book, R.drawable.bg_peach, R.color.warning);
                }
            }
        }

        List<Row> suggested = new ArrayList<>();
        addSource(suggested, "daily", getString(R.string.vocabulary_source_daily),
                store.dailyWords(store.dayIndex()),
                R.drawable.ic_calendar, R.drawable.bg_tint, R.color.primary);
        addSource(suggested, "library", getString(R.string.vocabulary_source_library),
                allWords,
                R.drawable.ic_book, R.drawable.bg_tint, R.color.primary);
        addSource(suggested, "favorites", getString(R.string.vocabulary_source_favorites),
                store.savedWords(VocabularyStore.FAVORITES),
                R.drawable.ic_star, R.drawable.bg_peach, R.color.warning);
        if (practice) {
            addSource(suggested, "due", getString(R.string.vocabulary_due_title),
                    store.dueWords(),
                    R.drawable.ic_calendar, R.drawable.bg_tint, R.color.primary);
            addSource(suggested, "difficult:all", getString(R.string.vocabulary_difficult_all),
                    store.difficultWords(allWords),
                    R.drawable.ic_flashcard, R.drawable.bg_peach, R.color.warning);
            List<Word> leechWords = new ArrayList<>();
            for (LeechStore.Entry entry : new LeechStore(store).entries()) {
                leechWords.add(entry.word);
            }
            addSource(suggested, "leech", getString(R.string.leech_title), leechWords,
                    R.drawable.ic_warning, R.drawable.bg_peach, R.color.warning);
        }
        addSection(result, R.string.vocabulary_section_suggested, suggested);

        List<Row> decks = new ArrayList<>();
        for (String deck : store.decks()) {
            addSource(decks, "deck:" + deck, deck,
                    store.savedWords(VocabularyStore.deckKey(deck)),
                    R.drawable.ic_folder, R.drawable.bg_mint, R.color.secondary);
        }
        addSection(result, R.string.vocabulary_section_decks, decks);

        Map<String, List<Word>> topics = new LinkedHashMap<>();
        for (Word word : allWords) {
            topics.computeIfAbsent(word.topic, key -> new ArrayList<>()).add(word);
        }
        List<Row> topicRows = new ArrayList<>();
        for (Map.Entry<String, List<Word>> topic : topics.entrySet()) {
            String name = topic.getKey() == null || topic.getKey().isEmpty()
                    ? getString(R.string.vocabulary_source_no_topic) : topic.getKey();
            addSource(topicRows, "topic:" + topic.getKey(), name, topic.getValue(),
                    R.drawable.ic_flashcard, R.drawable.bg_tint, R.color.primary);
        }
        addSection(result, R.string.vocabulary_section_topics, topicRows);
        return result;
    }

    private void addSource(List<Row> target, String key, String title, List<Word> words,
            int icon, int iconBackground, int iconTint) {
        if (words.isEmpty()) return;
        target.add(Row.source(key, title, getString(R.string.total_words, words.size()),
                words, icon, iconBackground, iconTint));
    }

    private void addSection(List<Row> result, int title, List<Row> sectionRows) {
        if (sectionRows.isEmpty()) return;
        result.add(Row.header(getString(title)));
        result.addAll(sectionRows);
    }

    private void toggle(Row row) {
        if (row == null || !row.isSource()) return;
        int limit = examWordLimit;
        VocabularyWordSelection.showWords(this, row.title, row.words, chosenWords, limit, store, selection -> {
            for (Word word : row.words) chosenWords.remove(word.id);
            chosenWords.addAll(selection);
            int inRow = VocabularyWordSelection.count(row.words, chosenWords);
            if (inRow > 0) selectedKeys.add(row.key);
            else selectedKeys.remove(row.key);
            adapter.notifyDataSetChanged();
            updateSelection();
        });
    }

    private List<Word> mergedWords() {
        Map<String, Word> merged = new LinkedHashMap<>();
        for (Row row : rows) {
            if (!row.isSource()) continue;
            for (Word word : row.words) {
                if (chosenWords.contains(word.id)) merged.putIfAbsent(word.id, word);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private void updateSelection() {
        int count = mergedWords().size();
        binding.btnStart.setEnabled(examWordLimit > 0 ? count <= examWordLimit : count > 0);
        binding.btnClearSelection.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        binding.tvSelectionTitle.setText(examWordLimit > 0
                ? getString(R.string.exam_target_progress, count, examWordLimit) : count == 0
                ? getString(R.string.exam_source_no_words) : getString(R.string.exam_source_count, count));
        binding.tvSelectionCount.setVisibility(View.GONE);
    }

    private void startSelected() {
        List<Word> merged = mergedWords();
        if (merged.isEmpty() && examWordLimit == 0) {
            Toast.makeText(this, R.string.vocabulary_choose_at_least_one_source,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        openSource(merged);
    }

    private void openSource(List<Word> words) {
        if (examWordLimit > 0) {
            ArrayList<String> ids = new ArrayList<>(words.size());
            for (Word word : words) ids.add(word.id);
            setResult(RESULT_OK, new Intent().putStringArrayListExtra(RESULT_WORDS, ids));
            finish();
            return;
        }
        if (practice) {
            if (practiceMode == PracticeMode.MATCH && words.size() < 2) {
                Toast.makeText(this, R.string.practice_need_two_words, Toast.LENGTH_SHORT).show();
                return;
            }
            store.setPracticeWords(words);
            if (practiceMode != null) {
                startActivity(PracticeSessionActivity.intent(this, practiceMode));
            } else {
                startActivity(PracticeModesActivity.forSelectedVocabulary(this));
            }
            finish();
            return;
        }
        String sourceType = VocabularyStore.SOURCE_MIXED;
        String sourceName = "";
        if (selectedKeys.size() == 1) {
            String key = selectedKeys.iterator().next();
            if ("daily".equals(key)) {
                sourceType = VocabularyStore.SOURCE_DAILY;
            } else if ("library".equals(key)) {
                sourceType = VocabularyStore.SOURCE_LIBRARY;
            } else if ("favorites".equals(key)) {
                sourceType = VocabularyStore.SOURCE_FAVORITES;
            } else if (key.startsWith("deck:")) {
                sourceType = VocabularyStore.SOURCE_DECK;
                sourceName = key.substring("deck:".length());
            } else if (key.startsWith("topic:")) {
                sourceType = VocabularyStore.SOURCE_TOPIC;
                sourceName = key.substring("topic:".length());
            } else if (key.startsWith("difficult:deck:")) {
                sourceType = VocabularyStore.SOURCE_DECK;
                sourceName = key.substring("difficult:deck:".length());
            } else if (key.startsWith("difficult:topic:")) {
                sourceType = VocabularyStore.SOURCE_TOPIC;
                sourceName = key.substring("difficult:topic:".length());
            }
        }
        // The words were explicitly chosen on this screen, so do not ask for a
        // second selection by study status before starting the flashcards.
        FlashcardSessionLauncher.launch(this, store, words, sourceType, sourceName, false);
    }

    /** Một dòng trong danh sách: tiêu đề nhóm (key == null) hoặc một nguồn từ vựng. */
    private static final class Row {
        final String key;
        final String title;
        final String meta;
        final List<Word> words;
        final int icon;
        final int iconBackground;
        final int iconTint;

        private Row(String key, String title, String meta, List<Word> words,
                int icon, int iconBackground, int iconTint) {
            this.key = key;
            this.title = title;
            this.meta = meta;
            this.words = words;
            this.icon = icon;
            this.iconBackground = iconBackground;
            this.iconTint = iconTint;
        }

        static Row header(String title) {
            return new Row(null, title, null, null, 0, 0, 0);
        }

        static Row source(String key, String title, String meta, List<Word> words,
                int icon, int iconBackground, int iconTint) {
            return new Row(key, title, meta, words, icon, iconBackground, iconTint);
        }

        boolean isSource() {
            return key != null;
        }
    }

    private final class SourceAdapter extends BaseAdapter {
        private static final int TYPE_HEADER = 0;
        private static final int TYPE_SOURCE = 1;

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Row getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position).isSource() ? TYPE_SOURCE : TYPE_HEADER;
        }

        @Override
        public boolean areAllItemsEnabled() {
            return false;
        }

        @Override
        public boolean isEnabled(int position) {
            return rows.get(position).isSource();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row row = rows.get(position);
            if (!row.isSource()) {
                TextView header = convertView instanceof TextView
                        ? (TextView) convertView
                        : (TextView) getLayoutInflater().inflate(
                                R.layout.item_source_header, parent, false);
                header.setText(row.title);
                return header;
            }
            ItemSourceChoiceBinding item;
            if (convertView == null) {
                item = ItemSourceChoiceBinding.inflate(getLayoutInflater(), parent, false);
                item.getRoot().setTag(item);
            } else {
                item = (ItemSourceChoiceBinding) convertView.getTag();
            }
            int chosen = VocabularyWordSelection.count(row.words, chosenWords);
            boolean checked = selectedKeys.contains(row.key);
            item.tvSourceTitle.setText(row.title);
            item.tvSourceMeta.setText(getString(R.string.exam_source_row_count, chosen, row.words.size()));
            item.sourceIcon.setImageResource(row.icon);
            item.sourceIcon.setBackgroundResource(row.iconBackground);
            item.sourceIcon.setColorFilter(getColor(row.iconTint));
            item.checkSource.setImageResource(checked
                    ? R.drawable.ic_checkbox_checked
                    : R.drawable.ic_checkbox_unchecked);
            item.getRoot().setBackgroundResource(
                    checked ? R.drawable.bg_source_selected : R.drawable.bg_surface);
            ViewCompat.setStateDescription(item.getRoot(), getString(
                    checked ? R.string.source_state_selected : R.string.source_state_unselected));
            return item.getRoot();
        }
    }
}
