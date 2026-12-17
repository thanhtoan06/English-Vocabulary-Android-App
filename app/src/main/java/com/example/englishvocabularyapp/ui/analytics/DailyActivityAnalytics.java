package com.example.englishvocabularyapp.ui.analytics;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.functions.FirebaseFunctions;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public final class DailyActivityAnalytics {
    private static final String TAG = "DailyActivityAnalytics";
    private static final String PREFERENCES = "daily_activity_analytics";
    private static final Set<String> IN_FLIGHT_UIDS =
            Collections.synchronizedSet(new HashSet<>());

    private DailyActivityAnalytics() {
    }

    public static void record(Context context) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        String uid = user.getUid();
        String today = today();
        SharedPreferences preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        if (today.equals(preferences.getString(uid, null)) || !IN_FLIGHT_UIDS.add(uid)) {
            return;
        }

        FirebaseFunctions.getInstance().getHttpsCallable("recordDailyActiveUser").call()
                .addOnSuccessListener(result -> {
                    Object data = result.getData();
                    if (!(data instanceof Map)) {
                        Log.e(TAG, "Daily activity response has an invalid format.");
                        return;
                    }
                    Object activeDate = ((Map<?, ?>) data).get("date");
                    if (!(activeDate instanceof String)) {
                        Log.e(TAG, "Daily activity response is missing its date.");
                        return;
                    }
                    preferences.edit().putString(uid, (String) activeDate).apply();
                })
                .addOnFailureListener(error ->
                        Log.e(TAG, "Could not record daily account activity.", error))
                .addOnCompleteListener(task -> IN_FLIGHT_UIDS.remove(uid));
    }

    private static String today() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return format.format(new Date());
    }
}
