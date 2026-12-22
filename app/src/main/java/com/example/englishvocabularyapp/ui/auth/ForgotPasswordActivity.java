package com.example.englishvocabularyapp.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityForgotPasswordBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.util.Locale;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ActivityForgotPasswordBinding binding;
    private FirebaseManager firebaseManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.forgotRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    v.getPaddingLeft(),
                    systemBars.top + 16,
                    v.getPaddingRight(),
                    systemBars.bottom + 28
            );
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSendReset.setOnClickListener(v -> handleSendResetLink());
    }

    private void handleSendResetLink() {
        binding.tilEmail.setError(null);

        String email = binding.etEmail.getText() != null
                ? binding.etEmail.getText().toString().trim().toLowerCase(Locale.ROOT)
                : "";

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError(getString(R.string.auth_email_format_error));
            Toast.makeText(this, R.string.auth_email_invalid, Toast.LENGTH_SHORT).show();
            binding.etEmail.requestFocus();
            return;
        }

        setLoading(true);
        firebaseManager.getAuth().sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    Toast.makeText(
                            this,
                            getString(R.string.reset_email_sent, email),
                            Toast.LENGTH_LONG
                    ).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, getString(R.string.reset_email_send_error, e.getMessage()),
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSendReset.setText(loading ? "" : getString(R.string.btn_send_reset_link));
        binding.btnSendReset.setEnabled(!loading);
        binding.btnBack.setEnabled(!loading);
    }
}
