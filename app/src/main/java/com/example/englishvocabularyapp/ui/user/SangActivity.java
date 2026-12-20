package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.widget.*;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.example.englishvocabularyapp.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import androidx.appcompat.view.ContextThemeWrapper;

abstract class SangActivity extends AppCompatActivity {
    LinearLayout body;

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    void screen(String title) {
        screen(title, true, false);
    }

    void screen(String title, boolean showBack) {
        screen(title, showBack, false);
    }

    void screen(String title, boolean showBack, boolean showBottomNav) {
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sang_shell);
        body = findViewById(R.id.sangBody);
        View root = findViewById(R.id.sangRoot);
        View header = findViewById(R.id.sangHeader);
        View bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setVisibility(showBottomNav ? View.VISIBLE : View.GONE);
        int initialTop = header.getPaddingTop();
        new WindowInsetsControllerCompat(getWindow(), root).setAppearanceLightStatusBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            boolean keyboardVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            int navVisibility = showBottomNav && !keyboardVisible ? View.VISIBLE : View.GONE;
            if (bottomNav.getVisibility() != navVisibility) bottomNav.setVisibility(navVisibility);
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            header.setPadding(header.getPaddingLeft(), initialTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            return insets;
        });
        ((TextView) findViewById(R.id.sangTitle)).setText(title);
        View back = findViewById(R.id.sangBack);
        back.setVisibility(showBack ? View.VISIBLE : View.GONE);
        back.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        if (showBottomNav) TabNavigation.bind(this, activeTab(), this::navigateFromSection);
    }

    int activeTab() { return R.id.nav_exam; }

    void navigateFromSection(Runnable navigate) { navigate.run(); }

    void title(String value) {
        title(body, value);
    }

    void title(LinearLayout parent, String value) {
        TextView heading = text(parent, value);
        heading.setTextSize(20);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setTextColor(getColor(R.color.text_primary));
        ViewCompat.setAccessibilityHeading(heading, true);
    }
    TextView text(String value) {
        return text(body, value);
    }

    TextView text(LinearLayout parent, String value) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(16);
        view.setTextColor(getColor(R.color.text_secondary));
        view.setPadding(0, dp(8), 0, dp(8));
        parent.addView(view);
        return view;
    }

    MaterialButton button(String label, Runnable action) {
        return button(body, label, false, action);
    }

    MaterialButton primary(String label, Runnable action) {
        return button(body, label, true, action);
    }

    MaterialButton button(LinearLayout parent, String label, boolean primary, Runnable action) {
        int layout = primary ? R.layout.item_sang_primary_button : R.layout.item_sang_button;
        MaterialButton button = (MaterialButton) getLayoutInflater().inflate(layout, parent, false);
        button.setText(label);
        button.setOnClickListener(v -> action.run());
        parent.addView(button);
        return button;
    }

    void actionCard(int icon, String title, String detail, Runnable action) {
        actionCard(body, icon, title, detail, action);
    }

    void actionCard(LinearLayout parent, int icon, String title, String detail, Runnable action) {
        View card = getLayoutInflater().inflate(R.layout.item_sang_action, parent, false);
        ((ImageView) card.findViewById(R.id.sangActionIcon)).setImageResource(icon);
        ((TextView) card.findViewById(R.id.sangActionTitle)).setText(title);
        ((TextView) card.findViewById(R.id.sangActionDetail)).setText(detail);
        card.setOnClickListener(view -> action.run());
        parent.addView(card);
    }

    LinearLayout section(String heading) {
        return section(heading, R.color.surface);
    }

    LinearLayout section(String heading, int backgroundColor) {
        return section(heading, backgroundColor, 0);
    }

    LinearLayout section(String heading, int backgroundColor, int illustration) {
        MaterialCardView card = (MaterialCardView) getLayoutInflater().inflate(R.layout.item_sang_section, body, false);
        card.setCardBackgroundColor(getColor(backgroundColor));
        body.addView(card);
        LinearLayout content = card.findViewById(R.id.sangSectionContent);
        if (illustration == 0) {
            title(content, heading);
        } else {
            LinearLayout header = new LinearLayout(this);
            header.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout label = new LinearLayout(this);
            label.setOrientation(LinearLayout.VERTICAL);
            title(label, heading);
            header.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            ImageView icon = new ImageView(this);
            icon.setImageResource(illustration);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            header.addView(icon, new LinearLayout.LayoutParams(dp(56), dp(56)));
            content.addView(header, new LinearLayout.LayoutParams(-1, -2));
        }
        return content;
    }

    TextView badge(LinearLayout parent, String value, int background, int foreground) {
        TextView badge = text(parent, value);
        badge.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        badge.setPadding(dp(12), dp(6), dp(12), dp(6));
        badge.setBackgroundResource(background);
        badge.setTextColor(getColor(foreground));
        badge.setTypeface(null, android.graphics.Typeface.BOLD);
        badge.setTextSize(14);
        return badge;
    }

    TextInputEditText field(LinearLayout parent, String label) {
        TextInputLayout field = new TextInputLayout(
                new ContextThemeWrapper(this, R.style.AppInput));
        field.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        field.setHint(label);
        TextInputEditText input = new TextInputEditText(field.getContext());
        input.setSingleLine(true);
        field.addView(input, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(field, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    void open(Class<?> activity) { startActivity(new Intent(this, activity)); }
    void message(String value) { Toast.makeText(this, value, Toast.LENGTH_SHORT).show(); }
}
