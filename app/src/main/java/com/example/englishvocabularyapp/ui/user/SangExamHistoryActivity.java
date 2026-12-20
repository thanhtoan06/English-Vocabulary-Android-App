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
        screen(getString(R.string.sang_exam_history_title));
        if (history.length() == 0) {
            LinearLayout empty = section(getString(R.string.sang_exam_empty_history_title),
                    R.color.primary_light, R.drawable.art_exam);
            text(empty, getString(R.string.sang_exam_empty_history_description));
            button(empty, getString(R.string.mock_test), true, () -> open(SangExamActivity.class));
            return;
        }
        title(getString(R.string.sang_exam_history_count, history.length()));
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject record = history.optJSONObject(i);
            if (record == null) continue;
            int position = i;
            String source = record.optString("mode");
            if (getString(R.string.sang_exam_legacy_training_title).equals(source)) {
                source = getString(R.string.sang_training_exam_title);
            }
            String date = DateFormat.getDateTimeInstance().format(new Date(record.optLong("time")));
            actionCard(R.drawable.ic_assignment, record.optString("score"),
                    source.isEmpty() ? date : source + " · " + date,
                    () -> showRecord(position, record));
        }
    }

    private void showRecord(int position, JSONObject record) {
        selected = position;
        screen(getString(R.string.sang_exam_answer_detail_title));
        title(record.optString("score"));
        SangExamReview.render(this, record.optJSONArray("rows"));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("record", selected);
    }
}
