package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityPracticeBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class PracticeActivity extends AppCompatActivity {

    private ActivityPracticeBinding binding;
    private VocabularyStore store;
    private final Runnable dataChanged = this::updateLeechBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityPracticeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        UserHeaderAvatar.bind(this);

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

        if (FirebaseManager.getInstance().getCurrentUid() != null) {
            store = new VocabularyStore(this);
        }
        binding.tvPracticeSource.setText(R.string.practice_selected_hint);
        TabNavigation.bind(this, R.id.nav_practice);
        setupClicks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store != null) {
            store.data.observe(dataChanged);
            updateLeechBadge();
        }
    }

    @Override
    protected void onPause() {
        if (store != null) store.data.remove(dataChanged);
        super.onPause();
    }

    private void updateLeechBadge() {
        if (store == null) return;
        int count = new LeechStore(store).count();
        if (count > 0) {
            binding.tvLeechBadge.setText(getString(R.string.leech_badge, count));
            binding.tvLeechBadge.setBackgroundResource(R.drawable.bg_pill_error);
            binding.tvLeechBadge.setTextColor(ContextCompat.getColor(this, R.color.error));
        } else {
            binding.tvLeechBadge.setText(getString(R.string.leech_badge, 0));
            binding.tvLeechBadge.setBackgroundResource(R.drawable.bg_word_status_new);
            binding.tvLeechBadge.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void setupClicks() {
        binding.cardPractice.setOnClickListener(v ->
                startActivity(PracticeModesActivity.intent(this)));

        binding.cardLeechWords.setOnClickListener(v ->
                startActivity(new Intent(this, LeechWordsActivity.class)));

        binding.cardTest.setOnClickListener(v ->
                startActivity(SangExamActivity.practiceIntent(this)));

        binding.cardStats.setOnClickListener(v ->
                startActivity(new Intent(this, SangProgressActivity.class)));

        View history = findViewById(R.id.cardReviewHistory);
        ((ImageView) history.findViewById(R.id.sangActionIcon)).setImageResource(R.drawable.ic_calendar);
        ((TextView) history.findViewById(R.id.sangActionTitle)).setText(R.string.review_history_title);
        ((TextView) history.findViewById(R.id.sangActionDetail)).setText(R.string.practice_review_history_description);
        history.setOnClickListener(v ->
                startActivity(VocabularyReviewActivity.intent(this, VocabularyReviewActivity.MODE_HISTORY)));
    }

}
