package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import com.example.englishvocabularyapp.R;

import java.util.Calendar;
import java.util.Set;

public final class StreakCalendarView extends View {
    private static final String[] WEEKDAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean[] completed = new boolean[32]; // Indexed by day of month.
    private final String[] labels = new String[32];
    private int firstColumn;
    private int monthLength;
    private int today;
    private float rowHeight;

    public StreakCalendarView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTextAlign(Paint.Align.CENTER);
        if (isInEditMode()) monthLength = 28;
        for (int day = 1; day < labels.length; day++) {
            labels[day] = isInEditMode() ? "—" : Integer.toString(day);
        }
    }

    int setMonth(Calendar month, Set<String> completedDates, long now) {
        Calendar date = (Calendar) month.clone();
        date.set(Calendar.DAY_OF_MONTH, 1);
        firstColumn = (date.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        monthLength = date.getActualMaximum(Calendar.DAY_OF_MONTH);
        String todayKey = StudyClock.date(now);
        today = 0;
        int count = 0;
        StringBuilder description = new StringBuilder(getContext().getString(
                R.string.streak_month, date.get(Calendar.MONTH) + 1, date.get(Calendar.YEAR)));
        for (int day = 1; day <= monthLength; day++) {
            date.set(Calendar.DAY_OF_MONTH, day);
            String key = StudyClock.date(date.getTimeInMillis());
            if (key.equals(todayKey)) today = day;
            completed[day] = completedDates.contains(key);
            if (completed[day]) {
                description.append(getContext().getString(count == 0
                        ? R.string.streak_a11y_goal_days_start
                        : R.string.streak_a11y_goal_days_separator, day));
                count++;
            }
        }
        if (today > 0) description.append(getContext().getString(R.string.streak_a11y_today, today));
        setContentDescription(description);
        requestLayout();
        invalidate();
        return count;
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                getResources().getDisplayMetrics());
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = resolveSize(Math.round(dp(308)), widthMeasureSpec);
        int rows = (firstColumn + monthLength + 6) / 7;
        rowHeight = Math.max(dp(38), Math.min(dp(48), width / 7f));
        int height = Math.round(dp(32) + rows * rowHeight);
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float columnWidth = getWidth() / 7f;
        float radius = Math.min(dp(17), Math.min(columnWidth, rowHeight) / 2 - dp(5));
        if (radius <= 0) return;

        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(Math.min(sp(12), radius * 0.95f));
        paint.setColor(getContext().getColor(R.color.text_secondary));
        float headerBaseline = dp(15) - (paint.ascent() + paint.descent()) / 2;
        for (int column = 0; column < WEEKDAYS.length; column++) {
            canvas.drawText(WEEKDAYS[column], (column + 0.5f) * columnWidth, headerBaseline, paint);
        }

        paint.setTextSize(Math.min(sp(15), radius * 1.12f));
        for (int day = 1; day <= monthLength; day++) {
            int cell = firstColumn + day - 1;
            int column = cell % 7;
            float x = (column + 0.5f) * columnWidth;
            float y = dp(32) + (cell / 7 + 0.5f) * rowHeight;
            boolean isToday = day == today;
            boolean future = today > 0 && day > today;

            if (completed[day]) {
                // Join consecutive days within the same week, leaving each number visible.
                paint.setColor(getContext().getColor(R.color.peach));
                if (column > 0 && day > 1 && completed[day - 1]) {
                    canvas.drawRect(x - columnWidth / 2, y - radius, x, y + radius, paint);
                }
                if (column < 6 && day < monthLength && completed[day + 1]) {
                    canvas.drawRect(x, y - radius, x + columnWidth / 2, y + radius, paint);
                }
                paint.setColor(getContext().getColor(R.color.streak_day));
                canvas.drawCircle(x, y, radius, paint);
            }
            if (isToday) {
                paint.setColor(getContext().getColor(R.color.header_background));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                canvas.drawCircle(x, y, radius + dp(3), paint);
                paint.setStyle(Paint.Style.FILL);
            }

            int color = completed[day] ? R.color.streak_day_text
                    : isToday ? R.color.header_background
                    : future ? R.color.streak_future : R.color.text_primary;
            paint.setColor(getContext().getColor(color));
            paint.setTypeface(completed[day] || isToday ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            canvas.drawText(labels[day], x, y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }
}
