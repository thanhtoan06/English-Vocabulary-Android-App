package com.example.englishvocabularyapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.models.User;
import com.example.englishvocabularyapp.ui.admin.AdminStatsActivity;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.ui.user.UserHomeActivity;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends AppCompatActivity {

    private FirebaseManager firebaseManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseManager = FirebaseManager.getInstance();
        routeSession();
    }

    private void routeSession() {
        FirebaseUser currentUser = firebaseManager.getCurrentUser();
        if (currentUser == null) {
            navigateTo(LoginActivity.class);
            return;
        }

        firebaseManager.getUsersRef().document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!documentSnapshot.exists()) {
                        firebaseManager.getAuth().signOut();
                        navigateTo(LoginActivity.class);
                        return;
                    }

                    User user = documentSnapshot.toObject(User.class);
                    if (user == null || user.isLocked()) {
                        firebaseManager.getAuth().signOut();
                        if (user != null && user.isLocked()) {
                            Toast.makeText(this, "Tài khoản của bạn đã bị khóa bởi quản trị viên", Toast.LENGTH_LONG).show();
                        }
                        navigateTo(LoginActivity.class);
                        return;
                    }

                    if (Constants.ROLE_ADMIN.equalsIgnoreCase(user.getRole())) {
                        navigateTo(AdminStatsActivity.class);
                    } else {
                        navigateTo(UserHomeActivity.class);
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Không thể kết nối máy chủ, vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
                    navigateTo(LoginActivity.class);
                });
    }

    private void navigateTo(Class<?> targetActivity) {
        Intent intent = new Intent(this, targetActivity);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
