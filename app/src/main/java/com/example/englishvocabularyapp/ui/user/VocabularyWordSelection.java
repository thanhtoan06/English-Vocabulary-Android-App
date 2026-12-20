package com.example.englishvocabularyapp.ui.user;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckedTextView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Random;
import java.util.function.Consumer;

final class VocabularyWordSelection {
    private VocabularyWordSelection() {}

    static void showWords(androidx.appcompat.app.AppCompatActivity activity, String title,
            List<Word> words, Set<String> initial, int target, Consumer<Set<String>> onApply) {
        Set<String> selected = new LinkedHashSet<>(initial);
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_sang_pick_words, null);
        ListView list = root.findViewById(R.id.sangPickerList);
        TextInputEditText search = root.findViewById(R.id.sangPickerSearch);
        TextView count = root.findViewById(R.id.sangPickerCount);
        View all = root.findViewById(R.id.sangPickerAll);
        TextView randomButton = root.findViewById(R.id.sangPickerRandom);
        randomButton.setVisibility(View.VISIBLE);
        Runnable updateCount = () -> {
            int inDeck = count(words, selected);
            int remaining = target > 0 ? Math.max(0, target - selected.size()) : Integer.MAX_VALUE;
            int available = words.size() - inDeck;
            count.setText(target > 0 ? activity.getString(R.string.sang_target_progress, selected.size(), target)
                    : activity.getString(R.string.sang_source_row_count, inDeck, words.size()));
            all.setEnabled(available > 0 && available <= remaining);
            randomButton.setEnabled(available > 0 && remaining > 0);
            randomButton.setText(target > 0
                    ? activity.getString(R.string.sang_pick_random_count, Math.min(available, remaining))
                    : activity.getString(R.string.sang_pick_random));
        };
        ArrayAdapter<Word> adapter = new ArrayAdapter<Word>(activity, android.R.layout.simple_list_item_multiple_choice,
                new ArrayList<>(words)) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                CheckedTextView row = recycled == null ? (CheckedTextView) LayoutInflater.from(activity)
                        .inflate(android.R.layout.simple_list_item_multiple_choice, parent, false)
                        : (CheckedTextView) recycled;
                Word word = getItem(position);
                if (word != null) {
                    row.setText(word.english + "  ·  " + word.summary());
                    row.setChecked(selected.contains(word.id));
                }
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setEmptyView(root.findViewById(R.id.sangPickerEmpty));
        list.setOnItemClickListener((parent, row, position, id) -> {
            Word word = adapter.getItem(position);
            if (word == null) return;
            if (!selected.remove(word.id)) {
                if (target > 0 && selected.size() >= target) {
                    Toast.makeText(activity, R.string.sang_target_full, Toast.LENGTH_SHORT).show();
                    return;
                }
                selected.add(word.id);
            }
            ((CheckedTextView) row).setChecked(selected.contains(word.id));
            updateCount.run();
        });
        all.setOnClickListener(view -> {
            for (Word word : words) selected.add(word.id);
            adapter.notifyDataSetChanged();
            updateCount.run();
        });
        root.findViewById(R.id.sangPickerClear).setOnClickListener(view -> {
            for (Word word : words) selected.remove(word.id);
            adapter.notifyDataSetChanged();
            updateCount.run();
        });
        randomButton.setOnClickListener(view -> {
            java.util.function.IntConsumer addRandom = amount -> {
                List<Word> picked = WordSelectionSampler.pick(words, word -> word.id,
                        selected, amount, new Random());
                for (Word word : picked) selected.add(word.id);
                adapter.notifyDataSetChanged();
                updateCount.run();
            };
            if (target > 0) {
                addRandom.accept(target - selected.size());
                return;
            }
            int remaining = words.size() - count(words, selected);
            List<Integer> quantities = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (int quantity : new int[]{5, 10, 20, 30, 40}) {
                if (quantity >= remaining) break;
                quantities.add(quantity);
                labels.add(activity.getString(R.string.total_words, quantity));
            }
            quantities.add(remaining);
            labels.add(activity.getString(R.string.sang_pick_random_remaining, remaining));
            new MaterialAlertDialogBuilder(activity).setTitle(R.string.sang_pick_random)
                    .setItems(labels.toArray(new String[0]), (dialog, index) -> addRandom.accept(quantities.get(index)))
                    .setNegativeButton(R.string.catalog_cancel, null).show();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                String query = LearningCatalog.searchKey(text.toString());
                List<Word> found = new ArrayList<>();
                for (Word word : words) {
                    if (LearningCatalog.searchKey(word.english + " " + word.summary()).contains(query)) found.add(word);
                }
                adapter.setNotifyOnChange(false);
                adapter.clear();
                adapter.addAll(found);
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        updateCount.run();
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity).setTitle(title).setView(root)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.sang_source_done, (shown, which) -> onApply.accept(selected))
                .create();
        dialog.setOnShowListener(shown -> {
            root.setFocusableInTouchMode(true);
            root.requestFocus();
            if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        });
        dialog.show();
    }

    static int count(List<Word> words, Set<String> selected) {
        int count = 0;
        for (Word word : words) if (selected.contains(word.id)) count++;
        return count;
    }
}
