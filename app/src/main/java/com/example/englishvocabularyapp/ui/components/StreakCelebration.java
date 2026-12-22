package com.example.englishvocabularyapp.ui.components;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;

public final class StreakCelebration {
    private static final long SHOW_DURATION_MS = 3500L;

    private StreakCelebration() {
    }

    public static void show(Activity activity, int streakDays) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        if (content.findViewById(R.id.goalCelebrationOverlay) != null) return;

        View banner = LayoutInflater.from(activity)
                .inflate(R.layout.view_goal_celebration, content, false);
        TextView streakText = banner.findViewById(R.id.tvCelebrationStreak);
        streakText.setText(activity.getString(R.string.streak_celebration_days, streakDays));

        WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(content);
        int topInset = rootInsets != null
                ? rootInsets.getInsets(WindowInsetsCompat.Type.statusBars()
                | WindowInsetsCompat.Type.displayCutout()).top
                : 0;
        int extraTop = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        banner.setPadding(banner.getPaddingLeft(), topInset + extraTop,
                banner.getPaddingRight(), banner.getPaddingBottom());

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
        );
        content.addView(banner, params);
        ExamCelebration.play(content);

        View icon = banner.findViewById(R.id.ivCelebrationIcon);
        banner.setAlpha(0f);
        banner.setTranslationY(-140f);
        banner.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(420)
                .setInterpolator(new OvershootInterpolator(1.05f))
                .start();

        if (icon != null) {
            icon.setScaleX(0.4f);
            icon.setScaleY(0.4f);
            icon.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setStartDelay(120)
                    .setDuration(420)
                    .setInterpolator(new OvershootInterpolator(1.6f))
                    .start();
        }

        Handler handler = new Handler(Looper.getMainLooper());
        Runnable dismiss = new Runnable() {
            boolean done;

            @Override
            public void run() {
                if (done) return;
                done = true;
                banner.animate()
                        .alpha(0f)
                        .translationY(-140f)
                        .setDuration(280)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> {
                            if (banner.getParent() == content) content.removeView(banner);
                        })
                        .start();
            }
        };
        banner.setOnClickListener(v -> {
            handler.removeCallbacks(dismiss);
            dismiss.run();
        });
        handler.postDelayed(dismiss, SHOW_DURATION_MS);
    }
}
