package com.example.englishvocabularyapp.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import com.example.englishvocabularyapp.R;

import java.util.Locale;

public final class LearningWeekChart extends View {
    private static final String[] DAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DashPathEffect dashes = new DashPathEffect(new float[]{dp(5), dp(5)}, 0);
    private double[] minutes = new double[7];
    private final String[] amounts = new String[7];
    private int goal;
    private int today = -1;
    private double scale = 1;
    private Shader blue;
    private Shader green;

    public LearningWeekChart(Context context, AttributeSet attrs) {
        super(context, attrs);
        java.util.Arrays.fill(amounts, "—");
        paint.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    // A negative today identifies a past week.
    public void bind(double[] minutes, int goal, int today) {
        this.minutes = minutes.clone();
        this.goal = goal;
        this.today = today;
        double peak = Math.max(1, goal);
        StringBuilder description = new StringBuilder(getContext().getString(
                R.string.week_chart_accessibility_summary));
        for (int i = 0; i < DAYS.length; i++) {
            boolean future = today >= 0 && i > today;
            double value = minutes[i];
            if (!future) peak = Math.max(value, peak);
            amounts[i] = future ? "–" : value > 0 && value < 1 ? "<1"
                    : String.format(Locale.getDefault(), "%.0f", value);
            description.append(future
                    ? getContext().getString(R.string.week_chart_accessibility_future, DAYS[i])
                    : getContext().getString(
                            R.string.week_chart_accessibility_value, DAYS[i], amounts[i]));
        }
        scale = peak * 1.06;
        setContentDescription(description);
        invalidate();
    }

    private float dp(float amount) {
        return amount * getResources().getDisplayMetrics().density;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        blue = new LinearGradient(0, dp(30), 0, h - dp(36),
                0xFF8098FF, 0xFF354BCD, Shader.TileMode.CLAMP);
        green = new LinearGradient(0, dp(30), 0, h - dp(36),
                0xFF3CDEB6, 0xFF058068, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float step = getWidth() / 7f;
        float half = Math.min(dp(12), step * 0.29f);
        float top = dp(30);
        float bottom = getHeight() - dp(36);
        float height = bottom - top;
        if (height <= 0 || half <= 0) return;
        float font = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                12, getResources().getDisplayMetrics());
        float size = Math.min(Math.min(font, dp(15)), step * 0.38f);
        int muted = getContext().getColor(R.color.stats_muted);
        int ink = getContext().getColor(R.color.stats_text);
        int greenText = getContext().getColor(R.color.stats_success);
        int highlight = getContext().getColor(R.color.header_background);

        for (int i = 0; i < DAYS.length; i++) {
            boolean future = today >= 0 && i > today;
            boolean met = goal > 0 && minutes[i] >= goal;
            float x = (i + 0.5f) * step;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(future ? 0xFFF7F8FC : 0xFFEDF1F9);
            canvas.drawRoundRect(x - half, top, x + half, bottom, half, half, paint);
            if (future) {
                paint.setColor(0xFFE7EBF5);
                paint.setStrokeWidth(dp(1));
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawRoundRect(x - half, top, x + half, bottom, half, half, paint);
                paint.setStyle(Paint.Style.FILL);
            } else if (minutes[i] > 0) {
                float bar = Math.max(dp(3), (float) (height * minutes[i] / scale));
                paint.setShader(met ? green : blue);
                canvas.drawRoundRect(x - half, bottom - bar, x + half, bottom, half, half, paint);
                paint.setShader(null);
            }

            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(size);
            float measured = paint.measureText(amounts[i]);
            if (measured > step - dp(3)) paint.setTextSize(size * (step - dp(3)) / measured);
            paint.setColor(future ? 0xFF929CB0 : met ? greenText : ink);
            canvas.drawText(amounts[i], x, dp(15) - (paint.ascent() + paint.descent()) / 2, paint);

            float center = bottom + dp(21);
            if (i == today) {
                float badge = Math.min(dp(17), step * 0.46f);
                paint.setColor(highlight);
                canvas.drawRoundRect(x - badge, center - dp(12), x + badge, center + dp(12),
                        dp(12), dp(12), paint);
                paint.setColor(0xFFFFFFFF);
            } else {
                paint.setTypeface(Typeface.DEFAULT);
                paint.setColor(future ? 0xFF838DA5 : muted);
            }
            paint.setTextSize(size);
            canvas.drawText(DAYS[i], x, center - (paint.ascent() + paint.descent()) / 2, paint);
        }
        if (goal > 0) {
            float y = bottom - (float) (height * goal / scale);
            paint.setPathEffect(dashes);
            paint.setStrokeWidth(dp(3));
            paint.setColor(0xBBFFFFFF);
            canvas.drawLine(0, y, getWidth(), y, paint);
            paint.setStrokeWidth(dp(1.5f));
            paint.setColor(0xFFC46A10);
            canvas.drawLine(0, y, getWidth(), y, paint);
            paint.setPathEffect(null);
        }
    }
}
