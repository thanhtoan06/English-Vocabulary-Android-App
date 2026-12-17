package com.example.englishvocabularyapp.ui.admin;

import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.databinding.DialogCatalogEditorBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

final class CatalogEditor {
    private final AdminHomeActivity activity;
    private final LearningCatalog catalog;
    private final List<String> topicIds;
    private final DialogCatalogEditorBinding form;
    private final boolean word;
    private final String id;

    CatalogEditor(AdminHomeActivity activity, LearningCatalog catalog, List<String> topicIds,
                  boolean word, String id) {
        this.activity = activity;
        this.catalog = catalog;
        this.topicIds = topicIds;
        this.word = word;
        this.id = id;
        form = DialogCatalogEditorBinding.inflate(activity.getLayoutInflater());
    }

    void show(String selectedTopic) {
        int title;
        if (word) {
            title = id == null ? R.string.catalog_add_word : R.string.catalog_edit_word;
            form.catalogIntro.setText(id == null
                    ? R.string.catalog_add_word_hint : R.string.catalog_edit_word_hint);
            bindWord(selectedTopic);
        } else {
            title = id == null ? R.string.catalog_add_topic : R.string.catalog_edit_topic;
            form.catalogIntro.setText(id == null
                    ? R.string.catalog_add_topic_hint : R.string.catalog_edit_topic_hint);
            form.catalogIntroIcon.setImageResource(R.drawable.ic_folder);
            form.catalogSectionTitle.setVisibility(View.GONE);
            form.catalogExamplesTitle.setVisibility(View.GONE);
            form.topicNameBox.setVisibility(View.VISIBLE);
            form.wordFields.setVisibility(View.GONE);
            if (id != null) {
                form.topicName.setText(catalog.topics.get(id));
            }
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setView(form.getRoot())
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_save, null);
        if (id != null) {
            builder.setNeutralButton(R.string.catalog_delete, null);
        }
        AlertDialog dialog = builder.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save(dialog));
        if (id != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> confirmDelete(dialog));
        }
    }

    private void bindWord(String selectedTopic) {
        List<String> names = new ArrayList<>();
        for (String key : topicIds) {
            names.add(catalog.topics.get(key));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        form.topicSelector.setAdapter(adapter);
        Entry original = catalog.words.get(id);
        if (original != null) {
            selectedTopic = original.topicId;
            form.word.setText(original.word);
            form.ipa.setText(original.ipa);
            form.part.setText(original.partOfSpeech);
            form.meaning.setText(original.meaning);
            form.exampleEn.setText(original.exampleEn);
            form.exampleVi.setText(original.exampleVi);
        }
        form.topicSelector.setSelection(Math.max(0, topicIds.indexOf(selectedTopic)));
    }

    private static String value(EditText field) {
        return field.getText().toString().trim();
    }

    private void save(AlertDialog dialog) {
        LearningCatalog next = catalog.copy();
        String topic = null;
        try {
            if (word) {
                topic = topicIds.get(form.topicSelector.getSelectedItemPosition());
                next.putWord(id, new Entry(topic, value(form.word), value(form.meaning),
                        value(form.ipa), value(form.part), value(form.exampleEn), value(form.exampleVi)));
            } else {
                next.putTopic(id, value(form.topicName));
            }
        } catch (IllegalArgumentException e) {
            Toast.makeText(activity, e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        activity.save(next, dialog, topic);
    }

    private void confirmDelete(AlertDialog editor) {
        LearningCatalog next = catalog.copy();
        String message;
        if (word) {
            message = "Xóa từ “" + catalog.words.get(id).word + "” khỏi kho mẫu?";
            next.deleteWord(id);
        } else {
            next.deleteTopic(id);
            int count = catalog.words.size() - next.words.size();
            message = "Xóa chủ đề “" + catalog.topics.get(id) + "”"
                    + (count == 0 ? "" : " và toàn bộ " + count + " từ trong chủ đề")
                    + "? Thao tác này không thể hoàn tác.";
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(word ? "Xóa từ vựng" : "Xóa chủ đề")
                .setMessage(message)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, (dialog, which) -> activity.save(next, editor, null))
                .show();
    }
}
