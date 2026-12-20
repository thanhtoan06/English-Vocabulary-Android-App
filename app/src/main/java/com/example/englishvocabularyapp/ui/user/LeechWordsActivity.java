package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityLeechWordsBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

/** Phần III (Trinh): Sổ tay từ hay sai (Leech Words). */
public class LeechWordsActivity extends AppCompatActivity {
    private ActivityLeechWordsBinding binding;
    private VocabularyStore store;
    private LeechStore leech;
    private WordSpeaker speaker;
    private ListenerRegistration catalogWatch;
    private ArrayAdapter<LeechStore.Entry> adapter;
    private List<LeechStore.Entry> entries = new ArrayList<>();
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        leech = new LeechStore(store);
        speaker = new WordSpeaker(this);
        binding = ActivityLeechWordsBinding.inflate(getLayoutInflater());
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
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnReview.setOnClickListener(view -> startReview());
        binding.btnExamLeech.setOnClickListener(view -> startExam());

        adapter = new ArrayAdapter<LeechStore.Entry>(this, R.layout.item_leech_word) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView != null ? convertView
                        : LeechWordsActivity.this.getLayoutInflater()
                                .inflate(R.layout.item_leech_word, parent, false);
                LeechStore.Entry entry = getItem(position);
                Word word = entry.word;
                ((TextView) row.findViewById(R.id.tvWord)).setText(
                        WordContent.wordLabel(word.english, word.partOfSpeech));
                ((TextView) row.findViewById(R.id.tvMeaning)).setText(word.summary());
                ((TextView) row.findViewById(R.id.tvCount)).setText(
                        getString(R.string.leech_wrong_count, (int) entry.wrongCount));
                ((ImageButton) row.findViewById(R.id.btnSpeak))
                        .setOnClickListener(view -> speaker.speak(word.english, false));
                ((ImageButton) row.findViewById(R.id.btnRemove)).setOnClickListener(view -> {
                    leech.remove(word);
                    render();
                });
                row.setOnClickListener(view ->
                        startActivity(VocabularyWordDetailActivity.intent(
                                LeechWordsActivity.this, word.id)));
                return row;
            }
        };
        binding.listLeech.setAdapter(adapter);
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

    @Override
    protected void onDestroy() {
        if (speaker != null) speaker.close();
        super.onDestroy();
    }

    private void render() {
        entries = leech.entries();
        long totalWrong = 0;
        for (LeechStore.Entry entry : entries) totalWrong += entry.wrongCount;
        boolean empty = entries.isEmpty();
        binding.tvSummary.setText(getString(R.string.leech_summary, entries.size(), (int) totalWrong));
        binding.tvSummary.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.btnReview.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.btnExamLeech.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.listLeech.setVisibility(empty ? View.GONE : View.VISIBLE);
        adapter.clear();
        adapter.addAll(entries);
        adapter.notifyDataSetChanged();
    }

    /** Nạp toàn bộ từ hay sai sang màn Luyện tập để làm phiên ôn tập khắc phục riêng. */
    private void startReview() {
        List<Word> words = new ArrayList<>();
        for (LeechStore.Entry entry : entries) words.add(entry.word);
        if (words.isEmpty()) return;
        store.setPracticeWords(words);
        startActivity(PracticeModesActivity.forSelectedVocabulary(this));
    }

    /** Chuyển thẳng toàn bộ từ hay sai sang màn Kiểm tra với danh sách đã chọn sẵn. */
    private void startExam() {
        ArrayList<String> ids = new ArrayList<>();
        for (LeechStore.Entry entry : entries) ids.add(entry.word.id);
        if (ids.isEmpty()) return;
        startActivity(SangExamActivity.intentWithWords(this, ids));
    }
}
