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
            binding.tilOldPassword.setError("Vui lòng nhập mật khẩu hiện tại");
            Toast.makeText(this, "Vui lòng nhập mật khẩu hiện tại", Toast.LENGTH_SHORT).show();
            binding.etOldPassword.requestFocus();
            return;
        }

        if (newPassword.length() < 6) {
            binding.tilNewPassword.setError("Mật khẩu mới phải có ít nhất 6 ký tự");
            Toast.makeText(this, "Mật khẩu mới phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
            binding.etNewPassword.requestFocus();
            return;
        }

        if (newPassword.equals(oldPassword)) {
            binding.tilNewPassword.setError("Mật khẩu mới phải khác mật khẩu hiện tại");
            Toast.makeText(this, "Mật khẩu mới phải khác mật khẩu hiện tại", Toast.LENGTH_SHORT).show();
            binding.etNewPassword.requestFocus();
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            binding.tilConfirmNewPassword.setError("Xác nhận mật khẩu mới không trùng khớp");
            Toast.makeText(this, "Xác nhận mật khẩu mới không trùng khớp", Toast.LENGTH_SHORT).show();
            binding.etConfirmNewPassword.requestFocus();
            return;
        }

        FirebaseUser firebaseUser = firebaseManager.getCurrentUser();
        if (firebaseUser == null || TextUtils.isEmpty(firebaseUser.getEmail())) {
            Toast.makeText(this, "Phiên đăng nhập không hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        AuthCredential credential = EmailAuthProvider.getCredential(firebaseUser.getEmail(), oldPassword);

        firebaseUser.reauthenticate(credential)
                .addOnSuccessListener(unused -> firebaseUser.updatePassword(newPassword)
                        .addOnSuccessListener(unusedUpdate -> {
                            setLoading(false);
                            Toast.makeText(this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                            finish();
                        })
                        .addOnFailureListener(e -> {
                            setLoading(false);
                            Toast.makeText(this, "Đổi mật khẩu thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }))
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthInvalidCredentialsException) {
                        binding.tilOldPassword.setError("Mật khẩu hiện tại không chính xác");
                        Toast.makeText(this, "Mật khẩu hiện tại không chính xác", Toast.LENGTH_SHORT).show();
                        binding.etOldPassword.requestFocus();
                    } else {
                        Toast.makeText(this, "Xác thực mật khẩu thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
