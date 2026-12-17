package com.example.englishvocabularyapp;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.example.englishvocabularyapp.ui.analytics.DailyActivityAnalytics;
import com.example.englishvocabularyapp.ui.user.LearningData;
import com.google.firebase.auth.FirebaseAuth;

public final class EnglishVocabularyApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseAuth.getInstance().addAuthStateListener(auth ->
                LearningData.checkAccount(auth.getUid()));
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle state) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
            }

            @Override
            public void onActivityResumed(Activity activity) {
                DailyActivityAnalytics.record(activity);
            }

            @Override
            public void onActivityPaused(Activity activity) {
            }

            @Override
            public void onActivityStopped(Activity activity) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle state) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
            }
        });
    }
}
