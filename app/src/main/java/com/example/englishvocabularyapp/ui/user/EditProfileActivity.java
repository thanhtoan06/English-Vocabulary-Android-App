package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityEditProfileBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EditProfileActivity extends AppCompatActivity {
    public static final String EXTRA_HIDE_LOGOUT = "extra_hide_logout";

    private ActivityEditProfileBinding binding;
    private FirebaseManager firebaseManager;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private String currentFullName = "";

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadAvatarBase64(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityEditProfileBinding.inflate(getLayoutInflater());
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

        ViewCompat.setOnApplyWindowInsetsListener(binding.editProfileRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.avatarContainer.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        binding.rowEditName.setOnClickListener(v -> {
            Intent intent = new Intent(this, EditFullNameActivity.class);
            intent.putExtra(EditFullNameActivity.EXTRA_CURRENT_FULL_NAME, currentFullName);
            startActivity(intent);
        });

        binding.rowChangePassword.setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));
        if (getIntent().getBooleanExtra(EXTRA_HIDE_LOGOUT, false)) {
            binding.btnLogout.setVisibility(View.GONE);
        } else {
            binding.btnLogout.setOnClickListener(v -> confirmLogout());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserData();
    }

    private void loadUserData() {
        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            finish();
            return;
        }

        setLoading(true);
        firebaseManager.getUsersRef().document(uid).get()
                .addOnSuccessListener(doc -> {
                    setLoading(false);
                    if (!doc.exists()) {
                        Toast.makeText(this, "Không tìm thấy hồ sơ người dùng", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    User user = doc.toObject(User.class);
                    if (user == null) {
                        Toast.makeText(this, "Lỗi đọc dữ liệu hồ sơ", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    currentFullName = user.getFullName() != null ? user.getFullName() : "";

                    binding.tvUsername.setText(user.getUsername());
                    binding.tvEmail.setText(user.getEmail());
                    binding.tvFullName.setText(currentFullName);

                    Bitmap bitmap = ImageUtils.base64ToBitmap(user.getAvatarBase64());
                    if (bitmap != null) {
                        binding.ivEditAvatar.setImageBitmap(bitmap);
                    } else {
                        binding.ivEditAvatar.setImageResource(R.drawable.ic_default_avatar);
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Không thể tải thông tin: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void uploadAvatarBase64(Uri imageUri) {
        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            return;
        }

        setLoading(true);
        executorService.execute(() -> {
            try {
                String base64 = ImageUtils.uriToBase64(this, imageUri);
                Bitmap previewBitmap = ImageUtils.base64ToBitmap(base64);

                runOnUiThread(() -> firebaseManager.getUsersRef().document(uid)
                        .update(Constants.FIELD_AVATAR_BASE64, base64)
                        .addOnSuccessListener(unused -> {
                            setLoading(false);
                            if (previewBitmap != null) {
                                binding.ivEditAvatar.setImageBitmap(previewBitmap);
                            }
                            Toast.makeText(this, "Cập nhật ảnh đại diện thành công!", Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(e -> {
                            setLoading(false);
                            Toast.makeText(this, "Cập nhật ảnh đại diện thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setLoading(false);
                    Toast.makeText(this, "Không thể xử lý ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.avatarContainer.setEnabled(!loading);
        binding.rowEditName.setEnabled(!loading);
        binding.rowChangePassword.setEnabled(!loading);
        binding.btnLogout.setEnabled(!loading);
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất khỏi tài khoản này?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    firebaseManager.getAuth().signOut();
                    Toast.makeText(this, "Đã đăng xuất tài khoản", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdownNow();
    }
}
