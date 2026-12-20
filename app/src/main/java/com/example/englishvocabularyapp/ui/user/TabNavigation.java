package com.example.englishvocabularyapp.ui.user;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;

import com.example.englishvocabularyapp.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;

final class TabNavigation {
    private TabNavigation() {
    }

    static void bind(Activity source, int currentItem) {
        bind(source, currentItem, Runnable::run);
    }

    static void bind(Activity source, int currentItem, java.util.function.Consumer<Runnable> navigate) {
        BottomNavigationView bar = source.findViewById(R.id.bottomNav);
        bar.setSelectedItemId(currentItem);
        bar.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == currentItem) {
                return true;
            }
            Class<? extends Activity> target;
            if (id == R.id.nav_home) target = UserHomeActivity.class;
            else if (id == R.id.nav_study) target = StudyActivity.class;
            else if (id == R.id.nav_practice) target = PracticeActivity.class;
            else if (id == R.id.nav_profile) target = ProfileActivity.class;
            else if (id == R.id.nav_exam) target = SangHubActivity.class;
            else return false;
            navigate.accept(() -> {
                open(source, target);
                if (currentItem != R.id.nav_home && (currentItem == R.id.nav_exam
                        || (id != R.id.nav_profile && id != R.id.nav_exam))) source.finish();
            });
            return false;
        });
    }

    static void open(Activity source, Class<? extends Activity> target) {
        Intent intent = new Intent(source, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        ActivityOptions options = ActivityOptions.makeCustomAnimation(
                source, R.anim.tab_enter, R.anim.tab_exit);
        source.startActivity(intent, options.toBundle());
    }
}
