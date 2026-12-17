package com.example.englishvocabularyapp.ui.user;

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
import com.example.englishvocabularyapp.databinding.ActivityDailyGoalBinding;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class DailyGoalActivity extends AppCompatActivity {

    public static final String EXTRA_CURRENT_GOAL = "extra_current_goal";

    private ActivityDailyGoalBinding binding;
    private FirebaseManager firebaseManager;
    private int currentGoal = Constants.DEFAULT_DAILY_GOAL_MINUTES;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityDailyGoalBinding.inflate(getLayoutInflater());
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

        ViewCompat.setOnApplyWindowInsetsListener(binding.dailyGoalRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        int extraGoal = getIntent().getIntExtra(EXTRA_CURRENT_GOAL, Constants.DEFAULT_DAILY_GOAL_MINUTES);
        currentGoal = (extraGoal == 5 || extraGoal == 15 || extraGoal == 30)
                ? extraGoal
                : Constants.DEFAULT_DAILY_GOAL_MINUTES;

        renderCurrentGoal();
        String uid = firebaseManager.getCurrentUid();
        if (uid != null) {
            binding.btnSaveGoal.setEnabled(false);
            for (int i = 0; i < binding.rgDailyGoal.getChildCount(); i++) {
                binding.rgDailyGoal.getChildAt(i).setEnabled(false);
            }
            firebaseManager.getUsersRef().document(uid).get().addOnCompleteListener(task -> {
                if (isFinishing() || isDestroyed()) return;
                if (task.isSuccessful() && task.getResult().exists()) {
                    Long value = task.getResult().getLong(Constants.FIELD_DAILY_GOAL_MINUTES);
                    if (value != null && (value == 5 || value == 15 || value == 30)) {
                        currentGoal = value.intValue();
                    }
                    if (savedInstanceState == null) renderCurrentGoal();
                    binding.btnSaveGoal.setEnabled(true);
                    for (int i = 0; i < binding.rgDailyGoal.getChildCount(); i++) {
                        binding.rgDailyGoal.getChildAt(i).setEnabled(true);
                    }
                } else {
                    Toast.makeText(this, "Không tải được mục tiêu hiện tại", Toast.LENGTH_LONG).show();
                    binding.btnSaveGoal.setEnabled(true);
                    for (int i = 0; i < binding.rgDailyGoal.getChildCount(); i++) {
                        binding.rgDailyGoal.getChildAt(i).setEnabled(true);
                    }
                }
            });
        }

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSaveGoal.setOnClickListener(v -> saveGoal());
    }

    private void renderCurrentGoal() {
        binding.tvCurrentGoal.setText(currentGoal + " phút / ngày");
        if (currentGoal == 5) {
            binding.rgDailyGoal.check(R.id.rbGoal5);
        } else if (currentGoal == 30) {
            binding.rgDailyGoal.check(R.id.rbGoal30);
        } else {
            binding.rgDailyGoal.check(R.id.rbGoal15);
        }
    }

    private void saveGoal() {
        int checkedId = binding.rgDailyGoal.getCheckedRadioButtonId();
        int selectedGoal = Constants.DEFAULT_DAILY_GOAL_MINUTES;
        if (checkedId == R.id.rbGoal5) {
            selectedGoal = 5;
        } else if (checkedId == R.id.rbGoal30) {
            selectedGoal = 30;
        }

        if (selectedGoal == currentGoal) {
            Toast.makeText(this, "Mục tiêu học tập không có thay đổi", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            Toast.makeText(this, "Phiên đăng nhập không hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        int finalGoal = selectedGoal;
        firebaseManager.getUsersRef().document(uid)
                .update(Constants.FIELD_DAILY_GOAL_MINUTES, finalGoal)
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    Toast.makeText(this, "Đã cập nhật mục tiêu " + finalGoal + " phút/ngày!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Cập nhật mục tiêu thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSaveGoal.setText(loading ? "" : getString(R.string.btn_save_changes));
        binding.btnSaveGoal.setEnabled(!loading);
        binding.btnBack.setEnabled(!loading);
    }
}
