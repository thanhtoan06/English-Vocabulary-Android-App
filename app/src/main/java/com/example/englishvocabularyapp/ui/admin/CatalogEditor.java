package com.example.englishvocabularyapp.ui.admin;

import android.app.Activity;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.databinding.DialogCatalogEditorBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

final class CatalogEditor {
    interface SaveHandler {
        void save(LearningCatalog next, AlertDialog dialog, String topic);
    }

    private final Activity activity;
    private final LearningCatalog catalog;
    private final DialogCatalogEditorBinding form;
    private final String id;
    private final SaveHandler saveHandler;

    CatalogEditor(AdminHomeActivity activity, LearningCatalog catalog, String id) {
        this(activity, catalog, id, activity::save);
    }

    CatalogEditor(Activity activity, LearningCatalog catalog, String id, SaveHandler saveHandler) {
        this.activity = activity;
        this.catalog = catalog;
        this.id = id;
        this.saveHandler = saveHandler;
        form = DialogCatalogEditorBinding.inflate(activity.getLayoutInflater());
    }

    void show() {
        form.catalogIntro.setText(id == null
                ? R.string.catalog_add_topic_hint : R.string.catalog_edit_topic_hint);
        if (id != null) {
            form.topicName.setText(catalog.topics.get(id));
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(id == null ? R.string.catalog_add_topic : R.string.catalog_edit_topic)
                .setView(form.getRoot())
                .create();
        form.catalogCancel.setOnClickListener(v -> dialog.dismiss());
        form.catalogSave.setOnClickListener(v -> save(dialog));
        form.catalogDelete.setVisibility(id == null ? View.GONE : View.VISIBLE);
        if (id != null) {
            form.catalogDelete.setOnClickListener(v -> confirmDelete(dialog));
        }
        dialog.show();
    }

    private void save(AlertDialog dialog) {
        LearningCatalog next = catalog.copy();
        String topicId;
        try {
            topicId = next.putTopic(id, form.topicName.getText().toString().trim());
        } catch (IllegalArgumentException e) {
            Toast.makeText(activity, e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        saveHandler.save(next, dialog, id == null ? topicId : null);
    }

    private void confirmDelete(AlertDialog editor) {
        LearningCatalog next = catalog.copy();
        next.deleteTopic(id);
        int count = catalog.words.size() - next.words.size();
        String message = "Xóa chủ đề “" + catalog.topics.get(id) + "”"
                + (count == 0 ? "" : " và toàn bộ " + count + " từ trong chủ đề")
                + "? Thao tác này không thể hoàn tác.";
        new MaterialAlertDialogBuilder(activity)
                .setTitle("Xóa chủ đề")
                .setMessage(message)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete,
                        (dialog, which) -> saveHandler.save(next, editor, null))
                .show();
    }
}
