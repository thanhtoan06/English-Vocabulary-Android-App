package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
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
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.firebase.firestore.ListenerRegistration;
import org.json.JSONArray;

import java.util.Locale;
import java.util.List;

public class UserHomeActivity extends AppCompatActivity {

    private ActivityUserHomeBinding binding;
    private FirebaseManager firebaseManager;
    private VocabularyStore vocabularyStore;
    private VocabularyStore.Word featuredWord;
    private WordSpeaker speaker;
    private int currentGoalMinutes = Constants.DEFAULT_DAILY_GOAL_MINUTES;
    private long studiedMillis;
    private boolean goalMetToday;
    private boolean todayProgressLoaded;
    private boolean todayProgressError;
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
                startActivity(new Intent(this, SangNotificationsActivity.class)));
        binding.cardStreak.setOnClickListener(v -> startActivity(new Intent(this, StreakActivity.class)));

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

        binding.tvSeeAllStudy.setOnClickListener(v -> openRecentDeck());
        binding.tvSeeLearningStats.setOnClickListener(v ->
                startActivity(new Intent(this, SangProgressActivity.class)));

        binding.cardContinueLearning.setOnClickListener(v -> {
            if (vocabularyStore == null || vocabularyStore.lastWords().isEmpty()) {
                TabNavigation.open(this, StudyActivity.class);
            } else {
                startActivity(new Intent(this, FlashcardActivity.class));
            }
        });

        binding.cardWordOfTheDay.setOnClickListener(v ->
                startActivity(DailyVocabularyActivity.intent(this)));
        binding.btnWotdSpeak.setOnClickListener(v -> {
            if (featuredWord != null) {
                if (speaker == null) speaker = new WordSpeaker(this);
                speaker.speak(featuredWord.english, false);
            }
        });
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
        StreakManager.syncAndCheckCelebration(this, this::updateNotificationBadge);
        if (vocabularyStore != null) vocabularyStore.data.observe(refreshLearning);
        catalogWatch = CatalogRepository.watch(this, () -> {
            refreshDailyVocabulary();
            syncNotifications();
        });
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

    @Override
    protected void onDestroy() {
        if (speaker != null) speaker.close();
        super.onDestroy();
    }

    private void refreshDailyVocabulary() {
        if (firebaseManager.getCurrentUid() == null) {
            return;
        }
        if (vocabularyStore == null) {
            vocabularyStore = new VocabularyStore(this);
        } else {
            vocabularyStore.reload();
        }
        binding.tvStatMastered.setText(String.valueOf(vocabularyStore.reviewed(true).size()));
        binding.tvStatTodayWords.setText(String.valueOf(vocabularyStore.reviewed(false).size()));
        updateTodayAccuracy();
        List<VocabularyStore.Word> dueWords = vocabularyStore.dueWords();
        int overdueCount = 0;
        for (VocabularyStore.Word word : dueWords) {
            if (vocabularyStore.overdueDays(word) > 0) overdueCount++;
        }
        binding.tvDueCountBadge.setText(dueWords.isEmpty()
                ? getString(R.string.home_due_empty_short)
                : getString(R.string.due_word_count, dueWords.size()));
        if (overdueCount > 0) {
            binding.tvDueOverdueBadge.setVisibility(View.VISIBLE);
            binding.tvDueOverdueBadge.setText(getString(R.string.home_due_overdue_chip, overdueCount));
        } else {
            binding.tvDueOverdueBadge.setVisibility(View.GONE);
        }
        binding.tvDueCta.setText(dueWords.isEmpty() ? R.string.review_view_schedule : R.string.review_now);
        List<VocabularyStore.Word> recent = vocabularyStore.lastWords();
        if (!recent.isEmpty()) {
            int index = Math.min(vocabularyStore.lastIndex(), recent.size() - 1);
            int rated = vocabularyStore.sessionRatings(recent).size();
            int percent = rated * 100 / recent.size();
            VocabularyStore.Word currentWord = recent.get(index);
            binding.tvRecentDeckTitle.setText(resolveRecentTitle(recent));
            binding.tvRecentDeckPercent.setText(percent + "%");
            binding.tvRecentDeckProgress.setText(getString(
                    R.string.continue_learning_progress,
                    currentWord.english, index + 1, recent.size()));
            binding.progressRecentDeck.setVisibility(View.VISIBLE);
            binding.progressRecentDeck.setProgressCompat(percent, true);
        } else {
            binding.tvRecentDeckTitle.setText("Chưa có bộ từ đang học");
            binding.tvRecentDeckPercent.setText("");
            binding.tvRecentDeckProgress.setText("Chọn một bộ từ để bắt đầu học");
            binding.progressRecentDeck.setProgress(0);
            binding.progressRecentDeck.setVisibility(View.GONE);
        }
        int day = vocabularyStore.dayIndex();
        List<VocabularyStore.Word> words = vocabularyStore.dailyWords(day);
        featuredWord = words.isEmpty() ? null : words.get(0);
        binding.btnWotdSpeak.setVisibility(featuredWord == null ? View.GONE : View.VISIBLE);
        if (featuredWord != null && !featuredWord.topic.isEmpty()) {
            binding.tvWotdTopic.setVisibility(View.VISIBLE);
            binding.tvWotdTopic.setText(featuredWord.topic);
        } else {
            binding.tvWotdTopic.setVisibility(View.GONE);
        }
        binding.tvWotdWord.setText(featuredWord == null ? "Từ vựng hằng ngày" : featuredWord.english);
        binding.tvWotdPhonetic.setText(featuredWord == null || featuredWord.ipa.isEmpty()
                ? "" : "/" + featuredWord.ipa + "/");
        binding.tvWotdMeaning.setText(featuredWord == null ? "Chưa có từ vựng." : featuredWord.summary());
        binding.tvWotdExample.setText(words.isEmpty() ? ""
                : "Ngày " + (day + 1) + " · " + getString(R.string.home_wotd_view_all, words.size()) + " →");
        updateFavoriteButton();
        syncNotifications();
    }

    private void updateFavoriteButton() {
        binding.btnWotdFavorite.setEnabled(featuredWord != null);
        boolean saved = featuredWord != null
                && vocabularyStore.isSaved(VocabularyStore.FAVORITES, featuredWord);
        binding.btnWotdFavorite.setIconResource(saved ? R.drawable.ic_star : R.drawable.ic_star_outline);
        binding.btnWotdFavorite.setText(saved ? R.string.word_detail_saved_short : R.string.word_detail_save_short);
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
        goalMetToday = false;
        todayProgressLoaded = false;
        todayProgressError = false;
        renderGoalProgress();
        progress = DailyLearning.observe(now, (day, error) -> {
            if (day == null || error != null) {
                todayProgressLoaded = true;
                todayProgressError = true;
                renderGoalProgress();
                return;
            }
            todayProgressLoaded = true;
            todayProgressError = false;
            studiedMillis = day.studiedMillis;
            goalMetToday = day.goalMet;
            renderGoalProgress();
        });
        binding.getRoot().postDelayed(nextDay, StudyClock.untilMidnight(now));
    }

    private void updateTodayAccuracy() {
        String uid = firebaseManager.getCurrentUid();
        if (uid == null || vocabularyStore == null) return;
        JSONArray exams = SangExamActivity.history(this, uid);
        LearningStatistics.Accuracy accuracy = LearningStatistics.accuracy(
                exams, vocabularyStore.data.list(LearningData.PRACTICE),
                StudyClock.date(System.currentTimeMillis()));
        long total = accuracy.totalQuestions();
        if (total == 0) {
            binding.tvStatAccuracy.setText(R.string.placeholder_percent);
            return;
        }
        int percent = (int) Math.round(accuracy.correctQuestions() * 100.0 / total);
        binding.tvStatAccuracy.setText(percent + "%");
    }

    private void renderGoalProgress() {
        if (!todayProgressLoaded || todayProgressError) {
            binding.progressGoal.setProgressCompat(0, false);
            binding.tvGoalPercent.setText(R.string.placeholder_percent);
            binding.tvGoalMinutes.setText("— / " + currentGoalMinutes + " phút");
            binding.tvGoalStatus.setText(todayProgressError
                    ? "Không tải được tiến độ hôm nay. Kiểm tra kết nối."
                    : "Đang tải tiến độ hôm nay…");
            resetGoalStatusStyle();
            renderStreakChip();
            return;
        }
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
            long remainingMinutes = seconds / 60;
            long remainingSeconds = seconds % 60;
            String remainingText;
            if (remainingMinutes == 0) {
                remainingText = remainingSeconds + " giây";
            } else if (remainingSeconds == 0) {
                remainingText = remainingMinutes + " phút";
            } else {
                remainingText = remainingMinutes + " phút " + remainingSeconds + " giây";
            }
            String status = "Còn " + remainingText + " để đạt mục tiêu";
            if (goalMetToday) {
                status = "Còn " + remainingText + " · Đã giữ chuỗi hôm nay";
            }
            binding.tvGoalStatus.setText(status);
            resetGoalStatusStyle();
        } else {
            binding.tvGoalStatus.setText("Chưa bắt đầu");
            resetGoalStatusStyle();
        }
        renderStreakChip();
    }

    private void renderStreakChip() {
        long goal = currentGoalMinutes * 60000L;
        boolean earnedToday = goalMetToday || studiedMillis >= goal;
        int dpStroke = Math.round((earnedToday ? 1.5f : 1f) * getResources().getDisplayMetrics().density);
        if (earnedToday) {
            binding.cardStreak.setCardBackgroundColor(0x38FF9800);
            binding.cardStreak.setStrokeColor(0xB3FFC554);
            binding.cardStreak.setStrokeWidth(dpStroke);
            binding.ivStreakFire.clearColorFilter();
            binding.ivStreakFire.setAlpha(1f);
            binding.tvStreak.setTextColor(getColor(R.color.white));
        } else {
            binding.cardStreak.setCardBackgroundColor(getColor(R.color.header_chip_background));
            binding.cardStreak.setStrokeColor(getColor(R.color.header_chip_stroke));
            binding.cardStreak.setStrokeWidth(dpStroke);
            binding.ivStreakFire.setColorFilter(0xFFB8C4E0);
            binding.ivStreakFire.setAlpha(0.85f);
            binding.tvStreak.setTextColor(0xFFD0DAF5);
        }
    }

    private void syncNotifications() {
        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            binding.tvNotificationBadge.setVisibility(View.GONE);
            return;
        }
        NotificationInbox.trackCatalog(this, uid);
        if (vocabularyStore != null) {
            NotificationInbox.syncDaily(this, uid, vocabularyStore);
        }
        updateNotificationBadge();
    }

    private void updateNotificationBadge() {
        String uid = firebaseManager.getCurrentUid();
        int unread = NotificationInbox.unreadCount(this, uid);
        if (unread > 0) {
            binding.tvNotificationBadge.setVisibility(View.VISIBLE);
            binding.tvNotificationBadge.setText(unread > 99 ? "99+" : String.valueOf(unread));
        } else {
            binding.tvNotificationBadge.setVisibility(View.GONE);
        }
    }

    private void resetGoalStatusStyle() {
        binding.tvGoalStatus.setTextColor(getColor(R.color.text_secondary));
        binding.tvGoalStatus.setTypeface(null, Typeface.NORMAL);
        binding.tvGoalStatus.setBackgroundResource(android.R.color.transparent);
        binding.tvGoalStatus.setPadding(0, 0, 0, 0);
    }

    private String resolveRecentTitle(List<VocabularyStore.Word> recent) {
        String sourceType = vocabularyStore.lastSourceType();
        String sourceName = vocabularyStore.lastSourceName();
        if (VocabularyStore.SOURCE_DECK.equals(sourceType) && !sourceName.isEmpty()) {
            return sourceName;
        }
        if (VocabularyStore.SOURCE_TOPIC.equals(sourceType) && !sourceName.isEmpty()) {
            return sourceName;
        }
        if (VocabularyStore.SOURCE_FAVORITES.equals(sourceType)) {
            return getString(R.string.vocabulary_source_favorites);
        }
        if (VocabularyStore.SOURCE_DAILY.equals(sourceType)) {
            return getString(R.string.vocabulary_source_daily);
        }
        if (VocabularyStore.SOURCE_LIBRARY.equals(sourceType)) {
            return getString(R.string.vocabulary_source_library);
        }
        String sharedTopic = findSharedTopic(recent);
        if (!sharedTopic.isEmpty()) {
            return sharedTopic;
        }
        return getString(R.string.continue_learning);
    }

    private String findSharedTopic(List<VocabularyStore.Word> recent) {
        String shared = "";
        for (VocabularyStore.Word word : recent) {
            if (word.topic == null || word.topic.isEmpty()) return "";
            if (shared.isEmpty()) {
                shared = word.topic;
            } else if (!shared.equals(word.topic)) {
                return "";
            }
        }
        return shared;
    }

    private void openRecentDeck() {
        if (vocabularyStore == null) {
            TabNavigation.open(this, StudyActivity.class);
            return;
        }
        List<VocabularyStore.Word> recent = vocabularyStore.lastWords();
        if (recent.isEmpty()) {
            TabNavigation.open(this, StudyActivity.class);
            return;
        }
        String sourceType = vocabularyStore.lastSourceType();
        String sourceName = vocabularyStore.lastSourceName();
        if (VocabularyStore.SOURCE_DECK.equals(sourceType)
                && !sourceName.isEmpty()
                && vocabularyStore.decks().contains(sourceName)) {
            startActivity(VocabularyDeckActivity.intent(this, sourceName));
            return;
        }
        if (VocabularyStore.SOURCE_TOPIC.equals(sourceType) && !sourceName.isEmpty()) {
            startActivity(TopicsActivity.intentForTopic(this, sourceName));
            return;
        }
        if (VocabularyStore.SOURCE_FAVORITES.equals(sourceType)) {
            startActivity(new Intent(this, FavoritesActivity.class));
            return;
        }
        if (VocabularyStore.SOURCE_DAILY.equals(sourceType)) {
            startActivity(DailyVocabularyActivity.intent(this));
            return;
        }
        String sharedTopic = findSharedTopic(recent);
        if (!sharedTopic.isEmpty()) {
            startActivity(TopicsActivity.intentForTopic(this, sharedTopic));
            return;
        }
        int index = Math.min(vocabularyStore.lastIndex(), recent.size() - 1);
        VocabularyStore.Word currentWord = recent.get(index);
        if (currentWord.topic != null && !currentWord.topic.isEmpty()) {
            startActivity(TopicsActivity.intentForTopic(this, currentWord.topic));
            return;
        }
        TabNavigation.open(this, StudyActivity.class);
    }

    private void openProfile() {
        TabNavigation.open(this, ProfileActivity.class);
    }
}
