package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.StudyStatus;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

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
        launch(context, store, words, VocabularyStore.SOURCE_MIXED, "");
    }

    static void launch(Context context, VocabularyStore store, List<Word> words,
            String sourceType, String sourceName) {
        if (context == null || store == null || words == null || words.isEmpty()) {
            return;
        }
        String safeType = sourceType == null ? VocabularyStore.SOURCE_MIXED : sourceType;
        String safeName = sourceName == null ? "" : sourceName;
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
            startFlashcard(context, store, words, safeType, safeName);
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

        LayoutInflater inflater = LayoutInflater.from(context);
        View root = inflater.inflate(R.layout.dialog_flashcard_filter, null);
        android.widget.LinearLayout container = root.findViewById(R.id.optionsContainer);

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setView(root)
                .create();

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
                dialog.dismiss();
                startFlashcard(context, store, option.words, safeType, safeName);
            });
            container.addView(row);
        }

        root.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int horizontalMargin = Math.round(20 * context.getResources().getDisplayMetrics().density);
                int width = context.getResources().getDisplayMetrics().widthPixels - horizontalMargin * 2;
                dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }

    private static void startFlashcard(Context context, VocabularyStore store, List<Word> selection,
            String sourceType, String sourceName) {
        if (selection.isEmpty()) return;
        store.startSession(new ArrayList<>(selection), 0, sourceType, sourceName);
        context.startActivity(new Intent(context, FlashcardActivity.class));
    }
}
