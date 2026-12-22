package com.example.englishvocabularyapp.ui.user;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.StudyStatus;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

final class VocabularyWordSelection {
    private VocabularyWordSelection() {}

    static void showWords(androidx.appcompat.app.AppCompatActivity activity, String title,
            List<Word> words, Set<String> initial, int target, VocabularyStore store,
            Consumer<Set<String>> onApply) {
        Set<String> selected = new LinkedHashSet<>(initial);
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_learning_pick_words, null);
        TextView titleView = root.findViewById(R.id.sectionPickerTitle);
        titleView.setText(title);
        ListView list = root.findViewById(R.id.sectionPickerList);
        TextInputEditText search = root.findViewById(R.id.sectionPickerSearch);
        TextView count = root.findViewById(R.id.sectionPickerCount);
        View all = root.findViewById(R.id.sectionPickerAll);
        MaterialButton randomButton = root.findViewById(R.id.sectionPickerRandom);
        MaterialButton notStudiedButton = root.findViewById(R.id.sectionPickerNotStudied);
        MaterialButton learningButton = root.findViewById(R.id.sectionPickerLearning);
        MaterialButton masteredButton = root.findViewById(R.id.sectionPickerMastered);
        View cancelButton = root.findViewById(R.id.sectionPickerCancel);
        View doneButton = root.findViewById(R.id.sectionPickerDone);
        randomButton.setVisibility(View.VISIBLE);

        Runnable updateCount = () -> {
            int inDeck = count(words, selected);
            int remaining = target > 0 ? Math.max(0, target - selected.size()) : Integer.MAX_VALUE;
            int available = words.size() - inDeck;
            count.setText(target > 0
                    ? activity.getString(R.string.exam_word_selection_count, selected.size(), target)
                    : activity.getString(R.string.exam_word_selection_count, inDeck, words.size()));
            boolean isFull = target > 0 && selected.size() >= target;
            count.setBackgroundResource(isFull
                    ? R.drawable.bg_word_widget_ipa_pill : R.drawable.bg_word_widget_icon_blue);
            count.setTextColor(activity.getColor(isFull ? R.color.secondary : R.color.header_background));
            all.setEnabled(available > 0 && available <= remaining);
            all.setAlpha(all.isEnabled() ? 1f : 0.45f);
            randomButton.setEnabled(available > 0 && remaining > 0);
            randomButton.setAlpha(randomButton.isEnabled() ? 1f : 0.45f);
            randomButton.setText(target > 0
                    ? activity.getString(R.string.exam_word_selection_random_count,
                    Math.min(available, remaining))
                    : activity.getString(R.string.exam_word_selection_random));
            MaterialButton[] statusButtons = {notStudiedButton, learningButton, masteredButton};
            StudyStatus[] statuses = {StudyStatus.NOT_STUDIED, StudyStatus.LEARNING, StudyStatus.MASTERED};
            for (int i = 0; i < statuses.length; i++) {
                int statusAvailable = 0;
                for (Word word : words) {
                    if (store.studyStatus(word) == statuses[i] && !selected.contains(word.id)) statusAvailable++;
                }
                boolean canSelect = statusAvailable > 0 && statusAvailable <= remaining;
                statusButtons[i].setEnabled(canSelect);
                statusButtons[i].setAlpha(canSelect ? 1f : 0.45f);
            }
        };

