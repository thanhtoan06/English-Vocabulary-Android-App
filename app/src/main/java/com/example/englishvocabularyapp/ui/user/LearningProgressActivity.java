package com.example.englishvocabularyapp.ui.user;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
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
import com.example.englishvocabularyapp.databinding.ActivityLearningProgressBinding;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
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
    private ActivityLearningProgressBinding binding;
    private LearningStatistics.Accuracy accuracy;
    private Set<String> completedDates = new HashSet<>();

    private final Runnable dataChanged = this::render;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseManager firebase = FirebaseManager.getInstance();
        uid = firebase.getCurrentUid();
        if (uid == null) { finish(); return; }
        Calendar today = Calendar.getInstance(ZONE);
        selectedYear = today.get(Calendar.YEAR);
        selectedMonth = today.get(Calendar.MONTH);
        selectedDateKey = StudyClock.date(today.getTimeInMillis());
        screen(getString(R.string.personal_title), R.layout.activity_learning_progress);
        binding = ActivityLearningProgressBinding.bind(findViewById(R.id.sectionRoot));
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
        JSONArray exams = ready ? ExamHistory.load(this, uid) : new JSONArray();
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
        binding.totalTime.setText(dailyAvailable ? StudyDuration.format(this, totalMinutes()) : placeholder);
        binding.studyDays.setText(dailyAvailable
                ? getString(R.string.personal_study_days, numbers.format(activeDays()))
                : getString(dailyLoaded
                ? R.string.personal_no_study_data : R.string.personal_loading_study_time));
        binding.goalDays.setVisibility(dailyAvailable ? View.VISIBLE : View.GONE);
        binding.goalDays.setText(getString(R.string.personal_goal_days, numbers.format(completedDates.size())));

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
            notice(binding.notices, binding.syncNotice, getString(R.string.personal_syncing_results), false);
        } else if (!synced || dailyFromCache || profileFromCache) {
            notice(binding.notices, binding.syncNotice, getString(R.string.personal_using_device_data), false);
        }
        if (profileLoaded && !profileAvailable) {
            notice(binding.notices, binding.profileNotice, getString(R.string.personal_goal_unavailable_notice), true);
        }
        renderReport();
    }

    private void renderReport() {
        LinearLayout report = binding.report;
        // Gắn lại các khối XML theo tab và trạng thái dữ liệu.
        report.removeAllViews();
        int tab = binding.periodTabs.getCheckedRadioButtonId();
        if (tab == R.id.accuracyTab) {
            renderAccuracy(report);
        } else if (!dailyAvailable) {
            notice(report, binding.reportNotice, getString(dailyLoaded
                    ? R.string.personal_study_load_error : R.string.personal_study_loading), dailyLoaded);
            if (dailyLoaded) {
                TextView retry = (TextView) getLayoutInflater()
                        .inflate(R.layout.item_learning_button, report, false);
                retry.setText(R.string.personal_retry);
                retry.setOnClickListener(view -> {
                    dailyLoaded = false;
                    loadDailyStats(FirebaseManager.getInstance(), loadGeneration);
                    renderReport();
                });
                report.addView(retry);
            }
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
        periodNavigation(report, range, getString(R.string.personal_week_unit), priorSunday.get(Calendar.YEAR) >= minYear,
                weekOffset < 0, () -> changeWeek(-1), () -> changeWeek(1), null);
        binding.weekTotal.setText(StudyDuration.compact(this, total));
        binding.weekAverage.setText(StudyDuration.compact(this, total / 7));
        binding.weekDays.setText(active + " / 7");
        showMetrics(report, binding.weekMetrics);
        binding.weekChart.bind(minutes, profileAvailable ? goal : 0, weekOffset == 0 ? today : -1);
        report.addView(binding.weekChart);
        if (profileAvailable) {
            binding.weekGoal.setText(getString(R.string.personal_week_goal, goal));
            report.addView(binding.weekGoal);
        }
        if (total == 0) {
            notice(report, binding.reportNotice, getString(weekOffset == 0
                    ? R.string.personal_week_empty_current : R.string.personal_week_empty_other), false);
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
        periodNavigation(report, label, getString(R.string.personal_month_unit), selectedYear > minYear || selectedMonth > 0,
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
        binding.monthTotal.setText(StudyDuration.compact(this, total));
        binding.monthDays.setText(active + " / " + length);
        binding.monthCompleted.setText(String.valueOf(completed));
        showMetrics(report, binding.monthMetrics);

        TextView dayInfo = binding.dayInfo;
        binding.monthGrid.bind(dailyMinutes, completedDates,
                profileAvailable ? goal : 0, selectedYear, selectedMonth, now.getTimeInMillis(),
                selectedDateKey, (key, day, minutes, met, future) -> {
                    selectedDateKey = key;
                    updateDayInfo(dayInfo, day, minutes, met, future);
                });
        report.addView(binding.monthGrid);
        bindLegendItem(binding.legendEmpty, R.color.stats_cell_empty);
        bindLegendItem(binding.legendLow, R.color.stats_cell_low);
        bindLegendItem(binding.legendMid, R.color.stats_cell_mid);
        bindLegendItem(binding.legendMet, R.color.stats_success);
        report.addView(binding.monthLegend);
        updateDayInfo(dayInfo, Integer.parseInt(selectedDateKey.substring(8)),
                dailyMinutes.getOrDefault(selectedDateKey, 0.0), completedDates.contains(selectedDateKey),
                selectedDateKey.compareTo(today) > 0);
        report.addView(dayInfo);
    }

    private void updateDayInfo(TextView label, int day, double minutes, boolean met, boolean future) {
        String date = String.format(Locale.getDefault(), "%02d/%02d/%04d", day, selectedMonth + 1, selectedYear);
        String value = future ? getString(R.string.personal_day_not_arrived)
                : minutes > 0 || met ? StudyDuration.format(this, minutes) : getString(R.string.personal_not_studied);
        label.setText(met
                ? getString(R.string.personal_day_info_goal, date, value)
                : getString(R.string.personal_day_info, date, value));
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
        View container = getLayoutInflater().inflate(R.layout.dialog_progress_month, null);
        NumberPicker monthPicker = container.findViewById(R.id.monthPicker);
        monthPicker.setMinValue(1);
        monthPicker.setMaxValue(12);
        monthPicker.setValue(selectedMonth + 1);
        monthPicker.setWrapSelectorWheel(true);
        String[] monthNames = new String[12];
        for (int i = 0; i < 12; i++) monthNames[i] = getString(R.string.personal_month_label, i + 1);
        monthPicker.setDisplayedValues(monthNames);

        NumberPicker yearPicker = container.findViewById(R.id.yearPicker);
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

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.personal_select_month_year)
                .setView(container)
                .setNegativeButton(R.string.personal_cancel, null)
                .setPositiveButton(R.string.personal_view, (dialog, which) -> {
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
        boolean month = choose != null;
        TextView title = month ? binding.monthPeriod : binding.weekPeriod;
        title.setText(label);
        ViewCompat.setAccessibilityHeading(title, true);
        if (month) {
            title.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_catalog_dropdown, 0);
            title.setBackground(navigationRipple());
            title.setOnClickListener(v -> choose.run());
            title.setFocusable(true);
        }
        bindNavigationButton(month ? binding.monthBack : binding.weekBack,
                getString(R.string.personal_view_period_before, unit), previous, back);
        bindNavigationButton(month ? binding.monthForward : binding.weekForward,
                getString(R.string.personal_view_period_after, unit), next, forward);
        parent.addView(month ? binding.monthNavigation : binding.weekNavigation);
    }

    private void bindNavigationButton(ImageButton button, String description, boolean enabled, Runnable action) {
        button.setContentDescription(description);
        button.setBackground(navigationRipple());
        button.setOnClickListener(v -> action.run());
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.25f);
    }

    private RippleDrawable navigationRipple() {
        return new RippleDrawable(ColorStateList.valueOf(getColor(R.color.navigation_ripple)),
                null, roundedBackground(getColor(R.color.white), 0, 14));
    }

    private void showMetrics(LinearLayout parent, LinearLayout metrics) {
        metrics.setBackground(roundedBackground(0xFFF4F6FC, 0, 15));
        parent.addView(metrics);
    }

    private void bindLegendItem(TextView item, @ColorRes int color) {
        GradientDrawable dot = roundedBackground(getColor(color), 0, 3);
        dot.setBounds(0, 0, dp(10), dp(10));
        item.setCompoundDrawablesRelative(dot, null, null, null);
    }

    private void renderAccuracy(LinearLayout report) {
        ViewCompat.setAccessibilityHeading(binding.accuracyHeading, true);
        report.addView(binding.accuracyHeading);
        if (accuracy == null || accuracy.totalQuestions() == 0) {
            notice(report, binding.reportNotice, getString(accuracy == null
                    ? R.string.personal_accuracy_syncing : R.string.personal_accuracy_empty), false);
            return;
        }
        long total = accuracy.totalQuestions();
        long correct = accuracy.correctQuestions();
        int percent = (int) Math.round(correct * 100.0 / total);
        NumberFormat count = NumberFormat.getIntegerInstance();
        binding.accuracySummary.setBackground(roundedBackground(0xFFE6F9F3, 0, 18));
        binding.accuracyRing.setProgressCompat(percent, false);
        binding.accuracyPercent.setText(percent + "%");
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                binding.accuracyPercent, 10, 17, 1, TypedValue.COMPLEX_UNIT_SP);
        binding.accuracyCorrect.setText(getString(R.string.personal_correct_count, count.format(correct)));
        binding.accuracyCaption.setText(getString(
                R.string.personal_accuracy_caption, count.format(total)));
        report.addView(binding.accuracySummary);

        accuracyRow(report, 0, R.color.stats_violet, binding.enViRow, binding.enViIcon,
                binding.enViPercent, binding.enViBar, binding.enViDetail);
        accuracyRow(report, 1, R.color.stats_cyan, binding.viEnRow, binding.viEnIcon,
                binding.viEnPercent, binding.viEnBar, binding.viEnDetail);
        accuracyRow(report, 2, R.color.stats_warning, binding.fillRow, binding.fillIcon,
                binding.fillPercent, binding.fillBar, binding.fillDetail);
        accuracyRow(report, 3, R.color.header_background, binding.listenRow, binding.listenIcon,
                binding.listenPercent, binding.listenBar, binding.listenDetail);
        accuracyRow(report, 4, R.color.error, binding.matchRow, binding.matchIcon,
                binding.matchPercent, binding.matchBar, binding.matchDetail);
    }

    private void accuracyRow(LinearLayout parent, int mode, @ColorRes int color, LinearLayout row,
            ImageView icon, TextView score, LinearProgressIndicator bar, TextView detail) {
        long total = accuracy.totals[mode];
        int percent = accuracy.percent(mode);
        icon.setAlpha(total > 0 ? 1f : 0.5f);
        score.setText(total > 0 ? percent + "%" : "—");
        score.setTextColor(getColor(total > 0 ? color : R.color.stats_muted));
        bar.setVisibility(total > 0 ? View.VISIBLE : View.GONE);
        if (total > 0) bar.setProgressCompat(percent, false);
        NumberFormat count = NumberFormat.getIntegerInstance();
        detail.setText(total > 0 ? getString(R.string.personal_accuracy_mode_detail,
                count.format(accuracy.correct[mode]), count.format(total))
                : getString(R.string.personal_accuracy_no_data));
        parent.addView(row);
    }

    private void notice(LinearLayout parent, TextView text, String message, boolean error) {
        text.setText(message);
        text.setTextColor(getColor(error ? R.color.stats_warning : R.color.stats_muted));
        text.setBackground(roundedBackground(error ? 0xFFFFF3E5 : 0xFFEDF1FD, 0, 12));
        parent.addView(text);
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
}
