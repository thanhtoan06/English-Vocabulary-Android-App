package com.example.englishvocabularyapp.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityLoginBinding;
import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.ui.admin.AdminStatsActivity;
import com.example.englishvocabularyapp.ui.user.UserHomeActivity;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private FirebaseManager firebaseManager;

    private final ActivityResultLauncher<Intent> registerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String registeredEmail = result.getData().getStringExtra(RegisterActivity.EXTRA_REGISTERED_EMAIL);
                    if (!TextUtils.isEmpty(registeredEmail)) {
                        binding.etIdentifier.setText(registeredEmail);
                        binding.etPassword.requestFocus();
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.loginRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    v.getPaddingLeft(),
                    systemBars.top + 40,
                    v.getPaddingRight(),
                    systemBars.bottom + 28
            );
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();

        binding.btnLogin.setOnClickListener(v -> handleLogin());
        binding.tvRegisterLink.setOnClickListener(v ->
                registerLauncher.launch(new Intent(this, RegisterActivity.class)));
        binding.tvForgotPassword.setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
    }

    private void handleLogin() {
        binding.tilIdentifier.setError(null);
        binding.tilPassword.setError(null);

        String identifier = binding.etIdentifier.getText() != null
                ? binding.etIdentifier.getText().toString().trim()
                : "";
        String password = binding.etPassword.getText() != null
                ? binding.etPassword.getText().toString().trim()
                : "";

        if (TextUtils.isEmpty(identifier)) {
            binding.tilIdentifier.setError(getString(R.string.auth_enter_identifier));
            Toast.makeText(this, R.string.auth_enter_identifier, Toast.LENGTH_SHORT).show();
            binding.etIdentifier.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError(getString(R.string.auth_enter_password));
            Toast.makeText(this, R.string.auth_enter_password, Toast.LENGTH_SHORT).show();
            binding.etPassword.requestFocus();
            return;
        }

        setLoading(true);

        if (Patterns.EMAIL_ADDRESS.matcher(identifier).matches()) {
            signInWithEmail(identifier.toLowerCase(Locale.ROOT), password);
            return;
        }

        firebaseManager.getUsersRef()
                .whereEqualTo(Constants.FIELD_USERNAME, identifier.toLowerCase(Locale.ROOT))
                .limit(1)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot.isEmpty()) {
                        setLoading(false);
                        binding.tilIdentifier.setError(getString(R.string.auth_identifier_no_match));
                        Toast.makeText(this, R.string.auth_account_not_found, Toast.LENGTH_SHORT).show();
                        binding.etIdentifier.requestFocus();
                        return;
                    }
                    DocumentSnapshot doc = querySnapshot.getDocuments().get(0);
                    User user = doc.toObject(User.class);
                    if (user == null || TextUtils.isEmpty(user.getEmail())) {
                        setLoading(false);
                        Toast.makeText(this, R.string.auth_account_data_invalid, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (user.isLocked()) {
                        setLoading(false);
                        Toast.makeText(this, R.string.auth_account_locked,
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    signInWithEmail(user.getEmail(), password);
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    Toast.makeText(this, getString(R.string.auth_connection_error, error.getMessage()),
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void signInWithEmail(String email, String password) {
        firebaseManager.getAuth().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        setLoading(false);
                        Toast.makeText(this, R.string.auth_login_failed, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    fetchRoleAndNavigate(firebaseUser.getUid());
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthInvalidUserException) {
                        if ("ERROR_USER_DISABLED".equals(
                                ((FirebaseAuthInvalidUserException) e).getErrorCode())) {
                            Toast.makeText(this, R.string.auth_account_locked,
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        binding.tilIdentifier.setError(getString(R.string.auth_account_not_found));
                        Toast.makeText(this, R.string.auth_account_not_found, Toast.LENGTH_SHORT).show();
                        binding.etIdentifier.requestFocus();
                    } else if (e instanceof FirebaseAuthInvalidCredentialsException) {
                        binding.tilPassword.setError(getString(R.string.auth_password_incorrect));
                        Toast.makeText(this, R.string.auth_password_incorrect, Toast.LENGTH_SHORT).show();
                        binding.etPassword.requestFocus();
                    } else {
                        Toast.makeText(this, getString(R.string.auth_sign_in_error, e.getMessage()),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void fetchRoleAndNavigate(String uid) {
        firebaseManager.getUsersRef().document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    setLoading(false);
                    if (!documentSnapshot.exists()) {
                        firebaseManager.getAuth().signOut();
                        Toast.makeText(this, R.string.auth_profile_not_found, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    User user = documentSnapshot.toObject(User.class);
                    if (user == null) {
                        firebaseManager.getAuth().signOut();
                        Toast.makeText(this, R.string.auth_account_data_read_error, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (user.isLocked()) {
                        firebaseManager.getAuth().signOut();
                        Toast.makeText(this, R.string.auth_account_locked, Toast.LENGTH_LONG).show();
                        return;
                    }

                    Toast.makeText(this, R.string.auth_login_success, Toast.LENGTH_SHORT).show();
                    Class<?> destination = Constants.ROLE_ADMIN.equalsIgnoreCase(user.getRole())
                            ? AdminStatsActivity.class
                            : UserHomeActivity.class;

                    Intent intent = new Intent(this, destination);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    firebaseManager.getAuth().signOut();
                    Toast.makeText(this, getString(R.string.auth_access_verification_failed, e.getMessage()),
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnLogin.setText(loading ? "" : getString(R.string.btn_login));
        binding.btnLogin.setEnabled(!loading);
        binding.tvRegisterLink.setEnabled(!loading);
        binding.tvForgotPassword.setEnabled(!loading);
    }
}
