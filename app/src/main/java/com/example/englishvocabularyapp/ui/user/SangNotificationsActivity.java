package com.example.englishvocabularyapp.ui.user;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.view.View;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import android.widget.TextView;
import android.widget.LinearLayout;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.*;

public class SangNotificationsActivity extends SangActivity {
    private static final String PROFILE_SETTINGS = "profile_reminder_settings";
    private static final String TIME_PICKER = "reminder_time_picker";
    private SharedPreferences prefs;
    private int hour, minute;
    private TextView clock;
    private TextView status;
    private MaterialSwitch enabled;
    private MaterialButton permissionSettings;
    private boolean binding;
    private boolean profileSettings;
    private ListenerRegistration listener;
    private LinearLayout inbox;
    private String uid;
    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (enabled != null) changeReminder(granted && SangReminderReceiver.canDeliver(this));
            });

    static Intent settingsIntent(Context context) {
        return new Intent(context, SangNotificationsActivity.class).putExtra(PROFILE_SETTINGS, true);
    }

    @Override int activeTab() { return profileSettings ? R.id.nav_profile : R.id.nav_home; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        profileSettings = getIntent().getBooleanExtra(PROFILE_SETTINGS, false);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        prefs = SangReminderReceiver.settings(this);
        hour = prefs.getInt("hour", 19); minute = prefs.getInt("minute", 0);
        screen(profileSettings ? getString(R.string.reminders_title) : getString(R.string.sang_notifications_title));
        LinearLayout reminders = section(getString(R.string.sang_reminder_schedule), R.color.peach, R.drawable.art_target);
        enabled = new MaterialSwitch(this);
        enabled.setText(R.string.sang_reminder_daily);
        enabled.setMinHeight(dp(48));
        enabled.setChecked(prefs.getBoolean("enabled", false));
        reminders.addView(enabled, new LinearLayout.LayoutParams(-1, -2));
        clock = badge(reminders, "", R.drawable.bg_surface, R.color.warning);
        status = text(reminders, "");
        button(reminders, getString(R.string.sang_reminder_edit_time), true, this::chooseTime);
        permissionSettings = button(reminders, getString(R.string.sang_reminder_open_permissions),
                false, this::openNotificationSettings);
        enabled.setOnCheckedChangeListener((view, on) -> {
            if (binding) return;
            if (!on || SangReminderReceiver.canDeliver(this)) {
                changeReminder(on);
            } else {
                changeReminder(false);
                if (Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        && (!prefs.getBoolean("askedForPermission", false)
                        || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                    prefs.edit().putBoolean("askedForPermission", true).apply();
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else openNotificationSettings();
            }
        });
        MaterialTimePicker restored = (MaterialTimePicker) getSupportFragmentManager().findFragmentByTag(TIME_PICKER);
        if (restored != null) onTimeSelected(restored);
        updateDisplay();
        if (!profileSettings) {
            LinearLayout announcements = section("Chủ đề mới", R.color.primary_light);
            inbox = new LinearLayout(this);
            inbox.setOrientation(LinearLayout.VERTICAL);
            announcements.addView(inbox);
            renderCatalog();
            listener = CatalogRepository.watch(this, this::renderCatalog);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (enabled != null) updateDisplay();
    }

    private void chooseTime() {
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTitleText(R.string.sang_reminder_edit_time)
                .setTimeFormat(android.text.format.DateFormat.is24HourFormat(this)
                        ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(hour).setMinute(minute).build();
        onTimeSelected(picker);
        picker.show(getSupportFragmentManager(), TIME_PICKER);
    }

    private void onTimeSelected(MaterialTimePicker picker) {
        picker.addOnPositiveButtonClickListener(view -> {
            hour = picker.getHour();
            minute = picker.getMinute();
            changeReminder(enabled.isChecked());
        });
    }

    private void updateDisplay() {
        Calendar time = Calendar.getInstance();
        time.set(Calendar.HOUR_OF_DAY, hour);
        time.set(Calendar.MINUTE, minute);
        clock.setText(getString(R.string.sang_reminder_time_label,
                android.text.format.DateFormat.getTimeFormat(this).format(time.getTime())));
        boolean allowed = SangReminderReceiver.canDeliver(this);
        status.setText(!allowed ? R.string.sang_reminder_blocked
                : enabled.isChecked() ? R.string.sang_reminder_on : R.string.sang_reminder_off);
        permissionSettings.setVisibility(allowed ? View.GONE : View.VISIBLE);
    }

    private void changeReminder(boolean on) {
        binding = true;
        enabled.setChecked(on);
        binding = false;
        prefs.edit().putBoolean("enabled", on).putInt("hour", hour).putInt("minute", minute).apply();
        SangReminderReceiver.schedule(this);
        updateDisplay();
    }

    private void openNotificationSettings() {
        Intent intent;
        if (Build.VERSION.SDK_INT >= 26) {
            android.app.NotificationManager manager = getSystemService(android.app.NotificationManager.class);
            intent = new Intent(manager.areNotificationsEnabled()
                    ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS : Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID, SangReminderReceiver.CHANNEL);
        } else {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null));
        }
        try { startActivity(intent); }
        catch (android.content.ActivityNotFoundException error) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        }
    }

    static void trackCatalog(android.content.Context context, String uid) {
        LearningCatalog catalog = CatalogRepository.current();
        if (catalog == null || uid == null) return;
        SharedPreferences prefs = context.getSharedPreferences("sang_catalog_inbox", MODE_PRIVATE);
        if (!prefs.contains(uid + ":seen")) {
            prefs.edit().putStringSet(uid + ":seen", new HashSet<>(catalog.topics.keySet())).apply();
            return;
        }
        Set<String> seen = new HashSet<>(prefs.getStringSet(uid + ":seen", Collections.emptySet()));
        Set<String> news = new HashSet<>(prefs.getStringSet(uid + ":new", Collections.emptySet()));
        for (String id : catalog.topics.keySet()) if (seen.add(id)) news.add(id);
        prefs.edit().putStringSet(uid + ":seen", seen).putStringSet(uid + ":new", news).apply();
    }

    private void renderCatalog() {
        if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        trackCatalog(this, uid);
        LearningCatalog catalog = CatalogRepository.current();
        inbox.removeAllViews();
        SharedPreferences notifications = getSharedPreferences("sang_catalog_inbox", MODE_PRIVATE);
        Set<String> news = notifications.getStringSet(uid + ":new", Collections.emptySet());
        Set<String> read = new HashSet<>(notifications.getStringSet(uid + ":read", Collections.emptySet()));
        if (catalog != null) for (Map.Entry<String, String> topic : catalog.topics.entrySet()) {
            if (!news.contains(topic.getKey())) continue;
            actionCard(inbox, R.drawable.ic_book, topic.getValue(),
                    read.contains(topic.getKey()) ? "Mở kho chủ đề" : "Mới", () -> {
                read.add(topic.getKey());
                notifications.edit().putStringSet(uid + ":read", new HashSet<>(read)).apply();
                open(TopicsActivity.class);
                renderCatalog();
            });
        }
        if (inbox.getChildCount() == 0) {
            text(inbox, catalog == null ? "Đang tải danh mục…" : "Chưa có chủ đề mới.");
        }
    }

    @Override protected void onDestroy() { if (listener != null) listener.remove(); super.onDestroy(); }
}
