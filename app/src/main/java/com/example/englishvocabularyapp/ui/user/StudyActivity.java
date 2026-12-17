package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityStudyBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StudyActivity extends AppCompatActivity {

    private ActivityStudyBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private final Runnable refreshCounts = this::renderCounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityStudyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.headerBar, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    v.getPaddingLeft(),
                    systemBars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );
            return insets;
        });

        TabNavigation.bind(this, R.id.nav_study);
        setupClicks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderCounts();
        if (store != null) store.data.observe(refreshCounts);
        catalogWatch = CatalogRepository.watch(this, refreshCounts);
    }

    @Override
    protected void onPause() {
        if (catalogWatch != null) {
            catalogWatch.remove();
            catalogWatch = null;
        }
        if (store != null) store.data.remove(refreshCounts);
        super.onPause();
    }

    private void setupClicks() {
        binding.cardTopics.setOnClickListener(v ->
                startActivity(new Intent(this, TopicsActivity.class)));

        binding.cardDecks.setOnClickListener(v ->
                startActivity(VocabularyDecksActivity.intent(this)));

        binding.cardFlashcard.setOnClickListener(v ->
                startActivity(VocabularySourcesActivity.intent(this, false)));

        binding.cardFavorites.setOnClickListener(v ->
                startActivity(new Intent(this, FavoritesActivity.class)));
    }

    private void renderCounts() {
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            return;
        }
        if (store == null) {
            store = new VocabularyStore(this);
        } else {
            store.reload();
        }
        List<VocabularyStore.Word> catalogWords = store.words;
        Set<String> topics = new HashSet<>();
        for (VocabularyStore.Word word : catalogWords) {
            if (!word.topic.isEmpty()) topics.add(word.topic);
        }
        if (!catalogWords.isEmpty()) {
            binding.tvTopicsCount.setVisibility(View.VISIBLE);
            binding.tvTopicsCount.setText(getString(R.string.study_topics_count, topics.size(), catalogWords.size()));
        } else {
            binding.tvTopicsCount.setVisibility(View.GONE);
        }

        int deckCount = store.decks().size();
        binding.tvDecksCount.setVisibility(deckCount > 0 ? View.VISIBLE : View.GONE);
        if (deckCount > 0) {
            binding.tvDecksCount.setText(getString(R.string.study_decks_count, deckCount));
        }

        int favCount = store.savedWords(VocabularyStore.FAVORITES).size();
        binding.tvFavoritesCount.setVisibility(favCount > 0 ? View.VISIBLE : View.GONE);
        if (favCount > 0) {
            binding.tvFavoritesCount.setText(getString(R.string.study_favorites_count, favCount));
        }
    }
}
