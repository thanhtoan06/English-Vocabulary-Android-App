package com.example.englishvocabularyapp.ui.auth;

import android.content.Intent;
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

import com.example.englishvocabularyapp.databinding.ActivityRegisterBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Locale;

public class RegisterActivity extends AppCompatActivity {

    public static final String EXTRA_REGISTERED_EMAIL = "extra_registered_email";

    private ActivityRegisterBinding binding;
    private FirebaseManager firebaseManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.registerRoot, (v, insets) -> {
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
        binding.tvLoginLink.setOnClickListener(v -> finish());
        binding.btnRegister.setOnClickListener(v -> handleRegister());
    }

    private void handleRegister() {
        clearErrors();

        String fullName = getText(binding.etFullName);
        String username = getText(binding.etUsername).toLowerCase(Locale.ROOT);
        String email = getText(binding.etEmail).toLowerCase(Locale.ROOT);
        String password = getText(binding.etPassword);
        String confirmPassword = getText(binding.etConfirmPassword);

        if (!validateInputs(fullName, username, email, password, confirmPassword)) {
            return;
        }

        setLoading(true);
        checkDuplicatesAndCreateAccount(fullName, username, email, password);
    }

    private boolean validateInputs(
            String fullName,
            String username,
            String email,
            String password,
            String confirmPassword
    ) {
        if (TextUtils.isEmpty(fullName) || fullName.length() < 2 || fullName.length() > 120) {
            binding.tilFullName.setError("Vui lòng nhập họ tên hợp lệ (2–120 ký tự)");
            Toast.makeText(this, "Vui lòng nhập họ tên hợp lệ", Toast.LENGTH_SHORT).show();
            binding.etFullName.requestFocus();
            return false;
        }

        if (!username.matches("^[a-z0-9_]{3,20}$")) {
            binding.tilUsername.setError("Tên đăng nhập gồm 3–20 ký tự (chữ thường, số hoặc _)");
            Toast.makeText(this, "Tên đăng nhập không hợp lệ", Toast.LENGTH_SHORT).show();
            binding.etUsername.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Định dạng email không hợp lệ");
            Toast.makeText(this, "Định dạng email không hợp lệ", Toast.LENGTH_SHORT).show();
            binding.etEmail.requestFocus();
            return false;
        }

        if (password.length() < 6) {
            binding.tilPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            Toast.makeText(this, "Mật khẩu phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
            binding.etPassword.requestFocus();
            return false;
        }

        if (!password.equals(confirmPassword)) {
            binding.tilConfirmPassword.setError("Mật khẩu xác nhận không trùng khớp");
            Toast.makeText(this, "Mật khẩu xác nhận không trùng khớp", Toast.LENGTH_SHORT).show();
            binding.etConfirmPassword.requestFocus();
            return false;
        }

        return true;
    }

    private void checkDuplicatesAndCreateAccount(
            String fullName,
            String username,
            String email,
            String password
    ) {
        CollectionReference users = firebaseManager.getUsersRef();
        Task<QuerySnapshot> emailTask = users.whereEqualTo(Constants.FIELD_EMAIL, email).limit(1).get();
        Task<QuerySnapshot> usernameTask = users.whereEqualTo(Constants.FIELD_USERNAME, username).limit(1).get();

        Tasks.whenAllComplete(emailTask, usernameTask)
                .addOnSuccessListener(tasks -> {
                    if (!emailTask.isSuccessful() || !usernameTask.isSuccessful()) {
                        setLoading(false);
                        Toast.makeText(this, "Không thể kiểm tra dữ liệu, vui lòng thử lại",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (emailTask.getResult() != null && !emailTask.getResult().isEmpty()) {
                        binding.tilEmail.setError("Email này đã được sử dụng");
                        setLoading(false);
                        return;
                    }
                    if (usernameTask.getResult() != null && !usernameTask.getResult().isEmpty()) {
                        binding.tilUsername.setError("Tên đăng nhập đã tồn tại");
                        setLoading(false);
                        return;
                    }
                    createFirebaseAuthAccount(fullName, username, email, password);
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    Toast.makeText(this, "Lỗi kết nối: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void finishProfile(FirebaseUser account, String fullName, String username, String email,
            boolean created) {
        User user = new User(account.getUid(), fullName, username, email);
        firebaseManager.getUsersRef().document(account.getUid()).set(user)
                .addOnSuccessListener(unused -> registered(account, email))
                .addOnFailureListener(error -> {
                    Runnable showFailure = () -> {
                        signOut(account);
                        setLoading(false);
                        Toast.makeText(this, "Không thể lưu hồ sơ: " + error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    };
                    if (created) {
                        account.delete().addOnCompleteListener(task -> {
                            showFailure.run();
                            if (!task.isSuccessful()) {
                                Toast.makeText(this, "Không thể hủy tài khoản tạm.",
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    } else {
                        showFailure.run();
                    }
                });
    }

    private void signOut(FirebaseUser account) {
        if (account.getUid().equals(firebaseManager.getCurrentUid())) {
            firebaseManager.getAuth().signOut();
        }
    }

    private void registered(FirebaseUser account, String email) {
        signOut(account);
        setLoading(false);
        Toast.makeText(this, "Đăng ký tài khoản thành công!", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_REGISTERED_EMAIL, email));
        finish();
    }

    private void retryProfile(String fullName, String username, String email, String password) {
        firebaseManager.getAuth().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser account = result.getUser();
                    if (account == null) {
                        emailInUse();
                        return;
                    }
                    firebaseManager.getUsersRef().document(account.getUid())
                            .get(com.google.firebase.firestore.Source.SERVER)
                            .addOnCompleteListener(check -> {
                                if (check.isSuccessful() && !check.getResult().exists()) {
                                    finishProfile(account, fullName, username, email, false);
                                } else {
                                    signOut(account);
                                    emailInUse();
                                }
                            });
                }).addOnFailureListener(error -> emailInUse());
    }

    private void emailInUse() {
        setLoading(false);
        binding.tilEmail.setError("Email này đã tồn tại trên hệ thống");
        binding.etEmail.requestFocus();
    }

    private void createFirebaseAuthAccount(
            String fullName,
            String username,
            String email,
            String password
    ) {
        firebaseManager.getAuth().createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        setLoading(false);
                        Toast.makeText(this, "Tạo tài khoản thất bại", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    finishProfile(firebaseUser, fullName, username, email, true);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthUserCollisionException) {
                        retryProfile(fullName, username, email, password);
                    } else {
                        Toast.makeText(this, "Đăng ký thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void clearErrors() {
        binding.tilFullName.setError(null);
        binding.tilUsername.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setText(loading ? "" : getString(com.example.englishvocabularyapp.R.string.btn_register));
        binding.btnRegister.setEnabled(!loading);
        binding.btnBack.setEnabled(!loading);
        binding.tvLoginLink.setEnabled(!loading);
    }

    private String getText(com.google.android.material.textfield.TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }
}
