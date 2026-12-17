package com.example.englishvocabularyapp.ui.admin;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityAdminProfileBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.ui.user.EditProfileActivity;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AdminProfileActivity extends AppCompatActivity {
    private ActivityAdminProfileBinding binding;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        int headerTop = binding.headerBar.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            binding.headerBar.setPadding(binding.headerBar.getPaddingLeft(),
                    headerTop + bars.top, binding.headerBar.getPaddingRight(),
                    binding.headerBar.getPaddingBottom());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });

        binding.adminBottomNav.getRoot().setSelectedItemId(R.id.nav_admin_profile);
        binding.adminBottomNav.getRoot().setOnItemSelectedListener(item -> {
            openAdminSection(item.getItemId());
            return false;
        });
        binding.editAccountButton.setOnClickListener(view -> {
            Intent intent = new Intent(this, EditProfileActivity.class);
            intent.putExtra(EditProfileActivity.EXTRA_HIDE_LOGOUT, true);
            startActivity(intent);
        });
        binding.logoutButton.setOnClickListener(view -> confirmLogout());
        binding.profileRetry.setOnClickListener(view -> loadProfile());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            loadProfile();
        }
    }

    private void openAdminSection(int section) {
        if (section == R.id.nav_admin_profile) {
            return;
        }
        Intent intent;
        if (section == R.id.nav_admin_stats) {
            intent = new Intent(this, AdminStatsActivity.class);
        } else if (section == R.id.nav_admin_users) {
            intent = new Intent(this, AdminUsersActivity.class);
        } else {
            intent = new Intent(this, AdminHomeActivity.class);
            intent.putExtra(AdminHomeActivity.EXTRA_ADMIN_SECTION, section);
        }
        startActivity(intent);
        finish();
    }

    private void loadProfile() {
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) {
            navigateToLogin();
            return;
        }
        binding.profileLoading.setVisibility(View.VISIBLE);
        binding.profileError.setVisibility(View.GONE);
        binding.profileRetry.setVisibility(View.GONE);
        FirebaseManager.getInstance().getUsersRef().document(uid).get()
                .addOnSuccessListener(document -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    binding.profileLoading.setVisibility(View.GONE);
                    if (!document.exists()) {
                        showLoadError();
                        return;
                    }
                    User user = document.toObject(User.class);
                    if (user == null) {
                        showLoadError();
                        return;
                    }
                    binding.profileName.setText(valueOrFallback(
                            user.getFullName(), R.string.admin_profile_unknown));
                    binding.profileUsername.setText(getString(
                            R.string.admin_profile_username_value,
                            valueOrFallback(user.getUsername(), R.string.admin_profile_unknown)));
                    binding.profileEmail.setText(
                            valueOrFallback(user.getEmail(), R.string.admin_profile_unknown));
                    binding.profileCreated.setText(user.getCreatedAt() > 0
                            ? new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                            .format(new Date(user.getCreatedAt()))
                            : getString(R.string.admin_profile_unknown));
                    Bitmap avatar = ImageUtils.base64ToBitmap(user.getAvatarBase64());
                    if (avatar == null) {
                        binding.profileAvatar.setImageResource(R.drawable.ic_default_avatar);
                    } else {
                        binding.profileAvatar.setImageBitmap(avatar);
                    }
                })
                .addOnFailureListener(error -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    binding.profileLoading.setVisibility(View.GONE);
                    showLoadError();
                });
    }

    private String valueOrFallback(String value, int fallback) {
        return value == null || value.trim().isEmpty() ? getString(fallback) : value;
    }

    private void showLoadError() {
        binding.profileError.setText(R.string.admin_profile_load_error);
        binding.profileError.setVisibility(View.VISIBLE);
        binding.profileRetry.setVisibility(View.VISIBLE);
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_profile_logout_title)
                .setMessage(R.string.admin_profile_logout_message)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> {
                    FirebaseManager.getInstance().getAuth().signOut();
                    navigateToLogin();
                })
                .show();
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
