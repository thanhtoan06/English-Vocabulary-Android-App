package com.example.englishvocabularyapp.ui.user;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.card.MaterialCardView;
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

public class SangProgressActivity extends SangActivity {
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
        store = new VocabularyStore(this);
        store.data.observe(dataChanged);
        catalogWatch = CatalogRepository.watch(this, () -> {
            store.reload();
            render();
        });
        render();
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
        if (body == null || store == null) return;
        body.removeAllViews();
        boolean learningDataReady = REQUIRED_GROUPS.stream().allMatch(store.data::hasSnapshot);
        boolean learningDataSynced = REQUIRED_GROUPS.stream().allMatch(store.data::isSynced);
        List<Map<String, Object>> practice = learningDataReady
                ? store.data.list(LearningData.PRACTICE) : new ArrayList<>();
        JSONArray exams = learningDataReady ? SangExamActivity.history(this, uid) : new JSONArray();
        LearningStatistics.Accuracy accuracy = LearningStatistics.accuracy(exams, practice, null);

        Calendar nowCal = Calendar.getInstance(ZONE);
        StreakManager.Result streak = dailyAvailable && profileLoaded && profileAvailable
                ? StreakManager.calculate(dailyMinutes, goalDates, goal, nowCal.getTimeInMillis())
                : null;

        String timeValue = dailyAvailable ? formatDuration(totalMinutes()) : dailyLoaded ? "—" : "…";
        String activeDayValue = dailyAvailable ? String.valueOf(activeDays()) : dailyLoaded ? "—" : "…";
        String goalDayValue = dailyAvailable ? String.valueOf(goalDates.size()) : dailyLoaded ? "—" : "…";
        String streakValue = streak != null ? streak.currentStreak + " ngày" : dailyLoaded ? "—" : "…";
        double todayMins = dailyAvailable ? dailyMinutes.getOrDefault(StudyClock.date(nowCal.getTimeInMillis()), 0.0) : 0.0;
        if (dailyAvailable && profileAvailable) {
            int currentStreakValue = streak != null ? streak.currentStreak : 0;
            SangWordWidget.saveStats(this, uid, StudyClock.date(nowCal.getTimeInMillis()),
                    todayMins, goal, currentStreakValue);
        }
        int todayPercent = dailyAvailable && profileAvailable && goal > 0
                ? (int) Math.min(100, Math.round(todayMins * 100.0 / goal)) : -1;
        renderHero(timeValue, activeDayValue, goalDayValue, streakValue, todayPercent);

        LinearLayout overview = dashboardCard("Dấu mốc của bạn", R.drawable.ic_trophy,
                getColor(R.color.header_background), 0xFFF1F4FC);
        LinearLayout milestonesRow = new LinearLayout(this);
        milestonesRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams milestonesLayout = new LinearLayout.LayoutParams(-1, -2);
        milestonesLayout.topMargin = dp(12);
        addMilestoneTile(milestonesRow, R.drawable.ic_book, "Từ đã thuộc",
                learningDataReady ? NumberFormat.getIntegerInstance().format(store.reviewed(true).size()) : "…",
                R.color.stats_cyan, 0xFFEDF7F4, false);
        addMilestoneTile(milestonesRow, R.drawable.ic_chart, "Lượt luyện",
                learningDataReady ? String.valueOf(practice.size()) : "…",
                R.color.header_background, 0xFFF1F4FC, false);
        addMilestoneTile(milestonesRow, R.drawable.ic_assignment, "Bài kiểm tra",
                learningDataReady ? String.valueOf(exams.length()) : "…",
                R.color.stats_warning, 0xFFFDF5EB, true);
        overview.addView(milestonesRow, milestonesLayout);

