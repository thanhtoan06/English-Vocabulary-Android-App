package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import android.widget.LinearLayout;
import androidx.activity.OnBackPressedCallback;
import com.example.englishvocabularyapp.R;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.DateFormat;
import java.util.Date;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class SangExamHistoryActivity extends SangActivity {
    private JSONArray history;
    private int selected = -1;
    private String uid;
    private LearningData data;
    private final Runnable refresh = () -> {
        if (selected < 0 && uid != null) {
            history = SangExamActivity.history(this, uid);
            showHistory();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        data = LearningData.get(this);
        history = SangExamActivity.history(this, uid);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (selected >= 0) showHistory(); else finish();
            }
        });
        int saved = state == null ? -1 : state.getInt("record", -1);
        JSONObject record = history.optJSONObject(saved);
        if (record == null) showHistory(); else showRecord(saved, record);
    }

    @Override protected void onResume() {
        super.onResume();
        if (data != null) data.observe(refresh);
    }

    @Override protected void onPause() {
        if (data != null) data.remove(refresh);
        super.onPause();
    }

    private void showHistory() {
        selected = -1;
        screen("Lịch sử thi thử");
        if (history.length() == 0) {
            LinearLayout empty = section("Chưa có bài thi");
            text(empty, "Kết quả và đáp án sẽ xuất hiện ở đây sau khi bạn nộp bài.");
            button(empty, getString(R.string.mock_test), true, () -> open(SangExamActivity.class));
            return;
        }
        title(history.length() + " bài đã nộp");
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject record = history.optJSONObject(i);
            if (record == null) continue;
            int position = i;
            String source = record.optString("mode");
            String date = DateFormat.getDateTimeInstance().format(new Date(record.optLong("time")));
            actionCard(R.drawable.ic_assignment, record.optString("score"),
                    source.isEmpty() ? date : source + " · " + date,
                    () -> showRecord(position, record));
        }
    }

    private void showRecord(int position, JSONObject record) {
        selected = position;
        screen("Chi tiết đáp án");
        title(record.optString("score"));
        SangExamReview.render(this, record.optJSONArray("rows"));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("record", selected);
    }
}