        ArrayAdapter<Word> adapter = new ArrayAdapter<Word>(activity,
                R.layout.item_learning_picker_word, new ArrayList<>(words)) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                View row = recycled == null ? LayoutInflater.from(activity)
                        .inflate(R.layout.item_learning_picker_word, parent, false) : recycled;
                Word word = getItem(position);
                if (word != null) {
                    boolean isChecked = selected.contains(word.id);
                    TextView wordText = row.findViewById(R.id.sectionPickerWord);
                    TextView meaningText = row.findViewById(R.id.sectionPickerMeaning);
                    android.widget.ImageView checkBox = row.findViewById(R.id.sectionPickerCheck);
                    View rowRoot = row.findViewById(R.id.sectionPickerRowRoot);
                    wordText.setText(word.english);
                    meaningText.setText(word.summary());
                    checkBox.setImageResource(isChecked
                            ? R.drawable.ic_checkbox_checked
                            : R.drawable.ic_checkbox_unchecked);
                    rowRoot.setBackgroundResource(isChecked
                            ? R.drawable.bg_learning_picker_row_selected
                            : R.drawable.bg_learning_picker_row);
                }
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setEmptyView(root.findViewById(R.id.sectionPickerEmpty));
        Runnable refreshList = () -> {
            String query = LearningCatalog.searchKey(search.getText() == null
                    ? "" : search.getText().toString());
            List<Word> found = new ArrayList<>();
            for (Word word : words) {
                if (!LearningCatalog.searchKey(word.english + " " + word.summary()).contains(query)) continue;
                found.add(word);
            }
            adapter.clear();
            adapter.addAll(found);
            adapter.notifyDataSetChanged();
            updateCount.run();
        };
        list.setOnItemClickListener((parent, row, position, id) -> {
            Word word = adapter.getItem(position);
            if (word == null) return;
            if (!selected.remove(word.id)) {
                if (target > 0 && selected.size() >= target) {
                    Toast.makeText(activity, R.string.exam_target_full, Toast.LENGTH_SHORT).show();
                    return;
                }
                selected.add(word.id);
            }
            boolean isChecked = selected.contains(word.id);
            android.widget.ImageView checkBox = row.findViewById(R.id.sectionPickerCheck);
            View rowRoot = row.findViewById(R.id.sectionPickerRowRoot);
            if (checkBox != null) checkBox.setImageResource(isChecked
                    ? R.drawable.ic_checkbox_checked
                    : R.drawable.ic_checkbox_unchecked);
            if (rowRoot != null) {
                rowRoot.setBackgroundResource(isChecked
                        ? R.drawable.bg_learning_picker_row_selected
                        : R.drawable.bg_learning_picker_row);
            }
            updateCount.run();
        });

        all.setOnClickListener(view -> {
            for (Word word : words) selected.add(word.id);
            adapter.notifyDataSetChanged();
            updateCount.run();
        });
        root.findViewById(R.id.sectionPickerClear).setOnClickListener(view -> {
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
            labels.add(activity.getString(R.string.exam_pick_random_remaining, remaining));
            AppListDialog.show(activity, activity.getString(R.string.exam_pick_random),
                    labels.toArray(new String[0]), index -> addRandom.accept(quantities.get(index)));
        });
        MaterialButton[] statusButtons = {notStudiedButton, learningButton, masteredButton};
        StudyStatus[] statuses = {StudyStatus.NOT_STUDIED, StudyStatus.LEARNING, StudyStatus.MASTERED};
        for (int i = 0; i < statuses.length; i++) {
            StudyStatus status = statuses[i];
            statusButtons[i].setOnClickListener(view -> {
                for (Word word : words) {
                    if (store.studyStatus(word) == status) selected.add(word.id);
                }
                adapter.notifyDataSetChanged();
                updateCount.run();
            });
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                refreshList.run();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        refreshList.run();

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(root)
                .create();
        cancelButton.setOnClickListener(view -> dialog.dismiss());
        doneButton.setOnClickListener(view -> {
            dialog.dismiss();
            onApply.accept(selected);
        });
        dialog.setOnShowListener(shown -> {
            root.setFocusableInTouchMode(true);
            root.requestFocus();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
                int horizontalMargin = Math.round(18 * activity.getResources().getDisplayMetrics().density);
                int width = activity.getResources().getDisplayMetrics().widthPixels - horizontalMargin * 2;
                dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }

    static int count(List<Word> words, Set<String> selected) {
        int count = 0;
        for (Word word : words) if (selected.contains(word.id)) count++;
        return count;
    }
}
