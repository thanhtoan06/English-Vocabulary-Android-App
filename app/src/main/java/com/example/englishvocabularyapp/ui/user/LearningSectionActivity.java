package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.example.englishvocabularyapp.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

abstract class LearningSectionActivity extends AppCompatActivity {
    LinearLayout body;

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    void screen(String title, @androidx.annotation.LayoutRes int layout) {
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(layout);
        body = findViewById(R.id.sectionBody);
        View root = findViewById(R.id.sectionRoot);
        View header = findViewById(R.id.sectionHeader);
        View bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setVisibility(View.GONE);
        int initialTop = header.getPaddingTop();
        new WindowInsetsControllerCompat(getWindow(), root).setAppearanceLightStatusBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            header.setPadding(header.getPaddingLeft(), initialTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            return insets;
        });
        ((TextView) findViewById(R.id.sectionTitle)).setText(title);
        View back = findViewById(R.id.sectionBack);
        back.setVisibility(View.VISIBLE);
        back.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
    }

    void showNotice(String title, String message, @androidx.annotation.ColorRes int background) {
        MaterialCardView card = body.findViewById(R.id.sectionNotice);
        card.setCardBackgroundColor(getColor(background));
        TextView heading = card.findViewById(R.id.noticeTitle);
        heading.setText(title);
        ViewCompat.setAccessibilityHeading(heading, true);
        TextView description = card.findViewById(R.id.noticeMessage);
        description.setText(message);
        card.setVisibility(View.VISIBLE);
    }

    void showAction(@androidx.annotation.IdRes int id, String label, Runnable action) {
        MaterialButton button = body.findViewById(id);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        button.setVisibility(View.VISIBLE);
    }

    void open(Class<?> activity) { startActivity(new Intent(this, activity)); }
    void message(String value) { Toast.makeText(this, value, Toast.LENGTH_SHORT).show(); }
}
