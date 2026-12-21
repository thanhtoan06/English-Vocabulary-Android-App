package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.ui.components.LearningWeekChart;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.core.view.ViewCompat;
import androidx.core.widget.TextViewCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ContentPersonalStatsBinding;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import org.json.JSONArray;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class LearningProgressActivity extends LearningSectionActivity {
    private static final List<String> REQUIRED_GROUPS = java.util.Arrays.asList(
            LearningData.PROGRESS, LearningData.PRACTICE, LearningData.EXAMS);
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private String uid;
    private VocabularyStore store;
    private boolean profileLoaded;
    private boolean profileAvailable;
    private boolean profileFromCache;
    private boolean dailyLoaded;
    private boolean dailyAvailable;
    private boolean dailyFromCache;
    private int goal = Constants.DEFAULT_DAILY_GOAL_MINUTES;
    private Map<String, Double> dailyMinutes = new HashMap<>();
    private Set<String> goalDates = new HashSet<>();
    private ListenerRegistration catalogWatch;
    private int loadGeneration;
    private int selectedYear;
    private int selectedMonth;
    private String selectedDateKey;
    private int weekOffset;
    private ContentPersonalStatsBinding binding;
    private LearningStatistics.Accuracy accuracy;
    private Set<String> completedDates = new HashSet<>();

    private final Runnable dataChanged = this::render;

    @Override int activeTab() { return R.id.nav_home; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseManager firebase = FirebaseManager.getInstance();
        uid = firebase.getCurrentUid();
        if (uid == null) { finish(); return; }
        Calendar today = Calendar.getInstance(ZONE);
        selectedYear = today.get(Calendar.YEAR);
        selectedMonth = today.get(Calendar.MONTH);
        selectedDateKey = StudyClock.date(today.getTimeInMillis());
        screen("Thống kê cá nhân", true, false);
        binding = ContentPersonalStatsBinding.inflate(getLayoutInflater(), body, true);
        if (state != null) {
            weekOffset = state.getInt("weekOffset", 0);
            selectedYear = state.getInt("selectedYear", selectedYear);
            selectedMonth = state.getInt("selectedMonth", selectedMonth);
            selectedDateKey = state.getString("selectedDateKey", selectedDateKey);
            binding.periodTabs.check(state.getInt("reportTab", R.id.weekTab));
        }
        binding.periodTabs.setOnCheckedChangeListener((group, id) -> renderReport());
        binding.streakPanel.setOnClickListener(view -> open(StreakActivity.class));
        store = new VocabularyStore(this);
        store.data.observe(dataChanged);
        catalogWatch = CatalogRepository.watch(this, () -> {
            store.reload();
            render();
        });
        render();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        if (binding != null) {
            state.putInt("weekOffset", weekOffset);
            state.putInt("selectedYear", selectedYear);
            state.putInt("selectedMonth", selectedMonth);
            state.putString("selectedDateKey", selectedDateKey);
            state.putInt("reportTab", binding.periodTabs.getCheckedRadioButtonId());
        }
        super.onSaveInstanceState(state);
    }

    @Override protected void onResume() {
        super.onResume();
        if (uid == null) return;
        if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        int generation = ++loadGeneration;
        FirebaseManager firebase = FirebaseManager.getInstance();
        loadProfile(firebase, generation);
        loadDailyStats(firebase, generation);
    }

    @Override protected void onDestroy() {
        if (store != null) store.data.remove(dataChanged);
        if (catalogWatch != null) catalogWatch.remove();
        super.onDestroy();
    }

    private void loadProfile(FirebaseManager firebase, int generation) {
        firebase.getFirestore().collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnCompleteListener(this, task -> {
                    if (!isCurrentAccount() || generation != loadGeneration) return;
                    profileLoaded = true;
                    profileAvailable = false;
                    profileFromCache = false;
                    if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                        profileFromCache = task.getResult().getMetadata().isFromCache();
                        Long configuredGoal = task.getResult().getLong("dailyGoalMinutes");
                        goal = configuredGoal != null
                                && (configuredGoal == 5 || configuredGoal == 15 || configuredGoal == 30)
                                ? configuredGoal.intValue() : Constants.DEFAULT_DAILY_GOAL_MINUTES;
                        profileAvailable = true;
                    }
                    render();
                });
    }

    private void loadDailyStats(FirebaseManager firebase, int generation) {
        firebase.getFirestore().collection(Constants.COLLECTION_DAILY_STATS)
                .whereEqualTo("uid", uid).get().addOnCompleteListener(this, task -> {
                    if (!isCurrentAccount() || generation != loadGeneration) return;
                    dailyLoaded = true;
                    dailyAvailable = task.isSuccessful() && task.getResult() != null;
                    dailyFromCache = dailyAvailable && task.getResult().getMetadata().isFromCache();
                    Map<String, Double> loadedMinutes = new HashMap<>();
                    Set<String> loadedGoalDates = new HashSet<>();
                    if (dailyAvailable) {
                        for (DocumentSnapshot row : task.getResult()) {
                            String date = row.getString("date");
                            if (date == null) continue;
                            Double minutes = row.getDouble("minutesLearned");
                            if (minutes != null && Double.isFinite(minutes) && minutes >= 0) {
                                loadedMinutes.put(date, minutes);
                            }
                            if (Boolean.TRUE.equals(row.getBoolean("goalMet"))) {
                                loadedGoalDates.add(date);
                            }
                        }
                    }
                    dailyMinutes = loadedMinutes;
                    goalDates = loadedGoalDates;
                    render();
                });
    }

    private boolean isCurrentAccount() {
        if (uid.equals(FirebaseManager.getInstance().getCurrentUid())) return true;
        finish();
        return false;
    }

    private void render() {
        if (binding == null || store == null) return;
        boolean ready = REQUIRED_GROUPS.stream().allMatch(store.data::hasSnapshot);
        boolean synced = REQUIRED_GROUPS.stream().allMatch(store.data::isSynced);
        List<Map<String, Object>> practice = ready
                ? store.data.list(LearningData.PRACTICE) : new ArrayList<>();
        JSONArray exams = ready ? VocabularyExamActivity.history(this, uid) : new JSONArray();
        accuracy = ready ? LearningStatistics.accuracy(exams, practice, null) : null;
        NumberFormat numbers = NumberFormat.getIntegerInstance();
        binding.totalMastered.setText(ready ? numbers.format(store.reviewed(true).size()) : "…");
        binding.totalPractice.setText(ready ? numbers.format(practice.size()) : "…");
        binding.totalExams.setText(ready ? numbers.format(exams.length()) : "…");

        long now = System.currentTimeMillis();
        String today = StudyClock.date(now);
        StreakManager.Result streak = dailyAvailable && profileAvailable
                ? StreakManager.calculate(dailyMinutes, goalDates, goal, now) : null;
        completedDates = streak != null ? streak.completedDates : goalDates;
        double todayMinutes = dailyMinutes.getOrDefault(today, 0.0);
        if (streak != null) {
            WordOfDayWidget.saveStats(this, uid, today, todayMinutes, goal,
                    streak.currentStreak, streak.todayCompleted);
        }
        String placeholder = dailyLoaded ? "—" : "…";
        String goalPlaceholder = dailyLoaded && profileLoaded ? "—" : "…";
        binding.totalTime.setText(dailyAvailable ? formatDuration(totalMinutes()) : placeholder);
        binding.studyDays.setText(dailyAvailable ? "Đã học " + numbers.format(activeDays()) + " ngày"
                : dailyLoaded ? "Chưa có dữ liệu" : "Đang tải thời gian học…");
        binding.goalDays.setVisibility(dailyAvailable ? View.VISIBLE : View.GONE);
        binding.goalDays.setText(numbers.format(completedDates.size()) + " ngày đạt mục tiêu");

        int percent = streak == null ? 0 : (int) Math.min(100, todayMinutes * 100 / goal);
        binding.todayRing.setProgressCompat(percent, false);
        binding.todayPercent.setText(streak == null ? goalPlaceholder : percent + "%");
        binding.todayTime.setText(streak == null ? goalPlaceholder
                : getString(R.string.widget_minutes, (int) todayMinutes, goal));
        boolean reached = streak != null && todayMinutes >= goal;
        binding.goalComplete.setVisibility(reached ? View.VISIBLE : View.GONE);
        binding.todayLabel.setText(reached ? R.string.streak_complete : R.string.personal_goal_today);
        binding.streakPanel.setVisibility(streak == null ? View.GONE : View.VISIBLE);
        if (streak != null) {
            binding.streakLabel.setText(streak.todayCompleted ? R.string.widget_kept : R.string.personal_streak);
            binding.streakCurrent.setText(getString(R.string.streak_duration, streak.currentStreak));
            binding.streakBest.setText(getString(R.string.streak_duration, streak.longestStreak));
        }

        binding.notices.removeAllViews();
        if (!ready) {
            notice(binding.notices, "Đang đồng bộ kết quả học tập…", false);
        } else if (!synced || dailyFromCache || profileFromCache) {
            notice(binding.notices, "Đang dùng dữ liệu trên thiết bị. Kết quả sẽ cập nhật khi có mạng.", false);
        }
        if (profileLoaded && !profileAvailable) {
            notice(binding.notices, "Chưa tải được mục tiêu cá nhân. Bạn vẫn có thể xem thời gian học.", true);
        }
        renderReport();
    }

    private void renderReport() {
        LinearLayout report = binding.report;
        report.removeAllViews();
        int tab = binding.periodTabs.getCheckedRadioButtonId();
        if (tab == R.id.accuracyTab) {
            renderAccuracy(report);
        } else if (!dailyAvailable) {
            notice(report, dailyLoaded ? "Chưa tải được thời gian học. Kiểm tra kết nối rồi thử lại."
                    : "Đang tải lịch sử học tập…", dailyLoaded);
            if (dailyLoaded) button(report, "Thử lại", false, () -> {
                dailyLoaded = false;
                loadDailyStats(FirebaseManager.getInstance(), loadGeneration);
                renderReport();
            });
        } else if (tab == R.id.monthTab) {
            renderMonth(report);
        } else {
            renderWeek(report);
        }
    }

    private void renderWeek(LinearLayout report) {
        Calendar now = Calendar.getInstance(ZONE);
        int today = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        Calendar monday = (Calendar) now.clone();
        monday.add(Calendar.DATE, -today + weekOffset * 7);
        Calendar day = (Calendar) monday.clone();
        double[] minutes = new double[7];
        double total = 0;
        int active = 0;
        for (int i = 0; i < minutes.length; i++) {
            if (weekOffset < 0 || i <= today) {
                minutes[i] = dailyMinutes.getOrDefault(StudyClock.date(day.getTimeInMillis()), 0.0);
            }
            total += minutes[i];
            if (minutes[i] > 0) active++;
            if (i < 6) day.add(Calendar.DATE, 1);
        }
        int minYear = earliestDataYear(now.get(Calendar.YEAR));
        Calendar priorSunday = (Calendar) monday.clone();
        priorSunday.add(Calendar.DATE, -1);
        String range = String.format(Locale.getDefault(), "%1$td/%1$tm – %2$td/%2$tm/%2$tY", monday, day);
        periodNavigation(report, range, "tuần", priorSunday.get(Calendar.YEAR) >= minYear,
                weekOffset < 0, () -> changeWeek(-1), () -> changeWeek(1), null);
        metrics(report, formatCompactDuration(total), "Tổng tuần",
                formatCompactDuration(total / 7), "TB 7 ngày", active + " / 7", "Ngày học");
        LearningWeekChart chart = new LearningWeekChart(this, minutes, profileAvailable ? goal : 0,
                weekOffset == 0 ? today : -1);
        report.addView(chart, new LinearLayout.LayoutParams(-1, dp(184)));
        if (profileAvailable) {
            TextView target = dashboardText(report, "Mục tiêu mỗi ngày · " + goal + " phút",
                    12, R.color.stats_muted, false);
            target.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_stats_goal_line, 0, 0, 0);
            target.setCompoundDrawablePadding(dp(8));
            target.setPadding(0, dp(8), 0, 0);
        }
        if (total == 0) {
            notice(report, weekOffset == 0 ? "Tuần này bạn chưa ghi nhận thời gian học."
                    : "Không có thời gian học trong tuần này.", false);
        }
    }

    private void changeWeek(int delta) {
        weekOffset = Math.min(0, weekOffset + delta);
        renderReport();
    }

    private void renderMonth(LinearLayout report) {
        Calendar now = Calendar.getInstance(ZONE);
        int year = now.get(Calendar.YEAR);
        int month = now.get(Calendar.MONTH);
        int minYear = earliestDataYear(year);
        boolean current = selectedYear == year && selectedMonth == month;
        String label = getString(R.string.streak_month, selectedMonth + 1, selectedYear);
        periodNavigation(report, label, "tháng", selectedYear > minYear || selectedMonth > 0,
                !current, () -> shiftSelectedMonth(-1, minYear, year, month),
                () -> shiftSelectedMonth(1, minYear, year, month),
                () -> showMonthYearPicker(minYear, year));

        Calendar date = Calendar.getInstance(ZONE);
        date.clear();
        date.set(selectedYear, selectedMonth, 1, 12, 0);
        int length = date.getActualMaximum(Calendar.DAY_OF_MONTH);
        int active = 0;
        int completed = 0;
        double total = 0;
        String today = StudyClock.date(now.getTimeInMillis());
        String first = StudyClock.date(date.getTimeInMillis());
        if (selectedDateKey == null || !selectedDateKey.startsWith(first.substring(0, 8))) {
            selectedDateKey = current ? today : first;
        }
        for (int i = 1; i <= length; i++) {
            date.set(Calendar.DAY_OF_MONTH, i);
            String key = StudyClock.date(date.getTimeInMillis());
            if (key.compareTo(today) > 0) break;
            double minutes = dailyMinutes.getOrDefault(key, 0.0);
            if (minutes > 0) active++;
            if (completedDates.contains(key)) completed++;
            total += minutes;
        }
        metrics(report, formatCompactDuration(total), "Tổng tháng",
                active + " / " + length, "Ngày học", String.valueOf(completed), "Đạt mục tiêu");

        TextView dayInfo = new TextView(this);
        dayInfo.setGravity(Gravity.CENTER);
        dayInfo.setTextSize(13);
        dayInfo.setTypeface(null, Typeface.BOLD);
        dayInfo.setPadding(dp(8), dp(12), dp(8), dp(12));
        dayInfo.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LearningActivityHeatmap grid = new LearningActivityHeatmap(this, dailyMinutes, completedDates,
                profileAvailable ? goal : 0, selectedYear, selectedMonth, now.getTimeInMillis(),
                selectedDateKey, (key, day, minutes, met, future) -> {
                    selectedDateKey = key;
                    updateDayInfo(dayInfo, day, minutes, met, future);
                });
        report.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout legend = new LinearLayout(this);
        legend.setGravity(Gravity.CENTER);
        addLegendItem(legend, R.color.stats_cell_empty, "Chưa học");
        addLegendItem(legend, R.color.stats_cell_low, "Ít");
        addLegendItem(legend, R.color.stats_cell_mid, "Khá");
        addLegendItem(legend, R.color.stats_success, "Đạt mục tiêu");
        report.addView(legend, new LinearLayout.LayoutParams(-1, -2));
        updateDayInfo(dayInfo, Integer.parseInt(selectedDateKey.substring(8)),
                dailyMinutes.getOrDefault(selectedDateKey, 0.0), completedDates.contains(selectedDateKey),
                selectedDateKey.compareTo(today) > 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        report.addView(dayInfo, lp);
    }

    private void updateDayInfo(TextView label, int day, double minutes, boolean met, boolean future) {
        String date = String.format(Locale.getDefault(), "%02d/%02d/%04d", day, selectedMonth + 1, selectedYear);
        String value = future ? "Chưa đến ngày" : minutes > 0 || met ? formatDuration(minutes) : "Chưa học";
        label.setText(date + "  ·  " + value + (met ? "  ·  Đạt mục tiêu" : ""));
        label.setTextColor(getColor(met ? R.color.secondary : R.color.primary_dark));
        label.setBackground(roundedBackground(getColor(met ? R.color.mint : R.color.surface_variant), 0, 14));
    }

    private void shiftSelectedMonth(int delta, int minYear, int maxYear, int maxMonth) {
        int totalMonths = selectedYear * 12 + selectedMonth + delta;
        int minTotal = minYear * 12;
        int maxTotal = maxYear * 12 + maxMonth;
        totalMonths = Math.max(minTotal, Math.min(maxTotal, totalMonths));
        selectedYear = totalMonths / 12;
        selectedMonth = totalMonths % 12;
        selectedDateKey = null;
        renderReport();
    }

    private void showMonthYearPicker(int minYear, int maxYear) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER);
        container.setPadding(dp(20), dp(16), dp(20), dp(8));

        LinearLayout monthCol = new LinearLayout(this);
        monthCol.setOrientation(LinearLayout.VERTICAL);
        monthCol.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView mLabel = dashboardText(monthCol, "THÁNG", 11, R.color.stats_muted, true);
        mLabel.setPadding(0, 0, 0, dp(6));
        NumberPicker monthPicker = new NumberPicker(this);
        monthPicker.setMinValue(1);
        monthPicker.setMaxValue(12);
        monthPicker.setValue(selectedMonth + 1);
        monthPicker.setWrapSelectorWheel(true);
        String[] monthNames = new String[12];
        for (int i = 0; i < 12; i++) monthNames[i] = "Tháng " + (i + 1);
        monthPicker.setDisplayedValues(monthNames);
        monthCol.addView(monthPicker, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout yearCol = new LinearLayout(this);
        yearCol.setOrientation(LinearLayout.VERTICAL);
        yearCol.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView yLabel = dashboardText(yearCol, "NĂM", 11, R.color.stats_muted, true);
        yLabel.setPadding(0, 0, 0, dp(6));
        NumberPicker yearPicker = new NumberPicker(this);
        yearPicker.setMinValue(minYear);
        yearPicker.setMaxValue(maxYear);
        yearPicker.setValue(Math.max(minYear, Math.min(maxYear, selectedYear)));
        yearPicker.setWrapSelectorWheel(false);

        int lastMonth = Calendar.getInstance(ZONE).get(Calendar.MONTH) + 1;
        Runnable updateRange = () -> {
            int maximum = yearPicker.getValue() == maxYear ? lastMonth : 12;
            int value = Math.min(monthPicker.getValue(), maximum);
            monthPicker.setDisplayedValues(null);
            monthPicker.setMaxValue(maximum);
            monthPicker.setDisplayedValues(java.util.Arrays.copyOf(monthNames, maximum));
            monthPicker.setValue(value);
        };
        yearPicker.setOnValueChangedListener((picker, oldYear, newYear) -> updateRange.run());
        updateRange.run();
        yearCol.addView(yearPicker, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams colLayout = new LinearLayout.LayoutParams(0, -2, 1);
        colLayout.setMarginEnd(dp(12));
        container.addView(monthCol, colLayout);
        container.addView(yearCol, new LinearLayout.LayoutParams(0, -2, 1));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Chọn tháng và năm")
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xem", (dialog, which) -> {
                    selectedYear = yearPicker.getValue();
                    selectedMonth = monthPicker.getValue() - 1;
                    selectedDateKey = null;
                    renderReport();
                })
                .show();
    }

    private int earliestDataYear(int currentYear) {
        int minYear = currentYear - 4;
        for (String key : dailyMinutes.keySet()) {
            minYear = Math.min(minYear, parseYear(key, currentYear));
        }
        for (String key : goalDates) {
            minYear = Math.min(minYear, parseYear(key, currentYear));
        }
        return minYear;
    }

    private int parseYear(String dateKey, int fallback) {
        if (dateKey == null || dateKey.length() < 4) return fallback;
        try {
            int y = Integer.parseInt(dateKey.substring(0, 4));
            return y >= 2000 && y <= 2100 ? y : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void periodNavigation(LinearLayout parent, String label, String unit, boolean previous,
            boolean next, Runnable back, Runnable forward, Runnable choose) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(navButton("Xem " + unit + " trước", true, previous, back),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = dashboardText(row, label, 16, R.color.stats_text, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        title.setMinHeight(dp(48));
        title.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(title, true);
        if (choose != null) {
            title.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_catalog_dropdown, 0);
            title.setBackground(navigationRipple());
            title.setOnClickListener(v -> choose.run());
            title.setFocusable(true);
        }
        row.addView(navButton("Xem " + unit + " sau", false, next, forward),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private ImageButton navButton(String description, boolean back, boolean enabled, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(R.drawable.ic_chevron_right);
        button.setImageTintList(ColorStateList.valueOf(getColor(R.color.header_background)));
        button.setRotation(back ? 180 : 0);
        button.setContentDescription(description);
        button.setPadding(0, 0, 0, 0);
        button.setBackground(navigationRipple());
        button.setOnClickListener(v -> action.run());
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.25f);
        return button;
    }

    private RippleDrawable navigationRipple() {
        return new RippleDrawable(ColorStateList.valueOf(getColor(R.color.navigation_ripple)),
                null, roundedBackground(getColor(R.color.white), 0, 14));
    }

    private void metrics(LinearLayout parent, String first, String firstLabel, String second,
            String secondLabel, String third, String thirdLabel) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(roundedBackground(0xFFF4F6FC, 0, 15));
        row.setPadding(dp(3), dp(12), dp(3), dp(12));
        metric(row, first, firstLabel, R.color.header_background);
        metric(row, second, secondLabel, R.color.stats_text);
        metric(row, third, thirdLabel, R.color.secondary);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(8));
        parent.addView(row, lp);
    }

    private void metric(LinearLayout row, String value, String label, @ColorRes int color) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView number = dashboardText(column, value, 16, color, true);
        number.setGravity(Gravity.CENTER);
        TextView caption = dashboardText(column, label, 11.5f, R.color.stats_muted, false);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0, dp(4), 0, 0);
        row.addView(column, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private void addLegendItem(LinearLayout row, @ColorRes int color, String label) {
        TextView item = dashboardText(row, label, 11, R.color.stats_muted, false);
        GradientDrawable dot = roundedBackground(getColor(color), 0, 3);
        dot.setBounds(0, 0, dp(10), dp(10));
        item.setCompoundDrawablesRelative(dot, null, null, null);
        item.setCompoundDrawablePadding(dp(4));
        item.setGravity(Gravity.CENTER);
        item.setLayoutParams(new LinearLayout.LayoutParams(0, -2, label.length() > 5 ? 1.8f : 1f));
    }

    private void renderAccuracy(LinearLayout report) {
        TextView heading = dashboardText(report, "Độ chính xác tổng thể", 17, R.color.stats_text, true);
        heading.setPadding(0, dp(6), 0, dp(6));
        ViewCompat.setAccessibilityHeading(heading, true);
        if (accuracy == null || accuracy.totalQuestions() == 0) {
            notice(report, accuracy == null ? "Đang đồng bộ kết quả…"
                    : "Hoàn thành một lượt luyện tập hoặc bài kiểm tra để xem độ chính xác.", false);
            return;
        }
        long total = accuracy.totalQuestions();
        long correct = accuracy.correctQuestions();
        int percent = (int) Math.round(correct * 100.0 / total);
        NumberFormat count = NumberFormat.getIntegerInstance();
        LinearLayout summary = new LinearLayout(this);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        summary.setPadding(dp(14), dp(14), dp(14), dp(14));
        summary.setBackground(roundedBackground(0xFFE6F9F3, 0, 18));
        FrameLayout gauge = new FrameLayout(this);
        CircularProgressIndicator ring = new CircularProgressIndicator(this);
        ring.setIndicatorInset(0);
        ring.setIndicatorSize(dp(76));
        ring.setTrackThickness(dp(7));
        ring.setTrackCornerRadius(dp(3));
        ring.setTrackColor(0xFFC9EAE1);
        ring.setIndicatorColor(getColor(R.color.stats_cyan));
        ring.setProgressCompat(percent, false);
        ring.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        gauge.addView(ring, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        TextView result = new TextView(this);
        result.setGravity(Gravity.CENTER);
        result.setText(percent + "%");
        result.setTypeface(null, Typeface.BOLD);
        result.setTextSize(17);
        result.setMaxLines(1);
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(result, 10, 17, 1, TypedValue.COMPLEX_UNIT_SP);
        result.setTextColor(getColor(R.color.stats_cyan));
        gauge.addView(result, new FrameLayout.LayoutParams(dp(58), dp(40), Gravity.CENTER));
        summary.addView(gauge, new LinearLayout.LayoutParams(dp(76), dp(76)));
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(14), 0, 0, 0);
        dashboardText(details, count.format(correct) + " câu đúng", 17, R.color.stats_text, true);
        TextView caption = dashboardText(details, "Trong " + count.format(total)
                + " câu luyện tập và kiểm tra", 13, R.color.stats_muted, false);
        caption.setPadding(0, dp(4), 0, 0);
        summary.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, dp(8));
        report.addView(summary, lp);

        String[] modes = {"Anh → Việt", "Việt → Anh", "Điền từ", "Nghe chọn từ", "Nối từ và nghĩa"};
        int[] icons = {R.drawable.ic_practice_en_vi, R.drawable.ic_practice_vi_en,
                R.drawable.ic_practice_fill, R.drawable.ic_practice_listen, R.drawable.ic_practice_match};
        int[] colors = {R.color.stats_violet, R.color.stats_cyan, R.color.stats_warning,
                R.color.header_background, R.color.error};
        for (int i = 0; i < modes.length; i++) {
            accuracyRow(report, modes[i], icons[i], colors[i], i);
        }
    }

    private void accuracyRow(LinearLayout parent, String label, int icon, @ColorRes int color, int mode) {
        long total = accuracy.totals[mode];
        int percent = accuracy.percent(mode);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setAlpha(total > 0 ? 1f : 0.5f);
        row.addView(image, new LinearLayout.LayoutParams(dp(32), dp(32)));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), 0, 0, 0);
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = dashboardText(line, label, 14, R.color.stats_text, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        dashboardText(line, total > 0 ? percent + "%" : "—", 15,
                total > 0 ? color : R.color.stats_muted, true);
        content.addView(line, new LinearLayout.LayoutParams(-1, -2));
        if (total > 0) {
            LinearProgressIndicator bar = new LinearProgressIndicator(this);
            bar.setTrackThickness(dp(6));
            bar.setTrackCornerRadius(dp(3));
            bar.setIndicatorColor(getColor(color));
            bar.setTrackColor(getColor(R.color.stats_border));
            bar.setProgressCompat(percent, false);
            bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, dp(6));
            barLp.setMargins(0, dp(7), 0, dp(5));
            content.addView(bar, barLp);
        }
        String detail = total > 0 ? String.format(Locale.getDefault(), "%,d / %,d câu đúng",
                accuracy.correct[mode], total) : "Chưa có dữ liệu";
        dashboardText(content, detail, 12, R.color.stats_muted, false);
        row.addView(content, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void notice(LinearLayout parent, String message, boolean error) {
        TextView text = dashboardText(parent, message, 13, error ? R.color.stats_warning : R.color.stats_muted, false);
        text.setBackground(roundedBackground(error ? 0xFFFFF3E5 : 0xFFEDF1FD, 0, 12));
        text.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        text.setLayoutParams(lp);
    }

    private TextView dashboardText(LinearLayout parent, String value, float size,
            @ColorRes int colorRes, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(getColor(colorRes));
        text.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
        text.setIncludeFontPadding(false);
        parent.addView(text, new LinearLayout.LayoutParams(-2, -2));
        return text;
    }

    private GradientDrawable roundedBackground(int fillColor, int strokeColor, float radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fillColor);
        background.setCornerRadius(dp(radius));
        if (strokeColor != 0) background.setStroke(dp(1), strokeColor);
        return background;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private double totalMinutes() {
        double total = 0;
        for (double minutes : dailyMinutes.values()) total += minutes;
        return total;
    }

    private int activeDays() {
        int days = 0;
        for (double minutes : dailyMinutes.values()) if (minutes > 0) days++;
        return days;
    }

    private String formatDuration(double minutes) {
        if (minutes > 0 && minutes < 1) return "< 1 phút";
        long totalMinutes = Math.round(minutes);
        long hours = totalMinutes / 60;
        long remainder = totalMinutes % 60;
        return hours == 0 ? totalMinutes + " phút"
                : String.format(Locale.getDefault(), "%d giờ %02d phút", hours, remainder);
    }

    private String formatCompactDuration(double minutes) {
        if (minutes > 0 && minutes < 1) return "< 1p";
        long totalMinutes = Math.round(minutes);
        long hours = totalMinutes / 60;
        long remainder = totalMinutes % 60;
        return hours == 0 ? totalMinutes + "p" : hours + "g " + remainder + "p";
    }
}
