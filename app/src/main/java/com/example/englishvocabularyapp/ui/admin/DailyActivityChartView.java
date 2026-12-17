package com.example.englishvocabularyapp.ui.admin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.englishvocabularyapp.R;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class DailyActivityChartView extends View {
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint areaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Point> points = new ArrayList<>();

    public DailyActivityChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        gridPaint.setColor(ContextCompat.getColor(context, R.color.divider));
        gridPaint.setStrokeWidth(dp(1));
        linePaint.setColor(ContextCompat.getColor(context, R.color.primary));
        linePaint.setStrokeWidth(dp(2));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        pointPaint.setColor(ContextCompat.getColor(context, R.color.primary));
        pointOutlinePaint.setColor(ContextCompat.getColor(context, R.color.surface));
        pointOutlinePaint.setStyle(Paint.Style.STROKE);
        pointOutlinePaint.setStrokeWidth(dp(2));
        areaPaint.setColor(ContextCompat.getColor(context, R.color.primary_light));
        areaPaint.setAlpha(170);
        axisPaint.setColor(ContextCompat.getColor(context, R.color.text_hint));
        axisPaint.setStrokeWidth(dp(1));
        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        labelPaint.setTextSize(dp(10));
        valuePaint.setColor(ContextCompat.getColor(context, R.color.primary_dark));
        valuePaint.setTextSize(dp(10));
        valuePaint.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
    }

    void setPoints(List<Point> values) {
        points.clear();
        points.addAll(values);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = dp(42);
        float right = getWidth() - dp(10);
        float top = dp(18);
        float bottom = getHeight() - dp(42);
        if (right <= left || bottom <= top) {
            return;
        }

        for (int percentage = 0; percentage <= 100; percentage += 25) {
            float y = bottom - (bottom - top) * percentage / 100f;
            canvas.drawLine(left, y, right, y, gridPaint);
            String label = percentage + "%";
            canvas.drawText(label, left - labelPaint.measureText(label) - dp(8),
                    y + labelPaint.getTextSize() / 3, labelPaint);
        }
        canvas.drawLine(left, top, left, bottom, axisPaint);
        canvas.drawLine(left, bottom, right, bottom, axisPaint);

        if (points.isEmpty()) {
            String empty = getContext().getString(R.string.admin_stats_chart_empty);
            canvas.drawText(empty, left + dp(12), (top + bottom) / 2, labelPaint);
            return;
        }

        Path path = new Path();
        Path area = new Path();
        float step = points.size() == 1 ? 0 : (right - left) / (points.size() - 1);
        if (points.size() > 1) {
            for (int i = 0; i < points.size(); i++) {
                float x = left + step * i;
                float value = Math.max(0, Math.min(100, points.get(i).percentage));
                float y = bottom - (bottom - top) * value / 100f;
                if (i == 0) {
                    path.moveTo(x, y);
                    area.moveTo(x, bottom);
                    area.lineTo(x, y);
                } else {
                    path.lineTo(x, y);
                    area.lineTo(x, y);
                }
            }
            area.lineTo(right, bottom);
            area.close();
            canvas.drawPath(area, areaPaint);
            canvas.drawPath(path, linePaint);
        }

        int labelCount = Math.min(6, points.size());
        int previousLabelIndex = -1;
        for (int i = 0; i < labelCount; i++) {
            int index = labelCount == 1 ? 0
                    : Math.round(i * (points.size() - 1f) / (labelCount - 1));
            float x = left + step * index;
            float value = Math.max(0, Math.min(100, points.get(index).percentage));
            float y = bottom - (bottom - top) * value / 100f;
            canvas.drawCircle(x, y, dp(4), pointOutlinePaint);
            canvas.drawCircle(x, y, dp(3), pointPaint);
            String valueLabel = Math.round(value) + "%";
            float valueX = Math.max(left, Math.min(x - valuePaint.measureText(valueLabel) / 2,
                    right - valuePaint.measureText(valueLabel)));
            float valueY = y - dp(8);
            if (valueY < top + valuePaint.getTextSize()) {
                valueY = y + dp(16);
            }
            canvas.drawText(valueLabel, valueX, valueY, valuePaint);
            if (index != previousLabelIndex) {
                String label = displayDate(points.get(index).date);
                float textX = Math.max(left, Math.min(x - labelPaint.measureText(label) / 2,
                        right - labelPaint.measureText(label)));
                canvas.drawLine(x, bottom, x, bottom + dp(4), axisPaint);
                canvas.drawText(label, textX, getHeight() - dp(8), labelPaint);
                previousLabelIndex = index;
            }
        }
    }

    private String displayDate(String date) {
        SimpleDateFormat source = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        source.setLenient(false);
        try {
            Date parsed = source.parse(date);
            return parsed == null ? date : new SimpleDateFormat("dd/MM", Locale.getDefault())
                    .format(parsed);
        } catch (ParseException error) {
            return date;
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    static final class Point {
        final String date;
        final float percentage;
        final long activeAccounts;

        Point(String date, float percentage, long activeAccounts) {
            this.date = date;
            this.percentage = percentage;
            this.activeAccounts = activeAccounts;
        }
    }
}
