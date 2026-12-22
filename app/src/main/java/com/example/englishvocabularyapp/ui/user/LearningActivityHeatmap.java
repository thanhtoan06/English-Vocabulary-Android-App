package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import com.example.englishvocabularyapp.R;

import java.util.Calendar;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public final class LearningActivityHeatmap extends View {
    interface OnDayClickListener {
        void onDayClick(String dateKey, int dayOfMonth, double minutes, boolean metGoal, boolean future);
    }

    private static final String[] WEEKDAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private OnDayClickListener listener;
    private int firstColumn;
    private int rows;
    private int goal;
    private String[] dates = new String[0];
    private String[] labels;
    private double[] minutes;
    private boolean[] completed;
    private String today;
    private int selected = -1;
    private float rowHeight;

    public LearningActivityHeatmap(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setClickable(true);
        if (isInEditMode()) rows = 5;
    }

    void bind(Map<String, Double> daily, Set<String> goalDates,
            int goal, int year, int month, long now, String selectedKey, OnDayClickListener listener) {
        selected = -1;
        this.listener = listener;
        this.goal = goal;
        today = StudyClock.date(now);
        Calendar day = Calendar.getInstance(ZONE);
        day.clear();
        day.set(year, month, 1, 12, 0);
        firstColumn = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int count = day.getActualMaximum(Calendar.DAY_OF_MONTH);
        rows = (firstColumn + count + 6) / 7;
        dates = new String[count];
        labels = new String[count];
        minutes = new double[count];
        completed = new boolean[count];

        StringBuilder description = new StringBuilder(getContext().getString(
                R.string.personal_heatmap_month_description, month + 1, year)).append(' ');
        for (int i = 0; i < count; i++) {
            String key = StudyClock.date(day.getTimeInMillis());
            dates[i] = key;
            labels[i] = String.valueOf(i + 1);
            if (key.equals(selectedKey)) selected = i;
            minutes[i] = daily.getOrDefault(key, 0.0);
            completed[i] = goalDates.contains(key) && key.compareTo(today) <= 0;
            if (minutes[i] > 0 || completed[i]) {
                description.append(getContext().getString(
                        R.string.personal_heatmap_day_description, i + 1, minutes[i]));
                if (completed[i]) description.append(getContext().getString(
                        R.string.personal_heatmap_goal_description));
                description.append(". ");
            }
            day.add(Calendar.DATE, 1);
        }
        setContentDescription(description);
        requestLayout();
        invalidate();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = resolveSize(Math.round(dp(294)), widthSpec);
        rowHeight = Math.min(dp(48), Math.max(dp(35), width / 7f));
        setMeasuredDimension(width, resolveSize(Math.round(dp(44) + rows * rowHeight), heightSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float step = getWidth() / 7f;
        float half = Math.min(rowHeight, step) * 0.5f - dp(4);
        if (half <= 0) return;
        float font = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13,
                getResources().getDisplayMetrics());
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(Math.min(dp(13), half * 0.9f));
        paint.setColor(getContext().getColor(R.color.stats_muted));
        float baseline = dp(16) - (paint.ascent() + paint.descent()) / 2;
        for (int i = 0; i < WEEKDAYS.length; i++) {
            canvas.drawText(WEEKDAYS[i], (i + 0.5f) * step, baseline, paint);
        }

        paint.setTextSize(Math.min(font, half));
        if (isInEditMode()) {
            drawPreview(canvas, step, half);
            return;
        }
        for (int i = 0; i < dates.length; i++) {
            int cell = firstColumn + i;
            float x = (cell % 7 + 0.5f) * step;
            float y = dp(32) + (cell / 7 + 0.5f) * rowHeight;
            boolean future = dates[i].compareTo(today) > 0;
            boolean current = dates[i].equals(today);
            if (!future) {
                int background = completed[i] ? R.color.stats_success
                        : minutes[i] <= 0 ? R.color.stats_cell_empty
                        : goal > 0 && minutes[i] >= goal * 0.5 ? R.color.stats_cell_mid
                        : R.color.stats_cell_low;
                paint.setColor(getContext().getColor(background));
                canvas.drawRoundRect(x - half, y - half, x + half, y + half, dp(9), dp(9), paint);
            }
            if (i == selected) {
                float edge = half + dp(2);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(getContext().getColor(R.color.header_background));
                canvas.drawRoundRect(x - edge, y - edge, x + edge, y + edge, dp(11), dp(11), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            if (current) {
                paint.setColor(getContext().getColor(completed[i] ? R.color.white : R.color.header_background));
                canvas.drawCircle(x, y + half - dp(4), dp(1.8f), paint);
            }
            paint.setColor(getContext().getColor(completed[i] ? R.color.white
                    : future ? R.color.text_hint : R.color.stats_text));
            paint.setTypeface(current || selected == i || completed[i] ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            float textY = y - (paint.ascent() + paint.descent()) / 2 - (current ? dp(2) : 0);
            canvas.drawText(labels[i], x, textY, paint);
        }
    }

    private void drawPreview(Canvas canvas, float step, float half) {
        for (int cell = 0; cell < rows * 7; cell++) {
            float x = (cell % 7 + 0.5f) * step;
            float y = dp(32) + (cell / 7 + 0.5f) * rowHeight;
            paint.setColor(getContext().getColor(R.color.stats_cell_empty));
            canvas.drawRoundRect(x - half, y - half, x + half, y + half, dp(9), dp(9), paint);
            paint.setColor(getContext().getColor(R.color.stats_muted));
            canvas.drawText("—", x, y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float x = event.getX();
            float y = event.getY() - dp(32);
            if (x >= 0 && x < getWidth() && y >= 0 && y < rows * rowHeight) {
                int index = (int) (y / rowHeight) * 7 + (int) (x * 7 / getWidth()) - firstColumn;
                if (index >= 0 && index < dates.length) {
                    selected = index;
                    invalidate();
                    listener.onDayClick(dates[index], index + 1, minutes[index], completed[index],
                            dates[index].compareTo(today) > 0);
                }
            }
        }
        return super.onTouchEvent(event);
    }
}
