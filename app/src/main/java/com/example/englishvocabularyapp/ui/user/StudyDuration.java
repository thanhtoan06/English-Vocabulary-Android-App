package com.example.englishvocabularyapp.ui.user;

import android.content.Context;

import com.example.englishvocabularyapp.R;

final class StudyDuration {
    private StudyDuration() {}

    static String format(Context context, double minutes) {
        if (minutes > 0 && minutes < 1) return context.getString(R.string.personal_duration_under_minute);
        long totalMinutes = Math.round(minutes);
        long hours = totalMinutes / 60;
        long remainder = totalMinutes % 60;
        return hours == 0
                ? context.getString(R.string.personal_duration_minutes, totalMinutes)
                : context.getString(R.string.personal_duration_hours, hours, remainder);
    }

    static String compact(Context context, double minutes) {
        if (minutes > 0 && minutes < 1) {
            return context.getString(R.string.personal_duration_compact_under_minute);
        }
        long totalMinutes = Math.round(minutes);
        long hours = totalMinutes / 60;
        long remainder = totalMinutes % 60;
        return hours == 0
                ? context.getString(R.string.personal_duration_compact_minutes, totalMinutes)
                : context.getString(R.string.personal_duration_compact_hours, hours, remainder);
    }
}
