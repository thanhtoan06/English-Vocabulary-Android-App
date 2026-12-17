package com.example.englishvocabularyapp.ui.user;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.function.IntConsumer;

final class CardSwipe implements View.OnTouchListener {
    private final IntConsumer move;
    private final int slop;
    private float startX;
    private float startY;
    private boolean dragging;

    CardSwipe(View card, IntConsumer move) {
        slop = ViewConfiguration.get(card.getContext()).getScaledTouchSlop();
        this.move = move;
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        float x = event.getRawX();
        float y = event.getRawY();
        float dx = x - startX;
        float dy = y - startY;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                view.animate().cancel();
                view.setTranslationX(0);
                view.setAlpha(1);
                startX = x;
                startY = y;
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    dragging = true;
                    view.getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    view.setTranslationX(dx * 0.55f);
                    view.setAlpha(Math.max(0.55f, 1f - Math.abs(dx) / Math.max(1, view.getWidth())));
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging && Math.abs(dx) <= slop && Math.abs(dy) <= slop) {
                    view.performClick();
                } else if (dragging && Math.abs(dx) > Math.max(3 * slop, view.getWidth() * 0.18f)) {
                    move.accept(dx < 0 ? 1 : -1);
                }
                settle(view);
                return true;
            case MotionEvent.ACTION_CANCEL:
                settle(view);
                return true;
            default:
                return true;
        }
    }

    private void settle(View view) {
        dragging = false;
        view.getParent().requestDisallowInterceptTouchEvent(false);
        view.animate().translationX(0).alpha(1).setDuration(150).start();
    }
}
