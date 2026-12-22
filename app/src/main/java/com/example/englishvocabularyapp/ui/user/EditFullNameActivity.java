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
import com.example.englishvocabularyapp.databinding.ActivityEditFullNameBinding;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class EditFullNameActivity extends AppCompatActivity {

    public static final String EXTRA_CURRENT_FULL_NAME = "extra_current_full_name";

    private ActivityEditFullNameBinding binding;
    private FirebaseManager firebaseManager;
    private String currentFullName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityEditFullNameBinding.inflate(getLayoutInflater());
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

        ViewCompat.setOnApplyWindowInsetsListener(binding.editFullNameRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        String extra = getIntent().getStringExtra(EXTRA_CURRENT_FULL_NAME);
        currentFullName = extra != null ? extra : "";
        binding.etFullName.setText(currentFullName);
        if (!TextUtils.isEmpty(currentFullName)) {
            binding.etFullName.setSelection(currentFullName.length());
        }

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSave.setOnClickListener(v -> saveFullName());
    }

    private void saveFullName() {
        binding.tilFullName.setError(null);
        String newName = binding.etFullName.getText() != null
                ? binding.etFullName.getText().toString().trim()
                : "";

        if (TextUtils.isEmpty(newName) || newName.length() < 2 || newName.length() > 120) {
            binding.tilFullName.setError(getString(R.string.edit_full_name_invalid));
            binding.etFullName.requestFocus();
            return;
        }

        if (newName.equals(currentFullName)) {
            Toast.makeText(this, R.string.edit_full_name_unchanged, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String uid = firebaseManager.getCurrentUid();
        if (uid == null) {
            Toast.makeText(this, R.string.edit_profile_session_invalid, Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        firebaseManager.getUsersRef().document(uid)
                .update(Constants.FIELD_FULL_NAME, newName)
                .addOnSuccessListener(unused -> {
                    setLoading(false);
                    Toast.makeText(this, R.string.edit_full_name_success, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, getString(R.string.edit_full_name_error, e.getMessage()), Toast.LENGTH_SHORT).show();
                });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSave.setText(loading ? "" : getString(R.string.btn_save_changes));
        binding.btnSave.setEnabled(!loading);
        binding.btnBack.setEnabled(!loading);
    }
}
