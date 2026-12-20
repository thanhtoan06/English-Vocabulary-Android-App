package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import com.example.englishvocabularyapp.R;

import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

final class SangActivityHeatmap extends View {
    interface OnDayClickListener {
        void onDayClick(String dateKey, int dayOfMonth, double minutes, boolean metGoal, boolean future);
    }

    private static final String[] WEEKDAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private final Map<String, Double> minutes;
    private final Set<String> goalDates;
    private final int goal;
    private final int year;
    private final int month;
    private final int daysInMonth;
    private final int leadingCells;
    private final int rowCount;
    private final String todayKey;
    private final String selectedKey;
    private final OnDayClickListener dayClickListener;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cellBounds = new RectF();
    private final RectF[] dayRects;
    private final String[] dayKeys;
    private final boolean[] dayFuture;

    SangActivityHeatmap(Context context, Map<String, Double> minutes, Set<String> goalDates,
            int goal, int year, int month, long now, String selectedKey,
            OnDayClickListener dayClickListener) {
        super(context);
        this.minutes = new HashMap<>(minutes);
        this.goalDates = new HashSet<>(goalDates);
        this.goal = goal;
        this.year = year;
        this.month = month;
        this.selectedKey = selectedKey;
        this.dayClickListener = dayClickListener;
        this.todayKey = StudyClock.date(now);

        Calendar firstDay = Calendar.getInstance(ZONE);
        firstDay.set(Calendar.YEAR, year);
        firstDay.set(Calendar.MONTH, month);
        firstDay.set(Calendar.DAY_OF_MONTH, 1);
        firstDay.set(Calendar.HOUR_OF_DAY, 0);
        firstDay.set(Calendar.MINUTE, 0);
        firstDay.set(Calendar.SECOND, 0);
        firstDay.set(Calendar.MILLISECOND, 0);

        daysInMonth = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH);
        leadingCells = (firstDay.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        rowCount = (leadingCells + daysInMonth + 6) / 7;

        dayRects = new RectF[daysInMonth];
        dayKeys = new String[daysInMonth];
        dayFuture = new boolean[daysInMonth];

        StringBuilder description = new StringBuilder();
        description.append(String.format(Locale.getDefault(),
                "Hoạt động học tháng %d năm %d. ", month + 1, year));
        Calendar day = (Calendar) firstDay.clone();
        for (int i = 0; i < daysInMonth; i++) {
            String key = StudyClock.date(day.getTimeInMillis());
            dayKeys[i] = key;
            dayFuture[i] = key.compareTo(todayKey) > 0;
            dayRects[i] = new RectF();
            double value = this.minutes.getOrDefault(key, 0.0);
            if (value > 0 || this.goalDates.contains(key)) {
                description.append(String.format(Locale.getDefault(),
                        "Ngày %d: %.0f phút", i + 1, value));
                if (this.goalDates.contains(key)) description.append(", đạt mục tiêu");
                description.append(". ");
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        setContentDescription(description.toString());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setClickable(true);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float horizontalPadding = dp(12);
        float gap = dp(6);
        float availableWidth = Math.max(dp(140), width - horizontalPadding * 2);
        float cellSize = Math.min(dp(40), (availableWidth - gap * 6) / 7f);
        float headerHeight = dp(24);
        float topPadding = dp(12);
        float bottomPadding = dp(12);
        int height = Math.round(topPadding + headerHeight + rowCount * cellSize
                + Math.max(0, rowCount - 1) * gap + bottomPadding);
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float horizontalPadding = dp(12);
        float topPadding = dp(12);
        float headerHeight = dp(24);
        float gap = dp(6);
        float availableWidth = Math.max(dp(140), getWidth() - horizontalPadding * 2);
        float cellSize = Math.min(dp(40), (availableWidth - gap * 6) / 7f);
        float gridWidth = cellSize * 7 + gap * 6;
        float left = (getWidth() - gridWidth) / 2f;

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(11));
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setColor(getContext().getColor(R.color.stats_muted));
        Paint.FontMetrics headerFm = textPaint.getFontMetrics();
        float headerBaseline = topPadding + headerHeight / 2f - (headerFm.ascent + headerFm.descent) / 2f - dp(2);
        for (int column = 0; column < WEEKDAYS.length; column++) {
            float centerX = left + column * (cellSize + gap) + cellSize / 2f;
            canvas.drawText(WEEKDAYS[column], centerX, headerBaseline, textPaint);
        }

        textPaint.setTextSize(dp(12));
        Paint.FontMetrics dayFm = textPaint.getFontMetrics();
        float textCenterOffset = -(dayFm.ascent + dayFm.descent) / 2f;

        for (int index = 0; index < daysInMonth; index++) {
            int cell = leadingCells + index;
            int row = cell / 7;
            int column = cell % 7;
            float x = left + column * (cellSize + gap);
            float y = topPadding + headerHeight + row * (cellSize + gap);
            dayRects[index].set(x, y, x + cellSize, y + cellSize);
            cellBounds.set(x, y, x + cellSize, y + cellSize);

            String key = dayKeys[index];
            boolean future = dayFuture[index];
            boolean isToday = key.equals(todayKey);
            boolean isSelected = key.equals(selectedKey);
            double value = minutes.getOrDefault(key, 0.0);
            boolean metGoal = !future && (goalDates.contains(key)
                    || (isToday && goal > 0 && value >= goal));

            int fill = future ? 0xFFFAFBFD
                    : colorFor(value, metGoal);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            canvas.drawRoundRect(cellBounds, dp(8), dp(8), paint);

            if (isSelected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2f));
                paint.setColor(getContext().getColor(R.color.header_background));
                canvas.drawRoundRect(cellBounds, dp(8), dp(8), paint);
            } else if (isToday) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.6f));
                paint.setColor(getContext().getColor(R.color.header_background));
                canvas.drawRoundRect(cellBounds, dp(8), dp(8), paint);
            } else if (future) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1f));
                paint.setColor(0xFFEDF0F5);
                canvas.drawRoundRect(cellBounds, dp(8), dp(8), paint);
            }

            boolean darkFill = metGoal || (!future && goal > 0 && value >= goal * 0.5 && value > 0);
            int textColor;
            if (future) {
                textColor = getContext().getColor(R.color.text_hint);
            } else if (darkFill) {
                textColor = getContext().getColor(R.color.white);
            } else if (isToday) {
                textColor = getContext().getColor(R.color.primary_dark);
            } else {
                textColor = getContext().getColor(R.color.stats_text);
            }
            textPaint.setColor(textColor);
            textPaint.setTypeface(Typeface.create(Typeface.DEFAULT,
                    (isToday || isSelected || metGoal) ? Typeface.BOLD : Typeface.NORMAL));
            canvas.drawText(String.valueOf(index + 1),
                    cellBounds.centerX(), cellBounds.centerY() + textCenterOffset, textPaint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && dayClickListener != null) {
            float x = event.getX();
            float y = event.getY();
            for (int i = 0; i < daysInMonth; i++) {
                if (dayRects[i].contains(x, y)) {
                    String key = dayKeys[i];
                    boolean future = dayFuture[i];
                    double value = minutes.getOrDefault(key, 0.0);
                    boolean metGoal = !future && (goalDates.contains(key)
                            || (key.equals(todayKey) && goal > 0 && value >= goal));
                    dayClickListener.onDayClick(key, i + 1, value, metGoal, future);
                    performClick();
                    return true;
                }
            }
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean performClick() {
        return super.performClick();
    }

    private int colorFor(double value, boolean metGoal) {
        if (value <= 0) return 0xFFF1F4F9;
        if (metGoal) return getContext().getColor(R.color.stats_success);
        if (goal > 0 && value >= goal * 0.5) return 0xFF8AA4EC;
        return 0xFFDAE4FB;
    }
}
