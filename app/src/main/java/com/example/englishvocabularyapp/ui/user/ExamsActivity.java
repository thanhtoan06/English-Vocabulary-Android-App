package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityExamsBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import org.json.JSONArray;
import org.json.JSONObject;

public class ExamsActivity extends AppCompatActivity {

    private ActivityExamsBinding binding;
    private String uid;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) {
            finish();
            return;
        }
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        binding = ActivityExamsBinding.inflate(getLayoutInflater());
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

        TabNavigation.bind(this, R.id.nav_exam);
        binding.cardStartExam.setOnClickListener(v ->
                startActivity(VocabularyExamActivity.intent(this, false)));
        binding.cardExamHistory.setOnClickListener(v ->
                startActivity(new Intent(this, ExamHistoryActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (uid == null || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        updateExamStats();
        LearningData data = LearningData.get(this);
        if (data != null) data.observe(refreshStats);
        StreakManager.syncAndCheckCelebration(this);
    }

    @Override
    protected void onPause() {
        LearningData data = LearningData.get(this);
        if (data != null) data.remove(refreshStats);
        super.onPause();
    }

    private final Runnable refreshStats = this::updateExamStats;

    private void updateExamStats() {
        JSONArray history = ExamHistory.load(this, uid);
        int total = history.length();
        binding.tvExamCount.setText(String.valueOf(total));
        if (total == 0) {
            binding.tvExamLatest.setText(R.string.placeholder_value);
            binding.tvExamBest.setText(R.string.placeholder_value);
            return;
        }
        int passed = 0;
        int valid = 0;
        int sum = 0;
        for (int i = 0; i < total; i++) {
            JSONObject record = history.optJSONObject(i);
            if (record == null) continue;
            int percent = extractPercent(record);
            if (percent >= 0) {
                sum += percent;
                valid++;
                int threshold = record.optInt("threshold", 80);
                boolean isPassed = record.optBoolean("passed", percent >= threshold);
                if (isPassed) passed++;
            }
        }
        binding.tvExamLatest.setText(valid > 0 ? (passed * 100 / valid) + "%" : "—");
        binding.tvExamBest.setText(valid > 0 ? (sum / valid) + "%" : "—");
    }

    private static int extractPercent(JSONObject record) {
        if (record.has("percent")) {
            int p = record.optInt("percent", -1);
            if (p >= 0 && p <= 100) return p;
        }
        String score = record.optString("score", "");
        int pctIdx = score.lastIndexOf('%');
        if (pctIdx > 0) {
            int start = pctIdx - 1;
            while (start >= 0 && Character.isDigit(score.charAt(start))) start--;
            String num = score.substring(start + 1, pctIdx);
            if (!num.isEmpty()) {
                try {
                    return Integer.parseInt(num);
                } catch (NumberFormatException ignored) {}
            }
        }
        return -1;
    }
}
