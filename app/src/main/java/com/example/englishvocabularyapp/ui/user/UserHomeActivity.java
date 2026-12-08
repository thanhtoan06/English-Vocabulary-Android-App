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

public class UserHomeActivity extends AppCompatActivity {

    private ActivityUserHomeBinding binding;
    private FirebaseManager firebaseManager;
    private int currentGoalMinutes = Constants.DEFAULT_DAILY_GOAL_MINUTES;
    private int todayLearnedMinutes = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityUserHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.userHomeRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    v.getPaddingLeft(),
                    systemBars.top + 16,
                    v.getPaddingRight(),
                    systemBars.bottom + 28
            );
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        binding.ivAvatar.setOnClickListener(v -> openProfile());

        binding.btnNotifications.setOnClickListener(v ->
                Toast.makeText(this, "Thông báo & Cập nhật bộ từ mới (Module của Sang)", Toast.LENGTH_SHORT).show());

        binding.cardTopics.setOnClickListener(v ->
                Toast.makeText(this, "Kho từ vựng mẫu (Module của Toản)", Toast.LENGTH_SHORT).show());

        binding.cardDecks.setOnClickListener(v ->
                Toast.makeText(this, "Bộ từ cá nhân (Module của Toản)", Toast.LENGTH_SHORT).show());

        binding.cardFlashcard.setOnClickListener(v ->
                Toast.makeText(this, "Học Flashcard & Ôn tập SRS (Module của Toản)", Toast.LENGTH_SHORT).show());

        binding.cardPractice.setOnClickListener(v ->
                Toast.makeText(this, "Luyện tập phản xạ 5 dạng bài (Module của Trinh)", Toast.LENGTH_SHORT).show());

        binding.cardLeechWords.setOnClickListener(v ->
                Toast.makeText(this, "Sổ tay từ hay sai (Module của Trinh)", Toast.LENGTH_SHORT).show());

        binding.cardTest.setOnClickListener(v ->
                Toast.makeText(this, "Kiểm tra thử tổng hợp (Module của Sang)", Toast.LENGTH_SHORT).show());

        binding.cardFavorites.setOnClickListener(v ->
                Toast.makeText(this, "Sổ tay yêu thích sẽ được tích hợp ở Bước 5", Toast.LENGTH_SHORT).show());

        binding.cardStats.setOnClickListener(v ->
                Toast.makeText(this, "Thống kê cá nhân & Biểu đồ (Module của Sang)", Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserAndDailyProgress();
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

                    binding.tvUserName.setText(user.getFullName());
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
}
