package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.R;

/** 5 dạng bài luyện tập phản xạ (Phần III - Trinh). */
enum PracticeMode {
    EN_VI(R.string.practice_mode_en_vi),
    VI_EN(R.string.practice_mode_vi_en),
    FILL(R.string.practice_mode_fill),
    MATCH(R.string.practice_mode_match),
    LISTEN(R.string.practice_mode_listen);

    final int title;

    PracticeMode(int title) {
        this.title = title;
    }

    static PracticeMode from(String name) {
        try {
            return name == null ? EN_VI : valueOf(name);
        } catch (IllegalArgumentException e) {
            return EN_VI;
        }
    }
}
