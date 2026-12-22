package com.example.englishvocabularyapp.ui.user;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.CheckBox;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.englishvocabularyapp.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

final class AppListDialog {
    private AppListDialog() {}

    interface OnOptionSelected {
        void selected(int position);
    }

    static void show(AppCompatActivity activity, String title, String[] options,
                     OnOptionSelected listener) {
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_app_list, null);
        TextView titleView = root.findViewById(R.id.appDialogTitle);
        LinearLayout optionsView = root.findViewById(R.id.appDialogOptions);
        titleView.setText(title);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(root)
                .create();
        root.findViewById(R.id.appDialogCancel).setOnClickListener(v -> dialog.dismiss());

        for (int i = 0; i < options.length; i++) {
            final int position = i;
            TextView option = new TextView(activity);
            option.setText(options[i]);
            option.setTextSize(15);
            option.setTypeface(null, android.graphics.Typeface.BOLD);
            option.setTextColor(0xFF191D39);
            option.setGravity(Gravity.CENTER_VERTICAL);
            option.setMinimumHeight(dp(activity, 48));
            option.setBackgroundResource(R.drawable.bg_learning_picker_row);
            option.setPadding(dp(activity, 14), dp(activity, 10),
                    dp(activity, 14), dp(activity, 10));
            option.setClickable(true);
            option.setFocusable(true);
            option.setOnClickListener(v -> {
                dialog.dismiss();
                listener.selected(position);
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) params.topMargin = dp(activity, 8);
            optionsView.addView(option, params);
        }

        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
        });
        dialog.show();
    }

    interface OnOptionsConfirmed {
        void confirmed(boolean[] selected);
    }

    static void showMulti(AppCompatActivity activity, String title, String[] options,
                          boolean[] checked, OnOptionsConfirmed listener) {
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_app_list, null);
        TextView titleView = root.findViewById(R.id.appDialogTitle);
        LinearLayout optionsView = root.findViewById(R.id.appDialogOptions);
        titleView.setText(title);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(root)
                .create();
        root.findViewById(R.id.appDialogCancel).setOnClickListener(v -> dialog.dismiss());

        for (int i = 0; i < options.length; i++) {
            final int position = i;
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(activity, 48));
            row.setPadding(dp(activity, 12), dp(activity, 6),
                    dp(activity, 12), dp(activity, 6));
            row.setBackgroundResource(R.drawable.bg_learning_picker_row);
            row.setClickable(true);
            row.setFocusable(true);

            CheckBox check = new CheckBox(activity);
            check.setChecked(checked[position]);
            check.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF3453C6));
            check.setClickable(false);
            check.setFocusable(false);

            TextView label = new TextView(activity);
            label.setText(options[position]);
            label.setTextSize(15);
            label.setTypeface(null, android.graphics.Typeface.BOLD);
            label.setTextColor(0xFF191D39);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1);
            labelParams.setMarginStart(dp(activity, 10));
            row.addView(check, new LinearLayout.LayoutParams(-2, -2));
            row.addView(label, labelParams);
            row.setOnClickListener(v -> {
                checked[position] = !checked[position];
                check.setChecked(checked[position]);
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) params.topMargin = dp(activity, 8);
            optionsView.addView(row, params);
        }

        TextView confirm = new TextView(activity);
        confirm.setText("Xác nhận");
        confirm.setTextSize(14);
        confirm.setTypeface(null, android.graphics.Typeface.BOLD);
        confirm.setTextColor(0xFFFFFFFF);
        confirm.setGravity(Gravity.CENTER);
        confirm.setBackgroundResource(R.drawable.bg_action);
        confirm.setMinHeight(dp(activity, 46));
        confirm.setClickable(true);
        confirm.setFocusable(true);
        confirm.setOnClickListener(v -> {
            dialog.dismiss();
            listener.confirmed(checked);
        });
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(-1, -2);
        confirmParams.topMargin = dp(activity, 10);
        optionsView.addView(confirm, confirmParams);

        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
        });
        dialog.show();
    }

    private static int dp(AppCompatActivity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
