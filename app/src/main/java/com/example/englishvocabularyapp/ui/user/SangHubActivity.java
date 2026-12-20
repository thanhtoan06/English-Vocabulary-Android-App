package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class SangHubActivity extends SangActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) { finish(); return; }
        screen("Kiểm tra", false);
        UserHeaderAvatar.bind(this);
        title("Thi và xem kết quả");
        actionCard(R.drawable.ic_assignment, getString(R.string.mock_test),
                getString(R.string.sang_random_check_description), () -> open(SangExamActivity.class));
        actionCard(R.drawable.ic_calendar, "Lịch sử thi thử",
                "Xem điểm và đối chiếu đáp án của các lần thi.", () -> open(SangExamHistoryActivity.class));
    }
}