        if (!learningDataReady) {
            statusBanner(overview, "Đang đồng bộ tiến độ, bài luyện tập và lịch sử kiểm tra…",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
        } else if (!learningDataSynced) {
            statusBanner(overview, "Đang hiển thị bản sao cục bộ; dữ liệu sẽ tự cập nhật khi có mạng.",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
        }
        if (dailyLoaded && !dailyAvailable) {
            statusBanner(overview, "Không tải được thời gian học. Kiểm tra kết nối rồi mở lại màn hình.",
                    0xFFFFFBF5, 0xFFF0DFC6, R.color.stats_warning);
        }
        if (dailyFromCache || profileFromCache) {
            statusBanner(overview, "Một số số liệu đang dùng bản sao Firebase và có thể chưa mới nhất.",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
        }
        if (profileLoaded && !profileAvailable) {
            statusBanner(overview, "Không tải được mục tiêu cá nhân; biểu đồ thời gian vẫn hiển thị.",
                    0xFFFFFBF5, 0xFFF0DFC6, R.color.stats_warning);
        }

        if (dailyAvailable) {
            if (streak != null) renderStreak(streak);
            renderWeeklyChart();
            renderActivityHeatmap();
        } else if (dailyLoaded && !dailyAvailable) {
            LinearLayout unavailable = dashboardCard("Hoạt động học tập", R.drawable.ic_calendar,
                    getColor(R.color.stats_warning), 0xFFFDF5EB);
            statusBanner(unavailable, "Biểu đồ chưa thể hiển thị vì dữ liệu hoạt động không tải được.",
                    0xFFFFFBF5, 0xFFF0DFC6, R.color.stats_warning);
        } else {
            LinearLayout loading = dashboardCard("Hoạt động học tập", R.drawable.ic_calendar,
                    getColor(R.color.header_background), 0xFFF1F4FC);
            statusBanner(loading, "Đang tải dữ liệu học tập từ Firebase…",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
        }

        renderAccuracy(accuracy, learningDataReady);
    }

    private void renderStreak(StreakManager.Result streak) {
        LinearLayout section = dashboardCard("Chuỗi ngày học", R.drawable.ic_fire,
                getColor(R.color.stats_warning), 0xFFFDF5EB);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLayout = new LinearLayout.LayoutParams(-1, -2);
        rowLayout.topMargin = dp(12);

        addStreakBox(row, R.drawable.ic_fire, "Hiện tại", streak.currentStreak + " ngày",
                0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_warning, 0xFFFDF5EB, false);
        addStreakBox(row, R.drawable.ic_trophy, "Kỷ lục cá nhân", streak.longestStreak + " ngày",
                0xFFF8FAFC, 0xFFE6EAF2, R.color.header_background, 0xFFF1F4FC, true);
        section.addView(row, rowLayout);

        if (streak.todayCompleted) {
            statusBanner(section, "Tuyệt vời! Bạn đã hoàn thành mục tiêu hôm nay.",
                    0xFFF0FAF6, 0xFFCDEADF, R.color.stats_cyan);
        } else {
            statusBanner(section, "Học đủ " + goal + " phút hôm nay để giữ vững chuỗi học.",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
        }
    }

    private void addStreakBox(LinearLayout parent, int iconRes, String label, String value,
            int bgColor, int strokeColor, int accentColorRes, int iconBgColor, boolean last) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(roundedBackground(bgColor, strokeColor, 16));
        box.setPadding(dp(12), dp(12), dp(10), dp(12));

        ImageView icon = iconBadge(iconRes, getColor(accentColorRes), iconBgColor, 36, 10);
        box.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textsLayout = new LinearLayout.LayoutParams(0, -2, 1);
        textsLayout.setMarginStart(dp(10));
        dashboardText(texts, label, 11, R.color.stats_muted, false);
        TextView amount = dashboardText(texts, value, 18, accentColorRes, true);
        amount.setPadding(0, dp(3), 0, 0);
        box.addView(texts, textsLayout);

        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -2, 1);
        if (!last) layout.setMarginEnd(dp(8));
        parent.addView(box, layout);
    }

    private void renderWeeklyChart() {
        Calendar calendar = Calendar.getInstance(ZONE);
        int todayIndex = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        double[] weeklyMinutes = new double[7];
        Calendar date = (Calendar) calendar.clone();
        date.add(Calendar.DAY_OF_YEAR, -todayIndex);
        for (int i = 0; i < weeklyMinutes.length; i++) {
            weeklyMinutes[i] = dailyMinutes.getOrDefault(StudyClock.date(date.getTimeInMillis()), 0.0);
            date.add(Calendar.DAY_OF_YEAR, 1);
        }
        double weekTotal = 0;
        for (double minutes : weeklyMinutes) weekTotal += minutes;

        LinearLayout week = dashboardCard("Nhịp độ học · 7 ngày", R.drawable.ic_chart,
                getColor(R.color.stats_cyan), 0xFFEDF7F4);

        LinearLayout summary = new LinearLayout(this);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams summaryLayout = new LinearLayout.LayoutParams(-1, -2);
        summaryLayout.topMargin = dp(12);

        TextView average = dashboardText(summary, String.format(Locale.getDefault(),
                "TB %.0f phút / ngày  ·  Tổng %.0f phút", weekTotal / 7, weekTotal),
                12, R.color.stats_muted, false);
        LinearLayout.LayoutParams avgLayout = new LinearLayout.LayoutParams(0, -2, 1);
        avgLayout.setMarginEnd(dp(8));
        average.setLayoutParams(avgLayout);

        if (profileAvailable) {
            TextView target = dashboardText(summary, "Mục tiêu " + goal + "p",
                    11, R.color.stats_cyan, true);
            target.setPadding(dp(10), dp(5), dp(10), dp(5));
            target.setBackground(roundedBackground(0xFFF0FAF6, 0xFFCDEADF, 20));
        }
        week.addView(summary, summaryLayout);

        SangWeekChart chart = new SangWeekChart(this, weeklyMinutes,
                profileAvailable ? goal : 0, todayIndex);
        chart.setBackground(roundedBackground(0xFFF8FAFC,
                0xFFE6EAF2, 16));
        LinearLayout.LayoutParams chartLayout = new LinearLayout.LayoutParams(-1, dp(204));
        chartLayout.topMargin = dp(12);
        week.addView(chart, chartLayout);
    }

    private void renderActivityHeatmap() {
        Calendar todayCal = Calendar.getInstance(ZONE);
        long now = todayCal.getTimeInMillis();
        int currentYear = todayCal.get(Calendar.YEAR);
        int currentMonth = todayCal.get(Calendar.MONTH);
        String todayKey = StudyClock.date(now);

        LinearLayout activity = dashboardCard("Hoạt động theo tháng", R.drawable.ic_calendar,
                getColor(R.color.header_background), 0xFFF1F4FC);

        LinearLayout selectorRow = new LinearLayout(this);
        selectorRow.setOrientation(LinearLayout.HORIZONTAL);
        selectorRow.setGravity(Gravity.CENTER_VERTICAL);
        selectorRow.setBackground(roundedBackground(0xFFF8FAFC,
                0xFFE6EAF2, 14));
        selectorRow.setPadding(dp(6), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams selectorLayout = new LinearLayout.LayoutParams(-1, -2);
        selectorLayout.topMargin = dp(12);

        int minYear = earliestDataYear(currentYear);
        boolean canGoPrev = selectedYear > minYear || (selectedYear == minYear && selectedMonth > 0);
        boolean canGoNext = selectedYear < currentYear || (selectedYear == currentYear && selectedMonth < currentMonth);

        ImageView prevBtn = navIconButton(R.drawable.ic_arrow_back, canGoPrev, "Tháng trước");
        prevBtn.setOnClickListener(v -> {
            if (!canGoPrev) return;
            shiftSelectedMonth(-1, minYear, currentYear, currentMonth);
        });
        selectorRow.addView(prevBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout pickerPill = new LinearLayout(this);
        pickerPill.setOrientation(LinearLayout.HORIZONTAL);
        pickerPill.setGravity(Gravity.CENTER);
        pickerPill.setBackground(roundedBackground(getColor(R.color.white),
                getColor(R.color.stats_border), 12));
        pickerPill.setPadding(dp(12), dp(8), dp(10), dp(8));
        pickerPill.setClickable(true);
        pickerPill.setFocusable(true);
        pickerPill.setOnClickListener(v -> showMonthYearPicker(minYear, currentYear));

        TextView monthLabel = dashboardText(pickerPill,
                String.format(Locale.getDefault(), "Tháng %d / %d", selectedMonth + 1, selectedYear),
                14, R.color.stats_text, true);
        monthLabel.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        ImageView dropIcon = new ImageView(this);
        dropIcon.setImageResource(R.drawable.ic_catalog_dropdown);
        dropIcon.setImageTintList(ColorStateList.valueOf(getColor(R.color.stats_violet)));
        LinearLayout.LayoutParams dropLayout = new LinearLayout.LayoutParams(dp(18), dp(18));
        dropLayout.setMarginStart(dp(4));
        pickerPill.addView(dropIcon, dropLayout);

        LinearLayout.LayoutParams pillLayout = new LinearLayout.LayoutParams(0, -2, 1);
        pillLayout.setMargins(dp(8), 0, dp(8), 0);
        selectorRow.addView(pickerPill, pillLayout);

        ImageView nextBtn = navIconButton(R.drawable.ic_chevron_right, canGoNext, "Tháng sau");
        nextBtn.setOnClickListener(v -> {
            if (!canGoNext) return;
            shiftSelectedMonth(1, minYear, currentYear, currentMonth);
        });
        selectorRow.addView(nextBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        activity.addView(selectorRow, selectorLayout);

        Calendar monthStart = Calendar.getInstance(ZONE);
        monthStart.set(Calendar.YEAR, selectedYear);
        monthStart.set(Calendar.MONTH, selectedMonth);
        monthStart.set(Calendar.DAY_OF_MONTH, 1);
        monthStart.set(Calendar.HOUR_OF_DAY, 0);
        monthStart.set(Calendar.MINUTE, 0);
        monthStart.set(Calendar.SECOND, 0);
        monthStart.set(Calendar.MILLISECOND, 0);
        int daysInMonth = monthStart.getActualMaximum(Calendar.DAY_OF_MONTH);

        int monthActiveDays = 0;
        int monthCompletedDays = 0;
        double monthTotalMinutes = 0;
        Calendar cursor = (Calendar) monthStart.clone();
        for (int i = 0; i < daysInMonth; i++) {
            String key = StudyClock.date(cursor.getTimeInMillis());
            if (key.compareTo(todayKey) <= 0) {
                double minutes = dailyMinutes.getOrDefault(key, 0.0);
                if (minutes > 0) {
                    monthActiveDays++;
                    monthTotalMinutes += minutes;
                }
                if (goalDates.contains(key)
                        || (key.equals(todayKey) && profileAvailable && goal > 0 && minutes >= goal)) {
                    monthCompletedDays++;
                }
            }
            cursor.add(Calendar.DAY_OF_MONTH, 1);
        }

        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams chipRowLayout = new LinearLayout.LayoutParams(-1, -2);
        chipRowLayout.topMargin = dp(10);
        addMiniStatChip(chipRow, monthActiveDays + "/" + daysInMonth, "Có học",
                R.color.header_background, 0xFFF8FAFC, false);
        addMiniStatChip(chipRow, String.valueOf(monthCompletedDays), "Đạt MT",
                R.color.stats_cyan, 0xFFF8FAFC, false);
        addMiniStatChip(chipRow, formatCompactDuration(monthTotalMinutes), "Tổng",
                R.color.stats_warning, 0xFFF8FAFC, true);
        activity.addView(chipRow, chipRowLayout);

        LinearLayout chartContainer = new LinearLayout(this);
        chartContainer.setOrientation(LinearLayout.VERTICAL);
        chartContainer.setBackground(roundedBackground(0xFFFFFFFF,
                0xFFE6EAF2, 16));
        LinearLayout.LayoutParams chartContainerLayout = new LinearLayout.LayoutParams(-1, -2);
        chartContainerLayout.topMargin = dp(10);

        LinearLayout dayBanner = new LinearLayout(this);
        dayBanner.setOrientation(LinearLayout.HORIZONTAL);
        dayBanner.setGravity(Gravity.CENTER_VERTICAL);
        dayBanner.setBackground(roundedBackground(0xFFF8FAFC,
                0xFFE6EAF2, 12));
        dayBanner.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams dayBannerLayout = new LinearLayout.LayoutParams(-1, -2);
        dayBannerLayout.topMargin = dp(10);

        TextView dayTitle = new TextView(this);
        dayTitle.setTextSize(12);
        dayTitle.setTypeface(null, Typeface.BOLD);
        dayTitle.setTextColor(getColor(R.color.stats_text));
        dayBanner.addView(dayTitle, new LinearLayout.LayoutParams(0, -2, 1));

        TextView dayDetail = new TextView(this);
        dayDetail.setTextSize(12);
        dayDetail.setTypeface(null, Typeface.BOLD);
        dayBanner.addView(dayDetail, new LinearLayout.LayoutParams(-2, -2));

        Runnable[] refreshHeatmap = new Runnable[1];
        refreshHeatmap[0] = () -> {
            chartContainer.removeAllViews();
            SangActivityHeatmap heatmap = new SangActivityHeatmap(
                    this, dailyMinutes, goalDates, profileAvailable ? goal : 0,
                    selectedYear, selectedMonth, now, selectedDateKey,
                    (dateKey, dayOfMonth, minutes, metGoal, future) -> {
                        selectedDateKey = dateKey;
                        updateDayBanner(dayTitle, dayDetail, dayOfMonth, minutes, metGoal, future);
                        refreshHeatmap[0].run();
                    });
            chartContainer.addView(heatmap, new LinearLayout.LayoutParams(-1, -2));
        };
        refreshHeatmap[0].run();

        int displayDay = 1;
        String displayPrefix = String.format(Locale.US, "%04d-%02d-", selectedYear, selectedMonth + 1);
        if (selectedDateKey != null && selectedDateKey.startsWith(displayPrefix)) {
            try {
                displayDay = Integer.parseInt(selectedDateKey.substring(8, 10));
            } catch (NumberFormatException ignored) {
                displayDay = 1;
            }
        } else if (selectedYear == currentYear && selectedMonth == currentMonth) {
            displayDay = todayCal.get(Calendar.DAY_OF_MONTH);
            selectedDateKey = todayKey;
            refreshHeatmap[0].run();
        } else {
            selectedDateKey = displayPrefix + "01";
            refreshHeatmap[0].run();
        }
        String key = selectedDateKey;
        boolean isFuture = key.compareTo(todayKey) > 0;
        double selectedMins = dailyMinutes.getOrDefault(key, 0.0);
        boolean selectedMet = !isFuture && (goalDates.contains(key)
                || (key.equals(todayKey) && profileAvailable && goal > 0 && selectedMins >= goal));
        updateDayBanner(dayTitle, dayDetail, displayDay, selectedMins, selectedMet, isFuture);

        activity.addView(chartContainer, chartContainerLayout);
        activity.addView(dayBanner, dayBannerLayout);

        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams legendLayout = new LinearLayout.LayoutParams(-1, -2);
        legendLayout.topMargin = dp(10);
        addLegendItem(legend, 0xFFF1F4F9, "Chưa học");
        addLegendItem(legend, 0xFFDAE4FB, "Ít");
        addLegendItem(legend, 0xFF8AA4EC, "Khá");
        addLegendItem(legend, getColor(R.color.stats_success), "Đạt MT");
        activity.addView(legend, legendLayout);
    }

    private void updateDayBanner(TextView title, TextView detail, int dayOfMonth,
            double minutes, boolean metGoal, boolean future) {
        title.setText(String.format(Locale.getDefault(),
                "Ngày %02d/%02d/%04d", dayOfMonth, selectedMonth + 1, selectedYear));
        if (future) {
            detail.setText("Chưa đến ngày");
            detail.setTextColor(getColor(R.color.text_hint));
        } else if (metGoal) {
            detail.setText(String.format(Locale.getDefault(), "%.0f phút · Đạt mục tiêu", minutes));
            detail.setTextColor(getColor(R.color.stats_cyan));
        } else if (minutes > 0) {
            detail.setText(String.format(Locale.getDefault(), "%.0f phút", minutes));
            detail.setTextColor(getColor(R.color.stats_violet));
        } else {
            detail.setText("Chưa học");
            detail.setTextColor(getColor(R.color.stats_muted));
        }
    }

    private void shiftSelectedMonth(int delta, int minYear, int maxYear, int maxMonth) {
        int totalMonths = selectedYear * 12 + selectedMonth + delta;
        int minTotal = minYear * 12;
        int maxTotal = maxYear * 12 + maxMonth;
        totalMonths = Math.max(minTotal, Math.min(maxTotal, totalMonths));
        selectedYear = totalMonths / 12;
        selectedMonth = totalMonths % 12;
        selectedDateKey = null;
        render();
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
        yearCol.addView(yearPicker, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams colLayout = new LinearLayout.LayoutParams(0, -2, 1);
        colLayout.setMarginEnd(dp(12));
        container.addView(monthCol, colLayout);
        container.addView(yearCol, new LinearLayout.LayoutParams(0, -2, 1));

        new AlertDialog.Builder(this)
                .setTitle("Chọn tháng và năm")
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xem", (dialog, which) -> {
                    selectedYear = yearPicker.getValue();
                    selectedMonth = monthPicker.getValue() - 1;
                    selectedDateKey = null;
                    render();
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

    private void addMiniStatChip(LinearLayout parent, String value, String label,
            int tintRes, int bgColor, boolean last) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(roundedBackground(bgColor, 0xFFE6EAF2, 12));
        chip.setPadding(dp(8), dp(8), dp(8), dp(8));
        dashboardText(chip, value, 14, tintRes, true);
        TextView cap = dashboardText(chip, label, 10, R.color.stats_muted, false);
        cap.setPadding(0, dp(2), 0, 0);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -2, 1);
        if (!last) layout.setMarginEnd(dp(6));
        parent.addView(chip, layout);
    }

    private void addLegendItem(LinearLayout parent, int dotColor, String label) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(roundedBackground(dotColor, getColor(R.color.stats_border), 4));
        LinearLayout.LayoutParams dotLayout = new LinearLayout.LayoutParams(dp(12), dp(12));
        dotLayout.setMarginEnd(dp(5));
        item.addView(dot, dotLayout);
        dashboardText(item, label, 11, R.color.stats_muted, false);
        LinearLayout.LayoutParams itemLayout = new LinearLayout.LayoutParams(0, -2, 1);
        parent.addView(item, itemLayout);
    }

    private ImageView navIconButton(int iconRes, boolean enabled, String description) {
        ImageView button = new ImageView(this);
        button.setImageResource(iconRes);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setBackground(roundedBackground(getColor(R.color.white),
                getColor(R.color.stats_border), 12));
        button.setImageTintList(ColorStateList.valueOf(
                getColor(enabled ? R.color.stats_text : R.color.text_hint)));
        button.setAlpha(enabled ? 1f : 0.45f);
        button.setContentDescription(description);
        button.setClickable(enabled);
        button.setFocusable(enabled);
        return button;
    }

    private void renderAccuracy(LearningStatistics.Accuracy accuracy, boolean dataReady) {
        LinearLayout section = dashboardCard("Độ chính xác theo chế độ", R.drawable.ic_target,
                getColor(R.color.stats_cyan), 0xFFEDF7F4);
        if (!dataReady) {
            statusBanner(section, "Đang đồng bộ dữ liệu để tính kết quả…",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
            return;
        }
        long total = accuracy.totalQuestions();
        if (total == 0) {
            statusBanner(section,
                    "Chưa có kết quả. Hoàn thành một lượt luyện tập hoặc bài kiểm tra để xem thống kê.",
                    0xFFF8FAFC, 0xFFE6EAF2, R.color.stats_muted);
            return;
        }
        long correct = accuracy.correctQuestions();
        int overall = (int) Math.round(correct * 100.0 / total);

        LinearLayout overallRow = new LinearLayout(this);
        overallRow.setGravity(Gravity.CENTER_VERTICAL);
        overallRow.setBackground(roundedBackground(0xFFF8FAFC, 0xFFE6EAF2, 16));
        overallRow.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams overallLayout = new LinearLayout.LayoutParams(-1, -2);
        overallLayout.topMargin = dp(12);

        TextView score = dashboardText(overallRow, overall + "%", 32, R.color.stats_cyan, true);
        score.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));

        LinearLayout overallText = new LinearLayout(this);
        overallText.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLayout = new LinearLayout.LayoutParams(0, -2, 1);
        textLayout.setMarginStart(dp(14));
        dashboardText(overallText, "Độ chính xác tổng thể", 13, R.color.stats_text, true);
        TextView detail = dashboardText(overallText,
                NumberFormat.getIntegerInstance().format(correct)
                        + " / " + NumberFormat.getIntegerInstance().format(total) + " câu đúng",
                12, R.color.stats_muted, false);
        detail.setPadding(0, dp(3), 0, 0);
        overallRow.addView(overallText, textLayout);
        section.addView(overallRow, overallLayout);

        String[] modes = {"Anh → Việt", "Việt → Anh", "Điền từ", "Nghe chọn từ", "Nối từ và nghĩa"};
        int[] icons = {
                R.drawable.ic_practice_en_vi,
                R.drawable.ic_practice_vi_en,
                R.drawable.ic_practice_fill,
                R.drawable.ic_practice_listen,
                R.drawable.ic_practice_match
        };
        for (int i = 0; i < modes.length; i++) {
            accuracyRow(section, modes[i], icons[i], accuracy.correct[i], accuracy.totals[i],
                    accuracy.percent(i));
        }
    }

    private void accuracyRow(LinearLayout parent, String label, int iconRes,
            long correct, long total, int percent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(roundedBackground(0xFFFFFFFF,
                0xFFE6EAF2, 14));
        row.setPadding(dp(10), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams rowLayout = new LinearLayout.LayoutParams(-1, -2);
        rowLayout.topMargin = dp(8);

        int tintRes;
        int tintBg;
        if (total == 0) {
            tintRes = R.color.stats_muted;
            tintBg = 0xFFF1F4F9;
        } else if (percent >= 80) {
            tintRes = R.color.stats_cyan;
            tintBg = 0xFFEDF7F4;
        } else if (percent >= 50) {
            tintRes = R.color.header_background;
            tintBg = 0xFFF1F4FC;
        } else {
            tintRes = R.color.stats_warning;
            tintBg = 0xFFFDF5EB;
        }

        ImageView icon = iconBadge(iconRes, getColor(tintRes), tintBg, 38, 10);
        row.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams contentLayout = new LinearLayout.LayoutParams(0, -2, 1);
        contentLayout.setMarginStart(dp(10));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = dashboardText(heading, label, 13.5f, R.color.stats_text, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = dashboardText(heading, total == 0 ? "—" : percent + "%",
                12, tintRes, true);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        badge.setBackground(roundedBackground(tintBg, 0x00000000, 10));
        content.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        TextView detail = dashboardText(content, total == 0 ? "Chưa có dữ liệu"
                        : NumberFormat.getIntegerInstance().format(correct) + " / "
                        + NumberFormat.getIntegerInstance().format(total) + " câu đúng",
                11.5f, R.color.stats_muted, false);
        detail.setPadding(0, dp(3), 0, 0);

        if (total > 0) {
            LinearProgressIndicator bar = new LinearProgressIndicator(this);
            bar.setIndicatorColor(getColor(tintRes));
            bar.setTrackColor(getColor(R.color.stats_border));
            bar.setTrackCornerRadius(dp(4));
            bar.setTrackThickness(dp(7));
            bar.setMax(100);
            bar.setProgress(percent);
            LinearLayout.LayoutParams barLayout = new LinearLayout.LayoutParams(-1, dp(7));
            barLayout.topMargin = dp(6);
            content.addView(bar, barLayout);
        }

        row.addView(content, contentLayout);
        parent.addView(row, rowLayout);
    }

    private void renderHero(String totalTime, String activeDays, String completedDays,
            String streak, int todayPercent) {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18), dp(18), dp(18), dp(16));
        hero.setBackgroundResource(R.drawable.bg_stats_hero);
        hero.setElevation(dp(1));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        TextView eyebrow = dashboardText(leftCol, "BÁO CÁO HỌC TẬP", 10, R.color.header_background, true);
        eyebrow.setLetterSpacing(0.1f);
        eyebrow.setPadding(dp(10), dp(5), dp(10), dp(5));
        eyebrow.setBackground(roundedBackground(0xFFEEF2FF, 0xFFD8E1F8, 20));

        TextView caption = dashboardText(leftCol, "Tổng thời gian học", 13, R.color.stats_muted, false);
        caption.setPadding(0, dp(12), 0, 0);

        TextView duration = dashboardText(leftCol, totalTime, 28, R.color.stats_text, true);
        duration.setPadding(0, dp(4), 0, 0);

        LinearLayout.LayoutParams leftLayout = new LinearLayout.LayoutParams(0, -2, 1);
        leftLayout.setMarginEnd(dp(12));
        topRow.addView(leftCol, leftLayout);

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.CENTER_HORIZONTAL);

        android.widget.FrameLayout ringFrame = new android.widget.FrameLayout(this);
        int ringSize = dp(76);
        CircularProgressIndicator ring = new CircularProgressIndicator(this);
        ring.setIndicatorSize(ringSize);
        ring.setTrackThickness(dp(7));
        ring.setTrackCornerRadius(dp(4));
        ring.setTrackColor(0xFFE6EAF2);
        boolean goalMetToday = todayPercent >= 100;
        ring.setIndicatorColor(getColor(goalMetToday ? R.color.stats_cyan : R.color.header_background));
        ring.setMax(100);
        ring.setProgress(todayPercent >= 0 ? todayPercent : 0);
        android.widget.FrameLayout.LayoutParams ringParams =
                new android.widget.FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER);
        ringFrame.addView(ring, ringParams);

        ImageView centerIcon = new ImageView(this);
        centerIcon.setImageResource(goalMetToday ? R.drawable.ic_trophy : R.drawable.ic_chart);
        centerIcon.setImageTintList(ColorStateList.valueOf(
                getColor(goalMetToday ? R.color.stats_cyan : R.color.header_background)));
        centerIcon.setBackground(roundedBackground(0xFFFFFFFF, 0xFFEDF0F6, 26));
        centerIcon.setPadding(dp(13), dp(13), dp(13), dp(13));
        centerIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        android.widget.FrameLayout.LayoutParams iconParams =
                new android.widget.FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER);
        ringFrame.addView(centerIcon, iconParams);

        rightCol.addView(ringFrame, new LinearLayout.LayoutParams(ringSize, ringSize));
        String ringText = todayPercent >= 100 ? "Đạt mục tiêu"
                : todayPercent >= 0 ? todayPercent + "% hôm nay" : "Hôm nay";
        TextView ringCaption = dashboardText(rightCol, ringText, 10,
                goalMetToday ? R.color.stats_cyan : R.color.stats_muted, true);
        ringCaption.setPadding(0, dp(5), 0, 0);
        topRow.addView(rightCol, new LinearLayout.LayoutParams(-2, -2));

        hero.addView(topRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout metrics = new LinearLayout(this);
        metrics.setGravity(Gravity.CENTER_VERTICAL);
        metrics.setBackground(roundedBackground(0xFFFFFFFF, 0xFFE6EAF2, 14));
        metrics.setPadding(dp(8), dp(11), dp(8), dp(11));
        LinearLayout.LayoutParams metricsLayout = new LinearLayout.LayoutParams(-1, -2);
        metricsLayout.topMargin = dp(14);
        addHeroMetric(metrics, R.drawable.ic_calendar, R.color.header_background, "NGÀY HỌC", activeDays);
        addHeroDivider(metrics);
        addHeroMetric(metrics, R.drawable.ic_target, R.color.stats_cyan, "ĐẠT MỤC TIÊU", completedDays);
        addHeroDivider(metrics);
        addHeroMetric(metrics, R.drawable.ic_fire, R.color.stats_warning, "CHUỖI HIỆN TẠI", streak);
        hero.addView(metrics, metricsLayout);

        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(14);
        body.addView(hero, layout);
    }

    private void addHeroDivider(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(0xFFE6EAF2);
        LinearLayout.LayoutParams dividerLayout = new LinearLayout.LayoutParams(dp(1), dp(34));
        dividerLayout.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(divider, dividerLayout);
    }

    private void addHeroMetric(LinearLayout parent, int iconRes, int tintRes, String label, String value) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout valueRow = new LinearLayout(this);
        valueRow.setOrientation(LinearLayout.HORIZONTAL);
        valueRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(getColor(tintRes)));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLayout = new LinearLayout.LayoutParams(dp(14), dp(14));
        iconLayout.setMarginEnd(dp(4));
        valueRow.addView(icon, iconLayout);
        dashboardText(valueRow, value, 15, R.color.stats_text, true);
        item.addView(valueRow, new LinearLayout.LayoutParams(-2, -2));
        TextView caption = dashboardText(item, label, 9f, R.color.stats_muted, true);
        caption.setPadding(0, dp(4), 0, 0);
        parent.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void addMilestoneTile(LinearLayout parent, int iconRes, String label,
            String value, int tintRes, int bgColor, boolean last) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setBackground(roundedBackground(0xFFF8FAFC,
                0xFFE6EAF2, 14));
        tile.setPadding(dp(8), dp(12), dp(8), dp(12));

