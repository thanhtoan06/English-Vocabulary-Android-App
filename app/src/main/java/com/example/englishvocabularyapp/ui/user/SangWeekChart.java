package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import com.example.englishvocabularyapp.R;

import java.util.Locale;

final class SangWeekChart extends View {
    private static final String[] DAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private final double[] minutes;
    private final int goal;
    private final int today;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DashPathEffect dashes;
    private final RectF pillRect = new RectF();

    SangWeekChart(Context context, double[] minutes, int goal, int today) {
        super(context);
        this.minutes = minutes.clone();
        this.goal = goal;
        this.today = today;
        dashes = new DashPathEffect(new float[]{dp(5), dp(4)}, 0);
        StringBuilder summary = new StringBuilder("Thời gian học trong tuần. ");
        if (goal > 0) summary.append("Mục tiêu ").append(goal).append(" phút mỗi ngày. ");
        for (int i = 0; i < DAYS.length; i++) {
            summary.append(String.format(Locale.getDefault(), "%s %.0f phút. ", DAYS[i], minutes[i]));
        }
        setContentDescription(summary.toString());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = dp(24);
        float right = getWidth() - dp(24);
        float top = dp(28);
        float bottom = getHeight() - dp(36);
        float plotWidth = Math.max(1, right - left);
        float plotHeight = Math.max(1, bottom - top);
        float max = Math.max(1, goal);
        for (double value : minutes) max = Math.max(max, (float) value);
        max *= 1.22f;

        float step = plotWidth / (DAYS.length - 1);
        float todayX = left + today * step;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFF3F6FC);
        pillRect.set(todayX - dp(16), top - dp(8), todayX + dp(16), bottom + dp(6));
        canvas.drawRoundRect(pillRect, dp(16), dp(16), paint);

        paint.setColor(0xFFE8EDF5);
        paint.setStrokeWidth(dp(1));
        for (int line = 0; line < 4; line++) {
            float y = top + plotHeight * line / 3f;
            canvas.drawLine(left - dp(6), y, right + dp(6), y, paint);
        }

        if (goal > 0) {
            float target = bottom - goal * plotHeight / max;
            paint.setColor(getContext().getColor(R.color.stats_warning));
            paint.setStrokeWidth(dp(1.5f));
            paint.setPathEffect(dashes);
            canvas.drawLine(left - dp(6), target, right + dp(6), target, paint);
            paint.setPathEffect(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(dp(9.5f));
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(goal + "p", right + dp(6), target - dp(4), paint);
        }

        float[] xs = new float[DAYS.length];
        float[] ys = new float[DAYS.length];
        for (int i = 0; i < DAYS.length; i++) {
            xs[i] = left + i * step;
            ys[i] = bottom - (float) (minutes[i] * plotHeight / max);
        }

        Path line = new Path();
        Path area = new Path();
        line.moveTo(xs[0], ys[0]);
        area.moveTo(xs[0], bottom);
        area.lineTo(xs[0], ys[0]);
        for (int i = 0; i < DAYS.length - 1; i++) {
            float midX = (xs[i] + xs[i + 1]) / 2f;
            line.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1]);
            area.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1]);
        }
        area.lineTo(xs[DAYS.length - 1], bottom);
        area.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, top, 0, bottom,
                0x283453C6,
                0x003453C6,
                Shader.TileMode.CLAMP));
        canvas.drawPath(area, paint);
        paint.setShader(null);

        paint.setColor(getContext().getColor(R.color.header_background));
        paint.setStrokeWidth(dp(2.6f));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(line, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < DAYS.length; i++) {
            float x = xs[i];
            float y = ys[i];
            boolean isToday = i == today;
            boolean metGoal = goal > 0 && minutes[i] >= goal;
            int dotColor = metGoal ? getContext().getColor(R.color.stats_cyan)
                    : getContext().getColor(R.color.header_background);
            paint.setColor(getContext().getColor(R.color.white));
            canvas.drawCircle(x, y, dp(isToday ? 6.5f : 5f), paint);
            paint.setColor(dotColor);
            canvas.drawCircle(x, y, dp(isToday ? 4.2f : 3.2f), paint);

            if (minutes[i] > 0) {
                paint.setTextSize(dp(10));
                paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                paint.setColor(getContext().getColor(R.color.stats_text));
                canvas.drawText(String.format(Locale.getDefault(), "%.0f", minutes[i]),
                        x, Math.max(dp(14), y - dp(10)), paint);
            }

            if (isToday) {
                paint.setColor(getContext().getColor(R.color.header_background));
                pillRect.set(x - dp(14), getHeight() - dp(24), x + dp(14), getHeight() - dp(6));
                canvas.drawRoundRect(pillRect, dp(9), dp(9), paint);
                paint.setColor(getContext().getColor(R.color.white));
                paint.setTextSize(dp(10.5f));
                paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                canvas.drawText(DAYS[i], x, getHeight() - dp(11.5f), paint);
            } else {
                paint.setColor(getContext().getColor(R.color.stats_muted));
                paint.setTextSize(dp(10.5f));
                paint.setTypeface(Typeface.DEFAULT);
                canvas.drawText(DAYS[i], x, getHeight() - dp(11.5f), paint);
            }
        }
    }
}
