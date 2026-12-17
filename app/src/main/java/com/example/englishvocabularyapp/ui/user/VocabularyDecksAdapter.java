package com.example.englishvocabularyapp.ui.user;

import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.function.Consumer;

final class VocabularyDecksAdapter extends ArrayAdapter<String> {
    private final VocabularyDecksActivity activity;
    private final VocabularyStore store;
    private final int folderCount;
    private final Consumer<String> openFolder;
    private final Consumer<String> openDeck;
    private final Consumer<String> editDeck;
    private final Runnable refresh;

    VocabularyDecksAdapter(VocabularyDecksActivity activity, VocabularyStore store, String folder,
            String query, Consumer<String> openFolder, Consumer<String> openDeck,
            Consumer<String> editDeck, Runnable refresh) {
        super(activity, R.layout.item_catalog, new ArrayList<>());
        this.activity = activity;
        this.store = store;
        this.openFolder = openFolder;
        this.openDeck = openDeck;
        this.editDeck = editDeck;
        this.refresh = refresh;
        String key = LearningCatalog.searchKey(query == null ? "" : query);
        if (folder.isEmpty()) {
            for (String folderName : store.folders.names()) {
                if (key.isEmpty() || LearningCatalog.searchKey(folderName).contains(key)) {
                    add(folderName);
                }
            }
        }
        folderCount = getCount();
        for (String deckName : store.folders.decks(folder)) {
            if (key.isEmpty() || LearningCatalog.searchKey(deckName).contains(key)) {
                add(deckName);
            }
        }
    }

    @NonNull
    @Override
    public View getView(int position, View recycled, @NonNull ViewGroup parent) {
        View row = recycled != null ? recycled
                : activity.getLayoutInflater().inflate(R.layout.item_catalog, parent, false);
        TextView title = row.findViewById(R.id.title);
        TextView detail = row.findViewById(R.id.detail);
        ImageView icon = row.findViewById(R.id.icon);
        View edit = row.findViewById(R.id.edit);
        boolean isFolder = position < folderCount;
        String name = getItem(position);
        View remove = row.findViewById(R.id.delete);
        remove.setVisibility(View.VISIBLE);
        remove.setContentDescription(activity.getString(R.string.catalog_delete) + " " + name);
        remove.setOnClickListener(view -> confirmDelete(name, isFolder));
        title.setText(name);
        icon.setImageResource(isFolder ? R.drawable.ic_folder : R.drawable.ic_flashcard);
        detail.setText(isFolder
                ? activity.getString(R.string.total_decks, store.folders.decks(name).size())
                : activity.getString(R.string.total_words, store.deckSize(name)));
        edit.setContentDescription(activity.getString(R.string.catalog_edit) + " " + name);
        edit.setOnClickListener(view -> {
            if (isFolder) activity.editFolder(name);
            else editDeck.accept(name);
        });
        row.setOnClickListener(view -> {
            if (isFolder) openFolder.accept(name);
            else openDeck.accept(name);
        });
        return row;
    }

    private void confirmDelete(String name, boolean isFolder) {
        String message = isFolder
                ? activity.getString(R.string.vocabulary_folder_delete_message, name)
                : activity.getString(R.string.vocabulary_deck_delete_message, name);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(isFolder ? R.string.remove_folder : R.string.vocabulary_deck_delete_title)
                .setMessage(message)
                .setPositiveButton(R.string.catalog_delete, (dialog, which) -> {
                    if (isFolder) store.folders.save(name, null);
                    else store.deleteDeck(name);
                    refresh.run();
                })
                .setNegativeButton(R.string.catalog_cancel, null)
                .show();
    }
}
