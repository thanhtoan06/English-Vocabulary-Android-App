package com.example.englishvocabularyapp.ui.admin;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityAdminUserDetailBinding;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.FirebaseFirestoreException.Code;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public class AdminUserDetailActivity extends AppCompatActivity {
    public static final String EXTRA_USER_UID = "admin_user_uid";

    private final AdminUserRepository repository = new AdminUserRepository();
    private ActivityAdminUserDetailBinding binding;
    private AdminUserRepository.Account account;
    private String uid;
    private boolean actionBusy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminUserDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        binding.bottomNav.getRoot().setSelectedItemId(R.id.nav_admin_users);
        binding.bottomNav.getRoot().setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_admin_users) {
                finish();
                return false;
            }
            openAdminSection(id);
            return false;
        });
        binding.backButton.setOnClickListener(view -> finish());
        binding.retryDetail.setOnClickListener(view -> loadAccount());
        binding.toggleLockButton.setOnClickListener(view -> confirmToggleLock());
        binding.deleteButton.setOnClickListener(view -> confirmDelete());

        uid = getIntent().getStringExtra(EXTRA_USER_UID);
        if (uid == null || uid.trim().isEmpty()) {
            showLoadError(R.string.admin_user_detail_load_error);
        } else {
            loadAccount();
        }
    }

    private void openAdminSection(int section) {
        if (section == R.id.nav_admin_stats) {
            startActivity(new Intent(this, AdminStatsActivity.class));
            finish();
            return;
        }
        if (section == R.id.nav_admin_profile) {
            startActivity(new Intent(this, AdminProfileActivity.class));
            finish();
            return;
        }
        Intent intent = new Intent(this, AdminHomeActivity.class);
        intent.putExtra(AdminHomeActivity.EXTRA_ADMIN_SECTION, section);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void loadAccount() {
        if (uid == null || uid.trim().isEmpty() || actionBusy) {
            return;
        }
        binding.detailContent.setVisibility(View.GONE);
        binding.detailLoading.setVisibility(View.VISIBLE);
        binding.detailProgress.setVisibility(View.VISIBLE);
        binding.retryDetail.setVisibility(View.GONE);
        binding.detailMessage.setText(R.string.admin_user_detail_loading);

        repository.loadUser(uid).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!task.isSuccessful()) {
                Code code = task.getException() instanceof FirebaseFirestoreException
                        ? ((FirebaseFirestoreException) task.getException()).getCode() : Code.UNKNOWN;
                showLoadError(code == Code.PERMISSION_DENIED
                        ? R.string.admin_users_access_denied : R.string.admin_user_detail_load_error);
                return;
            }
            DocumentSnapshot document = task.getResult();
            if (document == null || !document.exists()
                    || !Constants.ROLE_USER.equals(document.getString(Constants.FIELD_ROLE))) {
                showLoadError(R.string.admin_user_detail_not_found);
                return;
            }
            account = AdminUserRepository.Account.fromDocument(document);
            renderAccount();
        });
    }

    private void renderAccount() {
        binding.detailLoading.setVisibility(View.GONE);
        binding.detailContent.setVisibility(View.VISIBLE);
        binding.detailNameValue.setText(account.fullName);
        binding.detailUsername.setText(account.username);
        binding.detailEmailValue.setText(account.email);
        String created = account.createdAt <= 0
                ? getString(R.string.admin_user_date_unknown)
                : DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                        .format(new Date(account.createdAt));
        binding.detailCreatedAt.setText(created);
        binding.detailStatus.setText(account.locked
                ? R.string.admin_user_locked : R.string.admin_user_active);
        binding.detailStatus.setTextColor(getColor(
                account.locked ? R.color.error : R.color.success));
        binding.toggleLockButton.setText(account.locked
                ? R.string.admin_user_unlock : R.string.admin_user_lock);

        Bitmap avatar = ImageUtils.base64ToBitmap(account.avatarBase64);
        binding.detailAvatar.setImageTintList(null);
        if (avatar == null) {
            binding.detailAvatar.setImageResource(R.drawable.ic_nav_profile);
            binding.detailAvatar.setImageTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.primary)));
        } else {
            binding.detailAvatar.setImageBitmap(avatar);
        }
    }

    private void showLoadError(int message) {
        binding.detailContent.setVisibility(View.GONE);
        binding.detailLoading.setVisibility(View.VISIBLE);
        binding.detailProgress.setVisibility(View.GONE);
        binding.detailMessage.setText(message);
        binding.retryDetail.setVisibility(uid == null || uid.trim().isEmpty()
                || message == R.string.admin_user_detail_not_found ? View.GONE : View.VISIBLE);
    }

    private void confirmToggleLock() {
        if (account == null || actionBusy) {
            return;
        }
        boolean locked = !account.locked;
        int title = locked ? R.string.admin_user_lock_confirm_title
                : R.string.admin_user_unlock_confirm_title;
        int message = locked ? R.string.admin_user_lock_confirm_message
                : R.string.admin_user_unlock_confirm_message;
        int action = locked ? R.string.admin_user_lock : R.string.admin_user_unlock;
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(getString(message, account.fullName))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(action, (dialog, which) -> setLocked(locked))
                .show();
    }

    private void setLocked(boolean locked) {
        if (actionBusy || account == null) {
            return;
        }
        setActionBusy(true);
        repository.setLocked(account.uid, locked).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            setActionBusy(false);
            if (!task.isSuccessful()) {
                Toast.makeText(this, actionError(task.getException()), Toast.LENGTH_LONG).show();
                renderAccount();
                return;
            }
            Toast.makeText(this, R.string.admin_user_action_done, Toast.LENGTH_SHORT).show();
            loadAccount();
        });
    }

    private void confirmDelete() {
        if (account == null || actionBusy) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_user_delete_confirm_title)
                .setMessage(getString(R.string.admin_user_delete_confirm_message,
                        account.fullName + " (" + account.email + ")"))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, (dialog, which) -> deleteAccount())
                .show();
    }

    private void deleteAccount() {
        if (actionBusy || account == null) {
            return;
        }
        setActionBusy(true);
        repository.delete(account.uid).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            setActionBusy(false);
            if (!task.isSuccessful()) {
                Toast.makeText(this, actionError(task.getException()), Toast.LENGTH_LONG).show();
                renderAccount();
                return;
            }
            Toast.makeText(this, R.string.admin_user_delete_done, Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void setActionBusy(boolean busy) {
        actionBusy = busy;
        binding.toggleLockButton.setEnabled(!busy);
        binding.deleteButton.setEnabled(!busy);
        if (busy) {
            binding.detailMessage.setText(R.string.admin_user_action_loading);
            binding.detailProgress.setVisibility(View.VISIBLE);
            binding.retryDetail.setVisibility(View.GONE);
            binding.detailLoading.setVisibility(View.VISIBLE);
        } else {
            binding.detailLoading.setVisibility(View.GONE);
        }
    }

    private String actionError(Exception failure) {
        return failure == null || failure.getMessage() == null || failure.getMessage().trim().isEmpty()
                ? getString(R.string.admin_user_action_failed) : failure.getMessage();
    }
}
