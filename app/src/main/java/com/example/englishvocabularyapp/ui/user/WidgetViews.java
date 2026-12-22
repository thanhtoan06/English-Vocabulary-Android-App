package com.example.englishvocabularyapp.ui.user;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RemoteViews;
import android.widget.TextView;

// Bind the same content to ordinary views in Settings and RemoteViews on the launcher.
final class WidgetViews {
    private final Context context;
    final View preview;
    final RemoteViews remote;

    WidgetViews(Context context, int layout, ViewGroup previewParent) {
        this.context = context;
        if (previewParent == null) {
            remote = new RemoteViews(context.getPackageName(), layout);
            preview = null;
        } else {
            remote = null;
            preview = LayoutInflater.from(context).inflate(layout, previewParent, false);
        }
    }

    void background(int id, int drawable) {
        if (remote != null) remote.setInt(id, "setBackgroundResource", drawable);
        else preview.findViewById(id).setBackgroundResource(drawable);
    }

    void show(int id, boolean visible) {
        int visibility = visible ? View.VISIBLE : View.GONE;
        if (remote != null) remote.setViewVisibility(id, visibility);
        else preview.findViewById(id).setVisibility(visibility);
    }

    void text(int id, String value, float size, int color) {
        if (remote != null) {
            remote.setTextViewText(id, value);
            remote.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size);
            remote.setTextColor(id, color);
        } else {
            TextView label = preview.findViewById(id);
            label.setText(value);
            label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            label.setTextColor(color);
        }
    }

    void image(int id, int drawable) {
        if (remote != null) remote.setImageViewResource(id, drawable);
        else preview.<ImageView>findViewById(id).setImageResource(drawable);
    }

    void progress(int id, int percent) {
        if (remote != null) remote.setProgressBar(id, 100, percent, false);
        else preview.<ProgressBar>findViewById(id).setProgress(percent);
    }

    void description(int id, String value) {
        if (remote != null) remote.setContentDescription(id, value);
        else preview.findViewById(id).setContentDescription(value);
    }

    void padding(int id, int left, int top, int right, int bottom) {
        float density = context.getResources().getDisplayMetrics().density;
        int l = Math.round(left * density), t = Math.round(top * density);
        int r = Math.round(right * density), b = Math.round(bottom * density);
        if (remote != null) remote.setViewPadding(id, l, t, r, b);
        else preview.findViewById(id).setPadding(l, t, r, b);
    }

    void openOnClick(int id, int requestCode, Intent intent) {
        if (remote != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            remote.setOnClickPendingIntent(id, PendingIntent.getActivity(context, requestCode,
                    intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            preview.findViewById(id).setOnClickListener(v -> context.startActivity(intent));
        }
    }
}
