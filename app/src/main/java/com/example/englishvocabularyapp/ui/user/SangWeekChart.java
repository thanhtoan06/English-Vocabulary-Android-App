package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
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

    SangWeekChart(Context context, double[] minutes, int goal, int today) {
        super(context);
        this.minutes = minutes.clone();
        this.goal = goal;
        this.today = today;
        dashes = new DashPathEffect(new float[]{dp(5), dp(3)}, 0);
        StringBuilder summary = new StringBuilder("Mục tiêu " + goal + " phút. ");
        for (int i = 0; i < DAYS.length; i++) {
            summary.append(String.format(Locale.getDefault(), "%s %.1f phút. ", DAYS[i], minutes[i]));
        }
        setContentDescription(summary.toString());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private float dp(int value) { return value * getResources().getDisplayMetrics().density; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context context = getContext();
        float width = getWidth() / 7f;
        float baseline = getHeight() - dp(24);
        float plotHeight = Math.max(1, baseline - dp(30));
        double max = Math.max(1, goal);
        for (double value : minutes) max = Math.max(max, value);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp(11));
        for (int i = 0; i < 7; i++) {
            float x = (i + 0.5f) * width;
            float radius = width * 0.20f;
            float height = (float) (minutes[i] * plotHeight / max);
            paint.setColor(context.getColor(R.color.primary_light));
            canvas.drawRoundRect(x - radius, baseline - plotHeight, x + radius, baseline,
                    dp(5), dp(5), paint);
            paint.setColor(context.getColor(i == today ? R.color.primary_dark : R.color.primary));
            if (height > 0) canvas.drawRoundRect(x - radius, baseline - height, x + radius, baseline,
                    dp(5), dp(5), paint);
            paint.setColor(context.getColor(R.color.text_secondary));
            String amount = minutes[i] == 0 ? "0" : String.format(Locale.getDefault(), "%.1f", minutes[i]);
            canvas.drawText(amount, x, dp(16), paint);
            canvas.drawText(DAYS[i], x, getHeight() - dp(5), paint);
        }
        float target = baseline - (float) (goal * plotHeight / max);
        paint.setColor(context.getColor(R.color.warning));
        paint.setStrokeWidth(dp(2));
        paint.setPathEffect(dashes);
        canvas.drawLine(0, target, getWidth(), target, paint);
        paint.setPathEffect(null);
    }
}
