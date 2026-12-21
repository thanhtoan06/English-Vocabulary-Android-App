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

    public static void showInfo(Activity activity, String title, String message) {
        show(activity, title, message, "Đóng", () -> {});
    }
}
