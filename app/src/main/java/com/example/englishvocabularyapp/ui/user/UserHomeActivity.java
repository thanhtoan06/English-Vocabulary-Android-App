package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityUserHomeBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;

import com.google.firebase.firestore.ListenerRegistration;

import java.util.Locale;
import java.util.List;

public class UserHomeActivity extends AppCompatActivity {

    private ActivityUserHomeBinding binding;
    private FirebaseManager firebaseManager;
    private VocabularyStore vocabularyStore;
    private VocabularyStore.Word featuredWord;
    private int currentGoalMinutes = Constants.DEFAULT_DAILY_GOAL_MINUTES;
    private long studiedMillis;
    private ListenerRegistration profile;
    private ListenerRegistration progress;
    private final Runnable nextDay = () -> {
        refreshDailyVocabulary();
        observeToday();
    };
    private ListenerRegistration catalogWatch;
    private final Runnable refreshLearning = this::refreshDailyVocabulary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityUserHomeBinding.inflate(getLayoutInflater());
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

        firebaseManager = FirebaseManager.getInstance();

        TabNavigation.bind(this, R.id.nav_home);
        setupFeatureClicks();
    }

    private void setupFeatureClicks() {
        binding.ivAvatar.setOnClickListener(v -> openProfile());

        binding.btnNotifications.setOnClickListener(v ->
                Toast.makeText(this, R.string.feature_unavailable, Toast.LENGTH_SHORT).show());

        binding.cardDailyGoal.setOnClickListener(v ->
                startActivity(new Intent(this, DailyGoalActivity.class)
                        .putExtra(DailyGoalActivity.EXTRA_CURRENT_GOAL, currentGoalMinutes)));

        binding.cardDueReview.setOnClickListener(v ->
                startActivity(VocabularyReviewActivity.intent(this, VocabularyReviewActivity.MODE_DUE)));

        binding.cardStatMastered.setOnClickListener(v ->
                startActivity(VocabularyReviewActivity.intent(this, VocabularyReviewActivity.MODE_MASTERED)));
        binding.cardStatToday.setOnClickListener(v ->
                startActivity(VocabularyReviewActivity.intent(
                        this, VocabularyReviewActivity.MODE_REVIEWED_TODAY)));

        binding.cardStatAccuracy.setOnClickListener(v ->
                TabNavigation.open(this, PracticeActivity.class));

        binding.tvSeeAllStudy.setOnClickListener(v ->
                TabNavigation.open(this, StudyActivity.class));

        binding.cardContinueLearning.setOnClickListener(v ->
                startActivity(new Intent(this, FlashcardActivity.class)));

        binding.cardWordOfTheDay.setOnClickListener(v ->
                startActivity(DailyVocabularyActivity.intent(this)));
        binding.btnWotdFavorite.setOnClickListener(v -> {
            if (featuredWord != null) {
                boolean saved = vocabularyStore.isSaved(VocabularyStore.FAVORITES, featuredWord);
                vocabularyStore.setSaved(VocabularyStore.FAVORITES, featuredWord, !saved);
                updateFavoriteButton();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding.cardDailyGoal.setEnabled(false);
        loadUserAndDailyProgress();
        refreshDailyVocabulary();
        if (vocabularyStore != null) vocabularyStore.data.observe(refreshLearning);
        catalogWatch = CatalogRepository.watch(this, this::refreshDailyVocabulary);
    }

    @Override
    protected void onPause() {
        binding.getRoot().removeCallbacks(nextDay);
        if (profile != null) profile.remove();
        if (progress != null) progress.remove();
        if (catalogWatch != null) catalogWatch.remove();
        if (vocabularyStore != null) vocabularyStore.data.remove(refreshLearning);
        super.onPause();
    }

    private void refreshDailyVocabulary() {
        if (firebaseManager.getCurrentUid() == null) {
            return;
        }
        vocabularyStore = new VocabularyStore(this);
        binding.tvStatMastered.setText(String.valueOf(vocabularyStore.reviewed(true).size()));
        binding.tvStatTodayWords.setText(String.valueOf(vocabularyStore.reviewed(false).size()));
        binding.tvDueCountBadge.setText(getString(R.string.due_word_count, vocabularyStore.dueWords().size()));
        List<VocabularyStore.Word> recent = vocabularyStore.lastWords();
        if (!recent.isEmpty()) {
            int index = Math.min(vocabularyStore.lastIndex(), recent.size() - 1);
            VocabularyStore.Word currentWord = recent.get(index);
            binding.tvRecentDeckTitle.setText(currentWord.topic);
            binding.tvRecentDeckProgress.setText(getString(
                    R.string.continue_learning_progress,
                    currentWord.english, index + 1, recent.size()));
            binding.progressRecentDeck.setProgressCompat((index + 1) * 100 / recent.size(), true);
        } else {
            binding.tvRecentDeckTitle.setText("Chưa có bộ từ đang học");
            binding.tvRecentDeckProgress.setText("Chọn một bộ từ để bắt đầu học");
            binding.progressRecentDeck.setProgress(0);
        }
        int day = vocabularyStore.dayIndex();
        List<VocabularyStore.Word> words = vocabularyStore.dailyWords(day);
        featuredWord = words.isEmpty() ? null : words.get(0);
        binding.tvWotdWord.setText(featuredWord == null ? "Từ vựng hằng ngày" : featuredWord.english);
        binding.tvWotdPhonetic.setText(featuredWord == null || featuredWord.ipa.isEmpty()
                ? "" : "/" + featuredWord.ipa + "/");
        binding.tvWotdMeaning.setText(featuredWord == null ? "Chưa có từ vựng." : featuredWord.summary());
        binding.tvWotdExample.setText(words.isEmpty() ? ""
                : "Ngày " + (day + 1) + " · Xem " + words.size() + " từ");
        updateFavoriteButton();
    }

    private void updateFavoriteButton() {
        binding.btnWotdFavorite.setEnabled(featuredWord != null);
        boolean saved = featuredWord != null
                && vocabularyStore.isSaved(VocabularyStore.FAVORITES, featuredWord);
        binding.btnWotdFavorite.setIconResource(saved ? R.drawable.ic_star : R.drawable.ic_star_outline);
        binding.btnWotdFavorite.setText(saved ? "Bỏ lưu" : "Lưu từ");
    }

    private void loadUserAndDailyProgress() {
        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        profile = firebaseManager.getUsersRef().document(uid)
                .addSnapshotListener((doc, error) -> {
                    if (!uid.equals(firebaseManager.getCurrentUid())) return;
                    if (error != null) {
                        Toast.makeText(this, "Không thể tải thông tin người dùng.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (doc == null || !doc.exists()) return;
                    User user = doc.toObject(User.class);
                    if (user == null) {
                        return;
                    }

                    binding.tvHeaderSubtitle.setText("Xin chào,");
                    binding.tvHeaderTitle.setText(user.getFullName() != null ? user.getFullName() : "Người học");
                    binding.tvStreak.setText(String.valueOf(user.getCurrentStreak()));

                    Bitmap avatarBitmap = ImageUtils.base64ToBitmap(user.getAvatarBase64());
                    if (avatarBitmap != null) {
                        binding.ivAvatar.setImageBitmap(avatarBitmap);
                    } else {
                        binding.ivAvatar.setImageResource(R.drawable.ic_default_avatar);
                    }

                    binding.cardDailyGoal.setEnabled(true);
                    int goal = user.getDailyGoalMinutes();
                    currentGoalMinutes = (goal == 5 || goal == 15 || goal == 30)
                            ? goal
                            : Constants.DEFAULT_DAILY_GOAL_MINUTES;
                    renderGoalProgress();
                });
        observeToday();
    }

    private void observeToday() {
        if (progress != null) progress.remove();
        if (firebaseManager.getCurrentUid() == null) return;
        long now = System.currentTimeMillis();
        studiedMillis = 0;
        renderGoalProgress();
        progress = DailyLearning.observe(now, (day, error) -> {
            if (day == null || error != null) return;
            studiedMillis = day.studiedMillis;
            renderGoalProgress();
        });
        binding.getRoot().postDelayed(nextDay, StudyClock.untilMidnight(now));
    }

    private void renderGoalProgress() {
        long goal = currentGoalMinutes * 60000L;
        int percent = (int) Math.min(100L, studiedMillis * 100 / goal);
        binding.progressGoal.setProgressCompat(percent, true);
        binding.tvGoalPercent.setText(percent + "%");
        long goalProgressMillis = Math.min(studiedMillis, goal);
        binding.tvGoalMinutes.setText(String.format(Locale.getDefault(), "%d:%02d / %d phút",
                goalProgressMillis / 60000, goalProgressMillis / 1000 % 60, currentGoalMinutes));
        if (studiedMillis >= goal) {
            binding.tvGoalStatus.setText(R.string.daily_goal_completed);
            binding.tvGoalStatus.setTextColor(getColor(R.color.secondary));
            binding.tvGoalStatus.setTypeface(null, Typeface.BOLD);
            binding.tvGoalStatus.setBackgroundResource(R.drawable.bg_mint);
            int horizontalPadding = getResources().getDimensionPixelSize(
                    R.dimen.goal_status_padding_horizontal);
            int verticalPadding = getResources().getDimensionPixelSize(
                    R.dimen.goal_status_padding_vertical);
            binding.tvGoalStatus.setPaddingRelative(
                    horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);
        } else if (studiedMillis > 0) {
            long seconds = (goal - studiedMillis + 999) / 1000;
            binding.tvGoalStatus.setText(seconds < 60 ? "Còn " + seconds + " giây để đạt mục tiêu"
                    : "Còn " + (seconds + 59) / 60 + " phút để đạt mục tiêu");
            resetGoalStatusStyle();
        } else {
            binding.tvGoalStatus.setText("Chưa bắt đầu");
            resetGoalStatusStyle();
        }
    }

    private void resetGoalStatusStyle() {
        binding.tvGoalStatus.setTextColor(getColor(R.color.text_secondary));
        binding.tvGoalStatus.setTypeface(null, Typeface.NORMAL);
        binding.tvGoalStatus.setBackgroundResource(android.R.color.transparent);
        binding.tvGoalStatus.setPadding(0, 0, 0, 0);
    }

    private void openProfile() {
        TabNavigation.open(this, ProfileActivity.class);
    }
}
