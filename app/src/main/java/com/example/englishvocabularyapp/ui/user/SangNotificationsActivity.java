package com.example.englishvocabularyapp.ui.user;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivitySangNotificationsBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class SangNotificationsActivity extends SangActivity {
    private static final String PROFILE_SETTINGS = "profile_reminder_settings";
    private static final String TIME_PICKER = "reminder_time_picker";
    private static final String REMINDER_PREF_ID = "reminder";
    private SharedPreferences prefs;
    private int hour = 19, minute;
    private TextView clock;
    private TextView status;
    private MaterialSwitch enabled;
    private MaterialButton permissionSettings;
    private MaterialButton exactAlarmSettings;
    private MaterialButton editTimeButton;
    private boolean bindingSwitch;
    private boolean reminderSettingsSynced;
    private boolean profileSettings;
    private ListenerRegistration listener;
    private LearningData reminderData;
    private String uid;
    private ActivitySangNotificationsBinding ui;
    private VocabularyStore store;
    private boolean showUnreadOnly;
    private final Runnable refreshInboxListener = this::renderInbox;
    private final Runnable refreshReminderSettings = this::syncReminderFromCloud;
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
        reminderData = LearningData.get(this);
        syncReminderFromCloud();

        if (profileSettings) {
            if (reminderData != null) reminderData.observe(refreshReminderSettings);
            setupReminderSettings();
            return;
        }
        setupInbox();
    }

    private void setupInbox() {
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        ui = ActivitySangNotificationsBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(ui.headerBar, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });

        store = new VocabularyStore(this);
        ui.btnBack.setOnClickListener(v -> finish());
        ui.btnReminderSettings.setOnClickListener(v -> startActivity(settingsIntent(this)));
        ui.btnClearAll.setOnClickListener(v -> confirmClearAll());
        ui.tvMarkAllRead.setOnClickListener(v -> {
            NotificationInbox.markAllRead(this, uid);
            renderInbox();
        });
        ui.chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            showUnreadOnly = checkedIds.contains(R.id.chipUnread);
            renderInbox();
        });

        listener = CatalogRepository.watch(this, () -> {
            trackCatalog(this, uid);
            syncAndRender();
        });
        syncAndRender();
    }

    private void syncAndRender() {
        if (ui == null || store == null || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        store.reload();
        trackCatalog(this, uid);
        NotificationInbox.syncDaily(this, uid, store);
        renderInbox();
    }

    private void renderInbox() {
        if (ui == null) return;
        List<NotificationInbox.Item> all = NotificationInbox.list(this, uid);
        int unreadTotal = 0;
        List<NotificationInbox.Item> visible = new ArrayList<>();
        for (NotificationInbox.Item item : all) {
            if (!item.read) unreadTotal++;
            if (!showUnreadOnly || !item.read) visible.add(item);
        }

        ui.chipAll.setText("Tất cả (" + all.size() + ")");
        ui.chipUnread.setText("Chưa xem (" + unreadTotal + ")");
        ui.tvMarkAllRead.setVisibility(unreadTotal > 0 ? View.VISIBLE : View.GONE);
        ui.btnClearAll.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);

        ui.layoutNotifications.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (NotificationInbox.Item item : visible) {
            View row = inflater.inflate(R.layout.item_notification, ui.layoutNotifications, false);
            MaterialCardView card = row.findViewById(R.id.cardNotifItem);
            ImageView icon = row.findViewById(R.id.ivNotifIcon);
            View dot = row.findViewById(R.id.dotUnread);
            TextView title = row.findViewById(R.id.tvNotifTitle);
            TextView message = row.findViewById(R.id.tvNotifMessage);
            TextView time = row.findViewById(R.id.tvNotifTime);
            TextView toggleRead = row.findViewById(R.id.tvNotifToggleRead);
            ImageButton deleteBtn = row.findViewById(R.id.btnDeleteNotif);

            applyTypeIcon(icon, item.type);
            title.setText(item.title);
            message.setText(item.message);
            time.setText(NotificationInbox.formatTime(item.timestamp));

            if (item.read) {
                card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface));
                card.setStrokeColor(ContextCompat.getColor(this, R.color.border));
                dot.setVisibility(View.GONE);
                title.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                toggleRead.setText("Đánh dấu chưa xem");
            } else {
                card.setCardBackgroundColor(0xFFF3F6FF);
                card.setStrokeColor(0xFFC9D4FF);
                dot.setVisibility(View.VISIBLE);
                title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                toggleRead.setText("Đánh dấu đã xem");
            }

            toggleRead.setOnClickListener(v -> {
                NotificationInbox.markRead(this, uid, item.id, !item.read);
                renderInbox();
            });

            deleteBtn.setOnClickListener(v -> {
                NotificationInbox.delete(this, uid, item.id);
                renderInbox();
            });

            card.setOnClickListener(v -> {
                if (!item.read) {
                    NotificationInbox.markRead(this, uid, item.id, true);
                }
                openTarget(item.type);
                renderInbox();
            });

            ui.layoutNotifications.addView(row);
        }

        boolean isEmpty = visible.isEmpty();
        ui.layoutEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (isEmpty) {
            ui.tvEmptyTitle.setText(showUnreadOnly ? "Không còn thông báo chưa xem" : "Chưa có thông báo nào");
            ui.tvEmptySubtitle.setText(showUnreadOnly
                    ? "Bạn đã xem hết tất cả thông báo rồi."
                    : "Thông báo ôn tập, mục tiêu, chuỗi học và chủ đề mới sẽ xuất hiện tại đây.");
        }
    }

    private void applyTypeIcon(ImageView icon, String type) {
        switch (type) {
            case NotificationInbox.TYPE_GOAL:
                icon.setImageResource(R.drawable.ic_fire);
                icon.setBackgroundResource(R.drawable.bg_peach);
                icon.clearColorFilter();
                break;
            case NotificationInbox.TYPE_TOPIC:
                icon.setImageResource(R.drawable.ic_book);
                icon.setBackgroundResource(R.drawable.bg_tint);
                icon.setColorFilter(ContextCompat.getColor(this, R.color.primary));
                break;
            case NotificationInbox.TYPE_WOTD:
                icon.setImageResource(R.drawable.ic_star);
                icon.setBackgroundResource(R.drawable.bg_mint);
                icon.setColorFilter(ContextCompat.getColor(this, R.color.secondary));
                break;
            default:
                icon.setImageResource(R.drawable.ic_calendar);
                icon.setBackgroundResource(R.drawable.bg_tint);
                icon.setColorFilter(ContextCompat.getColor(this, R.color.primary));
                break;
        }
    }

    private void openTarget(String type) {
        switch (type) {
            case NotificationInbox.TYPE_DUE:
                startActivity(VocabularyReviewActivity.intent(this, VocabularyReviewActivity.MODE_DUE));
                break;
            case NotificationInbox.TYPE_GOAL:
                startActivity(new Intent(this, SangProgressActivity.class));
                break;
            case NotificationInbox.TYPE_TOPIC:
                startActivity(new Intent(this, TopicsActivity.class));
                break;
            case NotificationInbox.TYPE_WOTD:
                startActivity(DailyVocabularyActivity.intent(this));
                break;
            default:
                break;
        }
    }

    private void confirmClearAll() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Xóa tất cả thông báo?")
                .setMessage("Toàn bộ thông báo trong hộp thư sẽ bị xóa.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", (d, w) -> {
                    NotificationInbox.deleteAll(this, uid);
                    renderInbox();
                })
                .show();
    }

    private void setupReminderSettings() {
        screen(getString(R.string.reminders_title));
        LinearLayout reminders = section(getString(R.string.sang_reminder_schedule), R.color.peach, R.drawable.art_target);
        enabled = new MaterialSwitch(this);
        enabled.setText(R.string.sang_reminder_daily);
        enabled.setMinHeight(dp(48));
        enabled.setChecked(false);
        enabled.setEnabled(false);
        reminders.addView(enabled, new LinearLayout.LayoutParams(-1, -2));
        clock = badge(reminders, "", R.drawable.bg_surface, R.color.warning);
        status = text(reminders, "");
        editTimeButton = button(reminders, getString(R.string.sang_reminder_edit_time), true, this::chooseTime);
        editTimeButton.setEnabled(false);
        permissionSettings = button(reminders, getString(R.string.sang_reminder_open_permissions),
                false, this::openNotificationSettings);
        exactAlarmSettings = button(reminders, "Cho phép nhắc đúng giờ",
                false, this::openExactAlarmSettings);
        enabled.setOnCheckedChangeListener((view, on) -> {
            if (bindingSwitch) return;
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
    }

    @Override protected void onResume() {
        super.onResume();
        if (profileSettings) {
            if (reminderData != null) reminderData.observe(refreshReminderSettings);
            syncReminderFromCloud();
            if (enabled != null) updateDisplay();
        } else {
            if (store != null) store.data.observe(refreshInboxListener);
            syncAndRender();
        }
    }

    @Override protected void onPause() {
        if (profileSettings && reminderData != null) {
            reminderData.remove(refreshReminderSettings);
        }
        if (store != null) store.data.remove(refreshInboxListener);
        super.onPause();
    }

    private void syncReminderFromCloud() {
        LearningData data = reminderData;
        if (data == null || !data.isSynced(LearningData.PREFERENCES)) return;
        String prefKey = LearningData.key(LearningData.PREFERENCES, REMINDER_PREF_ID);
        java.util.Map<String, Object> row = data.get(prefKey);
        boolean cloudEnabled = row != null && Boolean.TRUE.equals(row.get("enabled"));
        if (row != null) {
            Object hourVal = row.get("hour");
            Object minuteVal = row.get("minute");
            if (hourVal instanceof Number) hour = ((Number) hourVal).intValue();
            if (minuteVal instanceof Number) minute = ((Number) minuteVal).intValue();
        } else {
            hour = 19;
            minute = 0;
        }
        prefs.edit()
                .putString("uid", uid)
                .putBoolean("enabled", cloudEnabled)
                .putInt("hour", hour)
                .putInt("minute", minute)
                .apply();
        if (enabled != null) {
            bindingSwitch = true;
            enabled.setChecked(cloudEnabled);
            enabled.setEnabled(true);
            bindingSwitch = false;
        }
        if (editTimeButton != null) editTimeButton.setEnabled(true);
        reminderSettingsSynced = true;
        SangReminderReceiver.schedule(this);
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
        boolean exactAllowed = SangReminderReceiver.canScheduleExactAlarms(this);
        if (!allowed) {
            status.setText(R.string.sang_reminder_blocked);
        } else if (enabled.isChecked() && !exactAllowed) {
            status.setText("Đã bật; Android có thể trì hoãn giờ nhắc.");
        } else {
            status.setText(enabled.isChecked()
                    ? R.string.sang_reminder_on : R.string.sang_reminder_off);
        }
        permissionSettings.setVisibility(allowed ? View.GONE : View.VISIBLE);
        exactAlarmSettings.setVisibility(enabled.isChecked() && !exactAllowed
                ? View.VISIBLE : View.GONE);
    }

    private void changeReminder(boolean on) {
        if (!reminderSettingsSynced) return;
        bindingSwitch = true;
        enabled.setChecked(on);
        bindingSwitch = false;
        prefs.edit().putString("uid", uid)
                .putBoolean("enabled", on)
                .putInt("hour", hour)
                .putInt("minute", minute)
                .putInt("changeVersion", prefs.getInt("changeVersion", 0) + 1)
                .apply();
        LearningData data = reminderData;
        if (data != null) {
            data.put(LearningData.key(LearningData.PREFERENCES, REMINDER_PREF_ID),
                    LearningData.fields("enabled", on, "hour", (long) hour, "minute", (long) minute));
        }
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

    private void openExactAlarmSettings() {
        Intent intent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName()))
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null));
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException error) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        }
    }

    static void trackCatalog(Context context, String uid) {
        NotificationInbox.trackCatalog(context, uid);
    }

    @Override protected void onDestroy() {
        if (listener != null) listener.remove();
        super.onDestroy();
    }
}
