package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.StudyStatus;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.englishvocabularyapp.catalog.WordContent;

import java.util.ArrayList;
import java.util.List;

final class FlashcardSessionLauncher {

    private static final class Option {
        final String title;
        final String subtitle;
        final int pillBackground;
        final int pillTextColor;
        final List<Word> words;

        Option(String title, String subtitle, int pillBackground, int pillTextColor, List<Word> words) {
            this.title = title;
            this.subtitle = subtitle;
            this.pillBackground = pillBackground;
            this.pillTextColor = pillTextColor;
            this.words = words;
        }
    }

    private FlashcardSessionLauncher() {
    }

    static void launch(Context context, VocabularyStore store, List<Word> words) {
        if (context == null || store == null || words == null || words.isEmpty()) {
            return;
        }
        List<Word> notStudied = new ArrayList<>();
        List<Word> learning = new ArrayList<>();
        List<Word> mastered = new ArrayList<>();
        List<Word> unmastered = new ArrayList<>();

        for (Word word : words) {
            StudyStatus status = store.studyStatus(word);
            if (status == StudyStatus.NOT_STUDIED) {
                notStudied.add(word);
                unmastered.add(word);
            } else if (status == StudyStatus.LEARNING) {
                learning.add(word);
                unmastered.add(word);
            } else {
                mastered.add(word);
            }
        }

        int distinctGroups = (notStudied.isEmpty() ? 0 : 1)
                + (learning.isEmpty() ? 0 : 1)
                + (mastered.isEmpty() ? 0 : 1);
        if (distinctGroups <= 1) {
            startFlashcard(context, store, words);
            return;
        }

        List<Option> options = new ArrayList<>();
        if (!unmastered.isEmpty() && !mastered.isEmpty()) {
            options.add(new Option(
                    context.getString(R.string.flashcard_filter_unmastered_title),
                    context.getString(R.string.flashcard_filter_unmastered_desc),
                    R.drawable.bg_pill_primary,
                    R.color.primary,
                    unmastered));
        }
        if (!notStudied.isEmpty()) {
            options.add(new Option(
                    context.getString(R.string.flashcard_filter_new_title),
                    null,
                    R.drawable.bg_word_status_new,
                    R.color.text_secondary,
                    notStudied));
        }
        if (!learning.isEmpty()) {
            options.add(new Option(
                    context.getString(R.string.flashcard_filter_learning_title),
                    null,
                    R.drawable.bg_word_status_learning,
                    R.color.warning,
                    learning));
        }
        if (!mastered.isEmpty()) {
            options.add(new Option(
                    context.getString(R.string.flashcard_filter_mastered_title),
                    null,
                    R.drawable.bg_word_status_mastered,
                    R.color.secondary,
                    mastered));
        }
        options.add(new Option(
                context.getString(R.string.flashcard_filter_all_title),
                null,
                R.drawable.bg_pill_primary,
                R.color.primary,
                words));

        BottomSheetDialog sheet = new BottomSheetDialog(context);
        LayoutInflater inflater = LayoutInflater.from(context);
        View root = inflater.inflate(R.layout.dialog_flashcard_filter, null);
        android.widget.LinearLayout container = root.findViewById(R.id.optionsContainer);

        for (Option option : options) {
            View row = inflater.inflate(R.layout.item_flashcard_filter, container, false);
            TextView title = row.findViewById(R.id.optionTitle);
            TextView subtitle = row.findViewById(R.id.optionSubtitle);
            TextView count = row.findViewById(R.id.optionCount);

            title.setText(option.title);
            if (option.subtitle != null && !option.subtitle.isEmpty()) {
                subtitle.setVisibility(View.VISIBLE);
                subtitle.setText(option.subtitle);
            } else {
                subtitle.setVisibility(View.GONE);
            }
            count.setText(context.getString(R.string.flashcard_filter_count, option.words.size()));
            count.setBackgroundResource(option.pillBackground);
            count.setTextColor(context.getColor(option.pillTextColor));

            row.setOnClickListener(v -> {
                sheet.dismiss();
                startFlashcard(context, store, option.words);
            });
            container.addView(row);
        }

        root.findViewById(R.id.btnCancel).setOnClickListener(v -> sheet.dismiss());
        sheet.setContentView(root);
        if (sheet.getWindow() != null) {
            View bottomSheet = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            }
        }
        sheet.show();
    }

    private static void startFlashcard(Context context, VocabularyStore store, List<Word> selection) {
        if (selection.isEmpty()) return;
        List<Word> snapshot = new ArrayList<>(selection);
        List<Integer> limits = new ArrayList<>();
        if (snapshot.size() > 10) limits.add(10);
        if (snapshot.size() > 20) limits.add(20);
        limits.add(snapshot.size());
        String[] labels = new String[limits.size()];
        for (int i = 0; i < limits.size(); i++) {
            labels[i] = i == limits.size() - 1
                    ? context.getString(R.string.flashcard_session_all, limits.get(i))
                    : context.getString(R.string.flashcard_filter_count, limits.get(i));
        }
        showSessionSize(context, store, snapshot, limits, labels, limits.size() - 1);
    }

    private static void showSessionSize(Context context, VocabularyStore store, List<Word> words,
            List<Integer> limits, String[] labels, int selected) {
        int[] choice = {selected};
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.flashcard_session_size)
                .setSingleChoiceItems(labels, selected, (dialog, which) -> choice[0] = which)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.flashcard_session_preview, (dialog, which) -> {
                    List<Word> session = FlashcardSessionSelection.first(words, limits.get(choice[0]));
                    List<String> rows = new ArrayList<>();
                    for (int i = 0; i < session.size(); i++) {
                        Word word = session.get(i);
                        rows.add((i + 1) + ". " + word.english + "\n" + WordContent.meanings(word.meaning));
                    }
                    ListView list = new ListView(context);
                    list.setLayoutParams(new ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            (int) (context.getResources().getDisplayMetrics().heightPixels * 0.45f)));
                    list.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_list_item_1, rows));
                    new MaterialAlertDialogBuilder(context)
                            .setTitle(context.getString(R.string.flashcard_session_preview_count, session.size()))
                            .setView(list)
                            .setNegativeButton(R.string.flashcard_session_change_size,
                                    (preview, button) -> showSessionSize(context, store, words,
                                            limits, labels, choice[0]))
                            .setNeutralButton(R.string.catalog_cancel, null)
                            .setPositiveButton(R.string.vocabulary_start, (preview, button) -> {
                                store.startSession(session, 0);
                                context.startActivity(new Intent(context, FlashcardActivity.class));
                            }).show();
                }).show();
    }
}
