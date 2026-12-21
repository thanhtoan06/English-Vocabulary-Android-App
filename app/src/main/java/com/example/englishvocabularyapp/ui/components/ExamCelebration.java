package com.example.englishvocabularyapp.ui.components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import com.example.englishvocabularyapp.R;
import java.util.Random;

public final class ExamCelebration extends View {
    private static final int BURSTS = 3;
    private static final int SPARKS = 20;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] angles = new float[BURSTS * SPARKS];
    private final float[] speeds = new float[angles.length];
    private final int[] palette;
    private final float density;
    private ValueAnimator animation;
    private float progress;

    private ExamCelebration(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        palette = new int[]{context.getColor(R.color.primary), context.getColor(R.color.secondary),
                context.getColor(R.color.accent_amber), context.getColor(R.color.error)};
        Random random = new Random();
        for (int index = 0; index < angles.length; index++) {
            angles[index] = (float) (index * Math.PI * 2 / SPARKS);
            speeds[index] = 50 + random.nextFloat() * 66;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);
        setFocusable(false);
    }

    public static void play(ViewGroup parent) {
        if (parent == null || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) return;
        ExamCelebration fireworks = new ExamCelebration(parent.getContext());
        parent.addView(fireworks, new ViewGroup.LayoutParams(-1, -1));
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        fireworks.animation = animator;
        animator.setDuration(1500);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(frame -> {
            fireworks.progress = (float) frame.getAnimatedValue();
            fireworks.invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                fireworks.animation = null;
                if (fireworks.getParent() == parent) parent.removeView(fireworks);
            }
        });
        animator.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (int burst = 0; burst < BURSTS; burst++) {
            float t = (progress - 0.15f * burst) / 0.70f;
            if (t < 0 || t > 1) continue;
            float x = getWidth() * (0.24f + 0.26f * burst);
            float y = getHeight() * (burst == 1 ? 0.24f : 0.36f);
            for (int i = 0; i < SPARKS; i++) {
                int index = burst * SPARKS + i;
                float distance = speeds[index] * density * (1f - (1f - t) * (1f - t));
                paint.setColor(palette[(burst + i) % palette.length]);
                paint.setAlpha(Math.round(255 * (1f - t)));
                float px = x + (float) Math.cos(angles[index]) * distance;
                float py = y + (float) Math.sin(angles[index]) * distance + 16 * density * t * t;
                canvas.drawCircle(px, py, density * (i % 3 == 0 ? 3.5f : 2.3f), paint);
            }
        }
    }

    @Override protected void onDetachedFromWindow() {
        ValueAnimator running = animation;
        animation = null;
        if (running != null) {
            running.removeAllListeners();
            running.cancel();
        }
        super.onDetachedFromWindow();
    }
}
