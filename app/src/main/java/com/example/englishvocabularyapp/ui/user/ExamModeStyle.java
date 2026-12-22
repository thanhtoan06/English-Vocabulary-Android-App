package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.R;

final class ExamModeStyle {
    private ExamModeStyle() {}

    private static final int[] NAMES = {
            R.string.practice_mode_en_vi_name,
            R.string.practice_mode_vi_en_name,
            R.string.practice_mode_fill_name,
            R.string.practice_mode_listen_name,
            R.string.practice_mode_match_name
    };

    static int count() {
        return NAMES.length;
    }

    static int name(int type) {
        return NAMES[type];
    }

    static int icon(int type) {
        switch (type) {
            case 1: return R.drawable.ic_practice_vi_en;
            case 2: return R.drawable.ic_practice_fill;
            case 3: return R.drawable.ic_practice_listen;
            case 4: return R.drawable.ic_practice_match;
            default: return R.drawable.ic_practice_en_vi;
        }
    }

    static int accent(int type) {
        switch (type) {
            case 1: return 0xFF087960;
            case 2: return 0xFFA85B06;
            case 3: return 0xFF3453C6;
            case 4: return 0xFFBC3045;
            default: return 0xFF4845CE;
        }
    }

    static int background(int type) {
        switch (type) {
            case 1: return 0xFFE8F7F2;
            case 2: return 0xFFFFF5E1;
            case 3: return 0xFFEDF2FF;
            case 4: return 0xFFFFE9EF;
            default: return 0xFFEDF2FF;
        }
    }
}
