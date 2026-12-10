package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityUserHomeBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.List;

public class UserHomeActivity extends AppCompatActivity {

    private ActivityUserHomeBinding binding;
    private FirebaseManager firebaseManager;
    private VocabularyStore vocabularyStore;
    private VocabularyStore.Word featuredWord;
    private int currentGoalMinutes = Constants.DEFAULT_DAILY_GOAL_MINUTES;
    private int todayLearnedMinutes = 0;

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
                    systemBars.top + 14,
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        setupBottomNavigation();
        setupFeatureClicks();
    }

    private void setupBottomNavigation() {
        binding.bottomNav.setSelectedItemId(R.id.nav_home);
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                return true;
            } else if (itemId == R.id.nav_study) {
                startActivityNoAnimation(StudyActivity.class);
                return false;
            } else if (itemId == R.id.nav_practice) {
                startActivityNoAnimation(PracticeActivity.class);
                return false;
            } else if (itemId == R.id.nav_profile) {
                openProfile();
                return false;
            }
            return false;
        });
    }

    private void setupFeatureClicks() {
        binding.ivAvatar.setOnClickListener(v -> openProfile());

        binding.btnNotifications.setOnClickListener(v ->
                Toast.makeText(this, "Thông báo & Cập nhật bộ từ mới (Module của Sang)", Toast.LENGTH_SHORT).show());

        binding.cardDailyGoal.setOnClickListener(v ->
                startActivity(new Intent(this, DailyGoalActivity.class)));

        binding.cardDueReview.setOnClickListener(v ->
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.DUE)));

        binding.cardStatMastered.setOnClickListener(v ->
                Toast.makeText(this, "Chi tiết từ vựng đã thuộc (Sẽ gắn dữ liệu sau)", Toast.LENGTH_SHORT).show());

        binding.cardStatToday.setOnClickListener(v ->
                Toast.makeText(this, "Chi tiết từ đã học hôm nay (Sẽ gắn dữ liệu sau)", Toast.LENGTH_SHORT).show());

        binding.cardStatAccuracy.setOnClickListener(v ->
                startActivityNoAnimation(PracticeActivity.class));

        binding.tvSeeAllStudy.setOnClickListener(v ->
                startActivityNoAnimation(StudyActivity.class));

        binding.cardContinueLearning.setOnClickListener(v ->
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.RECENT)));

        binding.cardWordOfTheDay.setOnClickListener(v ->
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.DAILY)));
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
        if (binding.bottomNav.getSelectedItemId() != R.id.nav_home) {
            binding.bottomNav.setSelectedItemId(R.id.nav_home);
        }
        loadUserAndDailyProgress();
        refreshDailyVocabulary();
    }

    private void refreshDailyVocabulary() {
        if (firebaseManager.getCurrentUid() == null) {
            return;
        }
        vocabularyStore = new VocabularyStore(this);
        binding.tvDueCountBadge.setText(vocabularyStore.dueWords().size() + " từ đến hạn hôm nay");
        List<VocabularyStore.Word> recent = vocabularyStore.lastWords();
        if (!recent.isEmpty()) {
            int index = Math.min(vocabularyStore.lastIndex(), recent.size() - 1);
            binding.tvRecentDeckTitle.setText(recent.get(index).english);
            binding.tvRecentDeckProgress.setText("Thẻ " + (index + 1) + " / " + recent.size());
            binding.progressRecentDeck.setProgress((index + 1) * 100 / recent.size());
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
        binding.tvWotdMeaning.setText(featuredWord == null ? "Chưa đọc được CSV." : featuredWord.meaning);
        binding.tvWotdExample.setText(words.isEmpty() ? ""
                : "Ngày " + (day + 1) + " · Xem " + words.size() + " từ");
        updateFavoriteButton();
    }

    private void updateFavoriteButton() {
        binding.btnWotdFavorite.setEnabled(featuredWord != null);
        boolean saved = featuredWord != null
                && vocabularyStore.isSaved(VocabularyStore.FAVORITES, featuredWord);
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

        firebaseManager.getUsersRef().document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        return;
                    }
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

                    int goal = user.getDailyGoalMinutes();
                    currentGoalMinutes = (goal == 5 || goal == 15 || goal == 30)
                            ? goal
                            : Constants.DEFAULT_DAILY_GOAL_MINUTES;
                    renderGoalProgress();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Không thể tải thông tin người dùng: " + e.getMessage(), Toast.LENGTH_SHORT).show());

        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String statsDocId = uid + "_" + todayKey;

        firebaseManager.getFirestore()
                .collection(Constants.COLLECTION_DAILY_STATS)
                .document(statsDocId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists() && doc.contains("minutesLearned")) {
                        Long minutes = doc.getLong("minutesLearned");
                        todayLearnedMinutes = minutes != null ? minutes.intValue() : 0;
                    } else {
                        todayLearnedMinutes = 0;
                    }
                    renderGoalProgress();
                });
    }

    private void renderGoalProgress() {
        int percent = currentGoalMinutes > 0
                ? Math.min(100, Math.round((todayLearnedMinutes * 100f) / currentGoalMinutes))
                : 0;
        binding.progressGoal.setProgress(percent, true);
        binding.tvGoalPercent.setText(percent + "%");
        binding.tvGoalMinutes.setText(todayLearnedMinutes + " / " + currentGoalMinutes + " phút");

        if (todayLearnedMinutes >= currentGoalMinutes) {
            binding.tvGoalStatus.setText("Tuyệt vời! Bạn đã hoàn thành mục tiêu hôm nay");
        } else if (todayLearnedMinutes > 0) {
            int remaining = currentGoalMinutes - todayLearnedMinutes;
            binding.tvGoalStatus.setText("Còn " + remaining + " phút nữa để đạt mục tiêu!");
        } else {
            binding.tvGoalStatus.setText("Hãy bắt đầu học từ vựng hôm nay!");
        }
    }

    private void openProfile() {
        startActivity(new Intent(this, ProfileActivity.class));
    }

    private void startActivityNoAnimation(Class<?> target) {
        Intent intent = new Intent(this, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
    }
}
