package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.example.englishvocabularyapp.R;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

final class StreakCalendarView extends View {
    private static final String[] WEEKDAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private final Set<String> completedDates;
    private final List<String> dates = new ArrayList<>();
    private final String today;
    private final int rowCount;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    StreakCalendarView(Context context, Set<String> completedDates, int year, int month, long now) {
        super(context);
        this.completedDates = new HashSet<>(completedDates);
        today = StudyClock.date(now);

        Calendar first = Calendar.getInstance(ZONE);
        first.clear();
        first.set(year, month, 1, 12, 0, 0);
        int weekdayOffset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int monthLength = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        rowCount = (weekdayOffset + monthLength + 6) / 7;
        for (int cell = 0; cell < rowCount * 7; cell++) {
            int date = cell - weekdayOffset + 1;
            if (date < 1 || date > monthLength) {
                dates.add(null);
            } else {
                first.set(Calendar.DAY_OF_MONTH, date);
                dates.add(StudyClock.date(first.getTimeInMillis()));
            }
        }

        int completedCount = 0;
        for (String date : dates) {
            if (date != null && this.completedDates.contains(date)) completedCount++;
        }
        setContentDescription(String.format(Locale.getDefault(),
                "Lịch tháng %02d năm %d. Đạt mục tiêu trong %d ngày.",
                month + 1, year, completedCount));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float sidePadding = dp(8);
        float columnWidth = (getWidth() - sidePadding * 2) / 7f;
        float cellSize = Math.min(dp(24), columnWidth - dp(6));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp(11));
        paint.setColor(getContext().getColor(R.color.text_secondary));
        for (int column = 0; column < WEEKDAYS.length; column++) {
            float centerX = sidePadding + columnWidth * (column + 0.5f);
            canvas.drawText(WEEKDAYS[column], centerX, dp(16), paint);
        }

        paint.setTextSize(dp(11));
        for (int i = 0; i < dates.size(); i++) {
            String date = dates.get(i);
            if (date == null) continue;
            int row = i / 7;
            int column = i % 7;
            float centerX = sidePadding + columnWidth * (column + 0.5f);
            float centerY = dp(40) + row * dp(30) + cellSize / 2;
            RectF cell = new RectF(centerX - cellSize / 2, centerY - cellSize / 2,
                    centerX + cellSize / 2, centerY + cellSize / 2);
            boolean completed = completedDates.contains(date);
            boolean future = date.compareTo(today) > 0;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(getContext().getColor(completed
                    ? R.color.secondary : future ? R.color.surface : R.color.surface_variant));
            canvas.drawRoundRect(cell, dp(6), dp(6), paint);

            if (today.equals(date)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.5f));
                paint.setColor(getContext().getColor(R.color.warning));
                canvas.drawRoundRect(cell, dp(6), dp(6), paint);
            }

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(getContext().getColor(completed
                    ? R.color.white : future ? R.color.text_hint : R.color.text_secondary));
            canvas.drawText(date.substring(8), centerX,
                    centerY - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }
}
