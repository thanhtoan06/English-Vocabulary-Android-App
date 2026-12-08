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
        String phone = getText(binding.etPhone).replaceAll("[\\s-]+", "");
        String email = getText(binding.etEmail).toLowerCase(Locale.ROOT);
        String password = getText(binding.etPassword);
        String confirmPassword = getText(binding.etConfirmPassword);

        if (!validateInputs(fullName, username, phone, email, password, confirmPassword)) {
            return;
        }

        setLoading(true);
        checkDuplicatesAndCreateAccount(fullName, username, phone, email, password);
    }

    private boolean validateInputs(
            String fullName,
            String username,
            String phone,
            String email,
            String password,
            String confirmPassword
    ) {
        if (TextUtils.isEmpty(fullName) || fullName.length() < 2) {
            binding.tilFullName.setError("Vui lòng nhập họ tên hợp lệ (tối thiểu 2 ký tự)");
            binding.etFullName.requestFocus();
            return false;
        }

        if (!username.matches("^[a-z0-9_]{3,20}$")) {
            binding.tilUsername.setError("Tên đăng nhập gồm 3–20 ký tự (chữ thường, số hoặc _)");
            binding.etUsername.requestFocus();
            return false;
        }

        if (!phone.matches("^(0|\\+84)[0-9]{8,10}$")) {
            binding.tilPhone.setError("Số điện thoại không hợp lệ");
            binding.etPhone.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Định dạng email không hợp lệ");
            binding.etEmail.requestFocus();
            return false;
        }

        if (password.length() < 6) {
            binding.tilPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            binding.etPassword.requestFocus();
            return false;
        }

        if (!password.equals(confirmPassword)) {
            binding.tilConfirmPassword.setError("Mật khẩu xác nhận không trùng khớp");
            binding.etConfirmPassword.requestFocus();
            return false;
        }

        return true;
    }

    private void checkDuplicatesAndCreateAccount(
            String fullName,
            String username,
            String phone,
            String email,
            String password
    ) {
        CollectionReference usersRef = firebaseManager.getUsersRef();
        Task<QuerySnapshot> emailTask = usersRef.whereEqualTo(Constants.FIELD_EMAIL, email).limit(1).get();
        Task<QuerySnapshot> usernameTask = usersRef.whereEqualTo(Constants.FIELD_USERNAME, username).limit(1).get();
        Task<QuerySnapshot> phoneTask = usersRef.whereEqualTo(Constants.FIELD_PHONE, phone).limit(1).get();

        Tasks.whenAllComplete(emailTask, usernameTask, phoneTask)
                .addOnSuccessListener(tasks -> {
                    if (!emailTask.isSuccessful() || !usernameTask.isSuccessful() || !phoneTask.isSuccessful()) {
                        setLoading(false);
                        Toast.makeText(this, "Không thể kiểm tra dữ liệu, vui lòng thử lại", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    boolean hasDuplicate = false;

                    if (emailTask.getResult() != null && !emailTask.getResult().isEmpty()) {
                        binding.tilEmail.setError("Email này đã được sử dụng");
                        hasDuplicate = true;
                    }

                    if (usernameTask.getResult() != null && !usernameTask.getResult().isEmpty()) {
                        binding.tilUsername.setError("Tên đăng nhập đã tồn tại");
                        hasDuplicate = true;
                    }

                    if (phoneTask.getResult() != null && !phoneTask.getResult().isEmpty()) {
                        binding.tilPhone.setError("Số điện thoại này đã được đăng ký");
                        hasDuplicate = true;
                    }

                    if (hasDuplicate) {
                        setLoading(false);
                        return;
                    }

                    createFirebaseAuthAccount(fullName, username, phone, email, password);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Lỗi kết nối: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void createFirebaseAuthAccount(
            String fullName,
            String username,
            String phone,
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

                    String uid = firebaseUser.getUid();
                    User user = new User(uid, fullName, username, phone, email);

                    firebaseManager.getUsersRef().document(uid).set(user)
                            .addOnSuccessListener(unused -> {
                                firebaseManager.getAuth().signOut();
                                setLoading(false);
                                Toast.makeText(this, "Đăng ký tài khoản thành công!", Toast.LENGTH_SHORT).show();
                                Intent resultIntent = new Intent();
                                resultIntent.putExtra(EXTRA_REGISTERED_EMAIL, email);
                                setResult(RESULT_OK, resultIntent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                firebaseUser.delete();
                                setLoading(false);
                                Toast.makeText(this, "Không thể lưu hồ sơ: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthUserCollisionException) {
                        binding.tilEmail.setError("Email này đã tồn tại trên hệ thống");
                        binding.etEmail.requestFocus();
                    } else {
                        Toast.makeText(this, "Đăng ký thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void clearErrors() {
        binding.tilFullName.setError(null);
        binding.tilUsername.setError(null);
        binding.tilPhone.setError(null);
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
