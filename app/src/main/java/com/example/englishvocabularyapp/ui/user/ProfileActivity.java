package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.graphics.Bitmap;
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
import com.example.englishvocabularyapp.databinding.ActivityProfileBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private ActivityProfileBinding binding;
    private FirebaseManager firebaseManager;
    private int currentDailyGoal = Constants.DEFAULT_DAILY_GOAL_MINUTES;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityProfileBinding.inflate(getLayoutInflater());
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

        ViewCompat.setOnApplyWindowInsetsListener(binding.profileRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, 0);
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        TabNavigation.bind(this, R.id.nav_profile);
        binding.menuEditAccount.setOnClickListener(v ->
                startActivity(new Intent(this, EditProfileActivity.class)));
        binding.menuDailyGoal.setOnClickListener(v -> {
            Intent intent = new Intent(this, DailyGoalActivity.class);
            intent.putExtra(DailyGoalActivity.EXTRA_CURRENT_GOAL, currentDailyGoal);
            startActivity(intent);
        });
        binding.menuNotificationSettings.setOnClickListener(v ->
                startActivity(SangNotificationsActivity.settingsIntent(this)));
        binding.menuWidgetSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SangWidgetSettingsActivity.class)));
        binding.menuAppInfo.setOnClickListener(v -> showAppInfoDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadProfile();
        StreakManager.syncAndCheckCelebration(this);
    }

    private void loadProfile() {
        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            finish();
            return;
        }

        binding.progressBar.setVisibility(View.VISIBLE);
        firebaseManager.getUsersRef().document(uid).get()
                .addOnSuccessListener(doc -> {
                    binding.progressBar.setVisibility(View.GONE);
                    if (!doc.exists()) {
                        return;
                    }
                    User user = doc.toObject(User.class);
                    if (user == null) {
                        return;
                    }

                    binding.tvProfileName.setText(user.getFullName());
                    binding.tvProfileUsername.setText("@" + user.getUsername());
                    binding.tvProfileEmail.setText(user.getEmail());
                    binding.tvCurrentStreak.setText(user.getCurrentStreak() + " ngày");
                    binding.tvLongestStreak.setText(user.getLongestStreak() + " ngày");

                    if (user.getCreatedAt() > 0) {
                        String joinedDate = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                                .format(new Date(user.getCreatedAt()));
                        binding.rowJoinedDate.setVisibility(View.VISIBLE);
                        binding.tvJoinedDate.setText("Ngày tham gia: " + joinedDate);
                    } else {
                        binding.rowJoinedDate.setVisibility(View.GONE);
                    }

                    Bitmap bitmap = ImageUtils.base64ToBitmap(user.getAvatarBase64());
                    if (bitmap != null) {
                        binding.ivProfileAvatar.setImageBitmap(bitmap);
                    } else {
                        binding.ivProfileAvatar.setImageResource(R.drawable.ic_default_avatar);
                    }

                    int goal = user.getDailyGoalMinutes();
                    currentDailyGoal = (goal == 5 || goal == 15 || goal == 30)
                            ? goal
                            : Constants.DEFAULT_DAILY_GOAL_MINUTES;
                    binding.tvDailyGoalValue.setText(currentDailyGoal + " phút / ngày");
                })
                .addOnFailureListener(e -> {
                    binding.progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Không thể tải hồ sơ: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showAppInfoDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.app_name)
                .setMessage("Phiên bản: 1.0\n\nHọc từ vựng tiếng Anh bằng thẻ ghi nhớ và ôn tập theo lịch.")
                .setPositiveButton("Đóng", null)
                .show();
    }
}
