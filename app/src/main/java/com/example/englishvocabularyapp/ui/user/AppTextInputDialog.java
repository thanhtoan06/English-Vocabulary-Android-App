package com.example.englishvocabularyapp.ui.user;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.englishvocabularyapp.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public final class AppTextInputDialog {
    private AppTextInputDialog() {}

    public interface OnConfirmed {
        void confirmed(String value);
    }

    public static void show(AppCompatActivity activity, String title, String hint,
                            String initial, OnConfirmed listener) {
        View root = activity.getLayoutInflater().inflate(R.layout.dialog_app_text_input, null);
        TextView titleView = root.findViewById(R.id.appTextTitle);
        TextInputEditText input = root.findViewById(R.id.appTextInput);
        TextInputLayout layout = root.findViewById(R.id.appTextLayout);
        titleView.setText(title);
        layout.setHint(hint);
        input.setText(initial);
        input.setSelectAllOnFocus(true);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(root)
                .create();
        root.findViewById(R.id.appTextCancel).setOnClickListener(v -> dialog.dismiss());
        root.findViewById(R.id.appTextConfirm).setOnClickListener(v -> {
            String value = input.getText() == null ? "" : input.getText().toString().trim();
            if (value.isEmpty()) {
                layout.setError(activity.getString(R.string.dialog_name_required));
                return;
            }
            layout.setError(null);
            dialog.dismiss();
            listener.confirmed(value);
        });
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
            input.requestFocus();
        });
        dialog.show();
    }
}
