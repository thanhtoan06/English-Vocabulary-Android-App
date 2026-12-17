package com.example.englishvocabularyapp.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityAdminUsersBinding;
import com.example.englishvocabularyapp.databinding.ItemAdminUserBinding;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.FirebaseFirestoreException.Code;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminUsersActivity extends AppCompatActivity {
    private final AdminUserRepository repository = new AdminUserRepository();
    private ActivityAdminUsersBinding binding;
    private List<AdminUserRepository.Account> users;
    private boolean loading;
    private String loadError;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminUsersBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            boolean typing = insets.isVisible(WindowInsetsCompat.Type.ime());
            binding.headerBar.setVisibility(typing ? View.GONE : View.VISIBLE);
            root.setPadding(bars.left, typing ? bars.top : 0, bars.right, bars.bottom);
            binding.bottomNav.getRoot().setVisibility(typing ? View.GONE : View.VISIBLE);
            return insets;
        });

        binding.bottomNav.getRoot().setSelectedItemId(R.id.nav_admin_users);
        binding.bottomNav.getRoot().setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_admin_users) {
                return true;
            }
            if (id == R.id.nav_admin_content) {
                finish();
                return false;
            }
            openAdminSection(id);
            return false;
        });

        binding.userSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderUsers();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.userSearch.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) {
                return false;
            }
            binding.userSearch.clearFocus();
            WindowCompat.getInsetsController(getWindow(), binding.getRoot())
                    .hide(WindowInsetsCompat.Type.ime());
            return true;
        });
        binding.btnLogout.setOnClickListener(view -> logout());
        binding.retryUsers.setOnClickListener(view -> loadUsers());
        loadUsers();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            loadUsers();
        }
    }

    private void openAdminSection(int section) {
        Intent intent = new Intent(this, AdminHomeActivity.class);
        intent.putExtra(AdminHomeActivity.EXTRA_ADMIN_SECTION, section);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    private void logout() {
        FirebaseManager.getInstance().getAuth().signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void loadUsers() {
        if (loading) {
            return;
        }
        loading = true;
        loadError = null;
        renderUsers();
        repository.loadUsers().addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            loading = false;
            if (!task.isSuccessful()) {
                Code code = task.getException() instanceof FirebaseFirestoreException
                        ? ((FirebaseFirestoreException) task.getException()).getCode() : Code.UNKNOWN;
                loadError = getString(code == Code.PERMISSION_DENIED
                        ? R.string.admin_users_access_denied : R.string.admin_users_load_error);
                users = null;
            } else {
                users = AdminUserRepository.learners(task.getResult());
                users.sort((first, second) -> first.fullName.compareToIgnoreCase(second.fullName));
            }
            renderUsers();
        });
    }

    private void renderUsers() {
        if (binding == null) {
            return;
        }
        boolean waiting = loading;
        binding.usersLoading.setVisibility(waiting ? View.VISIBLE : View.GONE);
        binding.userLoadingText.setText(R.string.admin_users_loading);
        binding.retryUsers.setVisibility(loadError == null ? View.GONE : View.VISIBLE);
        if (waiting) {
            binding.adminUserRows.setVisibility(View.GONE);
            binding.usersEmpty.setVisibility(View.GONE);
            return;
        }
        if (loadError != null) {
            binding.adminUserRows.setVisibility(View.GONE);
            binding.usersEmpty.setVisibility(View.VISIBLE);
            binding.usersEmptyText.setText(loadError);
            return;
        }

        List<AdminUserRepository.Account> all = users == null
                ? new ArrayList<>() : users;
        String query = binding.userSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<AdminUserRepository.Account> matches = new ArrayList<>();
        for (AdminUserRepository.Account account : all) {
            if (account.fullName.toLowerCase(Locale.ROOT).contains(query)
                    || account.email.toLowerCase(Locale.ROOT).contains(query)) {
                matches.add(account);
            }
        }
        binding.userCount.setText(getString(R.string.admin_users_count, matches.size(), all.size()));
        boolean empty = matches.isEmpty();
        binding.usersEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.usersEmptyText.setText(query.isEmpty() ? R.string.admin_users_empty
                : R.string.admin_users_search_empty);
        binding.adminUserRows.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.adminUserRows.setAdapter(new ArrayAdapter<AdminUserRepository.Account>(
                this, R.layout.item_admin_user, matches) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                ItemAdminUserBinding row = recycled == null
                        ? ItemAdminUserBinding.inflate(getLayoutInflater(), parent, false)
                        : ItemAdminUserBinding.bind(recycled);
                AdminUserRepository.Account account = matches.get(position);
                row.userName.setText(account.fullName);
                row.userEmail.setText(account.email);
                android.graphics.Bitmap avatar = ImageUtils.base64ToBitmap(account.avatarBase64);
                row.userAvatar.setImageTintList(null);
                if (avatar == null) {
                    row.userAvatar.setImageResource(R.drawable.ic_nav_profile);
                    row.userAvatar.setImageTintList(android.content.res.ColorStateList.valueOf(
                            getColor(R.color.primary)));
                } else {
                    row.userAvatar.setImageBitmap(avatar);
                }
                row.userDetails.setOnClickListener(view -> {
                    Intent intent = new Intent(this, AdminUserDetailActivity.class);
                    intent.putExtra(AdminUserDetailActivity.EXTRA_USER_UID, account.uid);
                    startActivity(intent);
                });
                return row.getRoot();
            }
        });
    }

}
