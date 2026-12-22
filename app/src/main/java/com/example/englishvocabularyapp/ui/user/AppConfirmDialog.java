package com.example.englishvocabularyapp.ui.user;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.englishvocabularyapp.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class AppConfirmDialog {
    private AppConfirmDialog() {}

    public static void show(Activity activity, String title, String message,
                            String actionLabel, Runnable action) {
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_app_confirm, null);
        TextView titleView = root.findViewById(R.id.appConfirmTitle);
        TextView messageView = root.findViewById(R.id.appConfirmMessage);
        MaterialButton actionButton = root.findViewById(R.id.appConfirmAction);
        titleView.setText(title);
        messageView.setText(message);
        actionButton.setText(actionLabel);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(root)
                .create();
        root.findViewById(R.id.appConfirmCancel).setOnClickListener(v -> dialog.dismiss());
        actionButton.setOnClickListener(v -> {
            dialog.dismiss();
            action.run();
        });
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
        });
        dialog.show();
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    public static void showInfo(Activity activity, String title, String message) {
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_app_confirm, null);
        TextView titleView = root.findViewById(R.id.appConfirmTitle);
        TextView messageView = root.findViewById(R.id.appConfirmMessage);
        MaterialButton cancelButton = root.findViewById(R.id.appConfirmCancel);
        MaterialButton actionButton = root.findViewById(R.id.appConfirmAction);
        android.widget.ImageView icon = root.findViewById(R.id.appConfirmIcon);
        titleView.setText(title);
        messageView.setText(message);
        cancelButton.setVisibility(View.GONE);
        actionButton.setText(R.string.dialog_close);
        actionButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(0xFF3453C6));
        icon.setImageResource(R.drawable.ic_app_logo);
        icon.setBackgroundResource(android.R.color.transparent);
        icon.setPadding(dp(activity, 2), dp(activity, 2), dp(activity, 2), dp(activity, 2));
        icon.setColorFilter(null);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(root)
                .create();
        actionButton.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
            android.widget.LinearLayout.LayoutParams params =
                    (android.widget.LinearLayout.LayoutParams) actionButton.getLayoutParams();
            params.width = android.widget.LinearLayout.LayoutParams.MATCH_PARENT;
            params.weight = 0;
            actionButton.setLayoutParams(params);
        });
        dialog.show();
    }
}