        ImageView icon = iconBadge(iconRes, getColor(tintRes), bgColor, 36, 9);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));

        TextView amount = dashboardText(tile, value, 20, R.color.stats_text, true);
        amount.setPadding(0, dp(8), 0, 0);
        TextView caption = dashboardText(tile, label, 11, R.color.stats_muted, false);
        caption.setPadding(0, dp(2), 0, 0);

        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -2, 1);
        if (!last) layout.setMarginEnd(dp(8));
        parent.addView(tile, layout);
    }

    private LinearLayout dashboardCard(String title, int iconRes, int iconTint, int iconBg) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(getColor(R.color.white));
        card.setStrokeColor(0xFFE6EAF2);
        card.setStrokeWidth(dp(1));
        card.setRadius(dp(20));
        card.setCardElevation(dp(0));
        card.setUseCompatPadding(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        ImageView badge = iconBadge(iconRes, iconTint, iconBg, 32, 8);
        LinearLayout.LayoutParams badgeLayout = new LinearLayout.LayoutParams(dp(32), dp(32));
        badgeLayout.setMarginEnd(dp(10));
        heading.addView(badge, badgeLayout);

        TextView titleView = dashboardText(heading, title, 16, R.color.stats_text, true);
        ViewCompat.setAccessibilityHeading(titleView, true);
        content.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        card.addView(content, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(14);
        body.addView(card, layout);
        return content;
    }

    private ImageView iconBadge(int iconRes, int iconTint, int bgColor, int sizeDp, int padDp) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(iconTint));
        icon.setBackground(roundedBackground(bgColor, 0x00000000, sizeDp / 3f));
        icon.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }

    private void statusBanner(LinearLayout parent, String message, int bgColor, int strokeColor, int textColorRes) {
        TextView note = new TextView(this);
        note.setText(message);
        note.setTextSize(12);
        note.setTextColor(getColor(textColorRes));
        note.setLineSpacing(dp(2), 1f);
        note.setBackground(roundedBackground(bgColor, strokeColor, 12));
        note.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(10);
        parent.addView(note, layout);
    }

    private TextView dashboardText(LinearLayout parent, String value, float size,
            int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(getColor(color));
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
        long totalMinutes = Math.round(minutes);
        long hours = totalMinutes / 60;
        long remainder = totalMinutes % 60;
        return hours == 0 ? totalMinutes + " phút"
                : String.format(Locale.getDefault(), "%d giờ %02d phút", hours, remainder);
    }

    private String formatCompactDuration(double minutes) {
        long totalMinutes = Math.round(minutes);
        long hours = totalMinutes / 60;
        long remainder = totalMinutes % 60;
        return hours == 0 ? totalMinutes + "p" : hours + "g " + remainder + "p";
    }
}
