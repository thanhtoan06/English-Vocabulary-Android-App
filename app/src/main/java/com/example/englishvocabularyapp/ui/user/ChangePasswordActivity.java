package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityChangePasswordBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseUser;

public class ChangePasswordActivity extends AppCompatActivity {

    private ActivityChangePasswordBinding binding;
    private FirebaseManager firebaseManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityChangePasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.headerBar, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    v.getPaddingLeft(),
                    systemBars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );
            return insets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.changePasswordRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnChangePassword.setOnClickListener(v -> handleChangePassword());
    }

    private void handleChangePassword() {
        binding.tilOldPassword.setError(null);
        binding.tilNewPassword.setError(null);
        binding.tilConfirmNewPassword.setError(null);

        String oldPassword = getText(binding.etOldPassword);
        String newPassword = getText(binding.etNewPassword);
        String confirmPassword = getText(binding.etConfirmNewPassword);

        if (TextUtils.isEmpty(oldPassword)) {
            binding.tilOldPassword.setError(getString(R.string.change_password_current_required));
            Toast.makeText(this, R.string.change_password_current_required, Toast.LENGTH_SHORT).show();
            binding.etOldPassword.requestFocus();
            return;
        }

        if (newPassword.length() < 6) {
            binding.tilNewPassword.setError(getString(R.string.change_password_new_minimum));
            Toast.makeText(this, R.string.change_password_new_minimum, Toast.LENGTH_SHORT).show();
            binding.etNewPassword.requestFocus();
            return;
        }

        if (newPassword.equals(oldPassword)) {
            binding.tilNewPassword.setError(getString(R.string.change_password_must_differ));
            Toast.makeText(this, R.string.change_password_must_differ, Toast.LENGTH_SHORT).show();
            binding.etNewPassword.requestFocus();
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            binding.tilConfirmNewPassword.setError(getString(R.string.change_password_confirmation_mismatch));
            Toast.makeText(this, R.string.change_password_confirmation_mismatch, Toast.LENGTH_SHORT).show();
            binding.etConfirmNewPassword.requestFocus();
            return;
        }

        FirebaseUser firebaseUser = firebaseManager.getCurrentUser();
        if (firebaseUser == null || TextUtils.isEmpty(firebaseUser.getEmail())) {
            Toast.makeText(this, R.string.change_password_session_invalid, Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        AuthCredential credential = EmailAuthProvider.getCredential(firebaseUser.getEmail(), oldPassword);

        firebaseUser.reauthenticate(credential)
                .addOnSuccessListener(unused -> firebaseUser.updatePassword(newPassword)
                        .addOnSuccessListener(unusedUpdate -> {
                            setLoading(false);
                            Toast.makeText(this, R.string.change_password_success, Toast.LENGTH_SHORT).show();
                            finish();
                        })
                        .addOnFailureListener(e -> {
                            setLoading(false);
                            Toast.makeText(this, getString(R.string.change_password_update_error, e.getMessage()), Toast.LENGTH_SHORT).show();
                        }))
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthInvalidCredentialsException) {
                        binding.tilOldPassword.setError(getString(R.string.change_password_current_incorrect));
                        Toast.makeText(this, R.string.change_password_current_incorrect, Toast.LENGTH_SHORT).show();
                        binding.etOldPassword.requestFocus();
                    } else {
                        Toast.makeText(this, getString(R.string.change_password_reauthentication_error, e.getMessage()), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnChangePassword.setText(loading ? "" : getString(R.string.btn_change_password));
        binding.btnChangePassword.setEnabled(!loading);
        binding.btnBack.setEnabled(!loading);
    }

    private String getText(com.google.android.material.textfield.TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }
}
