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
        BottomNavigationView bar = source.findViewById(R.id.bottomNav);
        bar.setSelectedItemId(currentItem);
        bar.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == currentItem) {
                return true;
            }
            if (id == R.id.nav_home) {
                open(source, UserHomeActivity.class);
            } else if (id == R.id.nav_study) {
                open(source, StudyActivity.class);
            } else if (id == R.id.nav_practice) {
                open(source, PracticeActivity.class);
            } else if (id == R.id.nav_profile) {
                open(source, ProfileActivity.class);
            } else {
                return false;
            }
            if (currentItem != R.id.nav_home && id != R.id.nav_profile) {
                source.finish();
            }
            return false;
        });
    }

    static void open(Activity source, Class<? extends Activity> target) {
        Intent intent = new Intent(source, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        boolean backward = source instanceof ProfileActivity || target == UserHomeActivity.class
                || (source instanceof PracticeActivity && target == StudyActivity.class);
        ActivityOptions options = ActivityOptions.makeCustomAnimation(source,
                backward ? R.anim.screen_return : R.anim.screen_enter,
                backward ? R.anim.screen_close : R.anim.screen_exit);
        source.startActivity(intent, options.toBundle());
    }
}
