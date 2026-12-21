package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class StreakActivity extends SangActivity {
    private static final int MIN_CALENDAR_YEAR = 2000;
    private String uid;
    private StreakManager.Result streak;
    private long dataNow;
    private Calendar selectedMonth;
    private TextView monthLabel;
    private LinearLayout calendarContent;

    @Override
    int activeTab() {
        return R.id.nav_home;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) {
            finish();
            return;
        }
        screen("Chuỗi học tập", true, false);
        loadData();
    }

    private void loadData() {
        body.removeAllViews();
        text(section("Chuỗi học tập", R.color.peach), "Đang tải dữ liệu chuỗi…");

        FirebaseManager firebase = FirebaseManager.getInstance();
        firebase.getFirestore().collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnCompleteListener(this, profileTask -> {
                    if (!uid.equals(firebase.getCurrentUid())) {
                        finish();
                        return;
                    }
                    if (!profileTask.isSuccessful()) {
                        showError("Không thể tải mục tiêu học tập. Hãy kiểm tra kết nối rồi thử lại.");
                        return;
                    }

                    DocumentSnapshot profile = profileTask.getResult();
                    Long configuredGoal = profile != null && profile.exists()
                            ? profile.getLong("dailyGoalMinutes") : null;
                    int goal = configuredGoal != null && configuredGoal > 0
                            ? configuredGoal.intValue() : Constants.DEFAULT_DAILY_GOAL_MINUTES;

                    firebase.getFirestore().collection(Constants.COLLECTION_DAILY_STATS)
                            .whereEqualTo("uid", uid).get()
                            .addOnCompleteListener(this, statsTask -> {
                                if (!uid.equals(firebase.getCurrentUid())) {
                                    finish();
                                    return;
                                }
                                if (!statsTask.isSuccessful() || statsTask.getResult() == null) {
                                    showError("Không thể tải lịch sử học tập. Hãy kiểm tra kết nối rồi thử lại.");
                                    return;
                                }

                                Map<String, Double> dailyMinutes = new HashMap<>();
                                Set<String> metDates = new HashSet<>();
                                for (DocumentSnapshot row : statsTask.getResult()) {
                                    String date = row.getString("date");
                                    if (date == null) continue;
                                    Object minutes = row.get("minutesLearned");
                                    if (minutes instanceof Number) {
                                        dailyMinutes.put(date, ((Number) minutes).doubleValue());
                                    }
                                    if (Boolean.TRUE.equals(row.getBoolean("goalMet"))) {
                                        metDates.add(date);
                                    }
                                }
                                render(goal, dailyMinutes, metDates);
                            });
                });
    }

    private void render(int goal, Map<String, Double> dailyMinutes, Set<String> metDates) {
        body.removeAllViews();
        dataNow = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                .getTimeInMillis();
        streak = StreakManager.calculate(dailyMinutes, metDates, goal, dataNow);

        LinearLayout overview = section("Tiến độ chuỗi", R.color.peach, R.drawable.ic_fire);
        metricRow(overview, "Chuỗi hiện tại", streak.currentStreak + " ngày",
                "Kỷ lục cá nhân", streak.longestStreak + " ngày");
        String status;
        if (streak.todayCompleted) {
            status = "Bạn đã đạt mục tiêu hôm nay. Chuỗi đang được duy trì!";
        } else if (streak.currentStreak > 0) {
            status = "Học đủ " + goal + " phút hôm nay để nối tiếp chuỗi hiện tại.";
        } else {
            status = "Học đủ " + goal + " phút hôm nay để bắt đầu một chuỗi mới.";
        }
        TextView todayStatus = text(overview, status);
        todayStatus.setTextColor(getColor(R.color.text_primary));

        LinearLayout calendar = section("Lịch theo tháng", R.color.surface);
        selectedMonth = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        selectedMonth.setTimeInMillis(dataNow);
        selectedMonth.set(Calendar.DAY_OF_MONTH, 1);
        selectedMonth.set(Calendar.HOUR_OF_DAY, 12);
        selectedMonth.set(Calendar.MINUTE, 0);
        selectedMonth.set(Calendar.SECOND, 0);
        selectedMonth.set(Calendar.MILLISECOND, 0);

        LinearLayout monthControls = new LinearLayout(this);
        monthControls.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton previousMonth = monthButton("‹", "Tháng trước");
        previousMonth.setOnClickListener(view -> moveMonth(-1));
        monthControls.addView(previousMonth, new LinearLayout.LayoutParams(dp(48), dp(44)));

        monthLabel = new TextView(this);
        monthLabel.setGravity(Gravity.CENTER);
        monthLabel.setTextColor(getColor(R.color.text_primary));
        monthLabel.setTextSize(16);
        monthLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        monthLabel.setClickable(true);
        monthLabel.setFocusable(true);
        monthLabel.setOnClickListener(view -> showMonthPicker());
        monthControls.addView(monthLabel, new LinearLayout.LayoutParams(0, -2, 1f));

        MaterialButton nextMonth = monthButton("›", "Tháng sau");
        nextMonth.setOnClickListener(view -> moveMonth(1));
        monthControls.addView(nextMonth, new LinearLayout.LayoutParams(dp(48), dp(44)));
        calendar.addView(monthControls);

        calendarContent = new LinearLayout(this);
        calendarContent.setOrientation(LinearLayout.VERTICAL);
        calendar.addView(calendarContent, new LinearLayout.LayoutParams(-1, -2));
        updateMonthView(previousMonth, nextMonth);
    }

    private MaterialButton monthButton(String label, String description) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label);
        button.setContentDescription(description);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(0, 0, 0, 0);
        return button;
    }

    private void moveMonth(int offset) {
        if (offset < 0 && selectedMonth.get(Calendar.YEAR) == MIN_CALENDAR_YEAR
                && selectedMonth.get(Calendar.MONTH) == Calendar.JANUARY) return;
        selectedMonth.add(Calendar.MONTH, offset);
        Calendar current = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        if (selectedMonth.after(current)) {
            selectedMonth.setTimeInMillis(current.getTimeInMillis());
            selectedMonth.set(Calendar.DAY_OF_MONTH, 1);
        }
        LinearLayout controls = (LinearLayout) monthLabel.getParent();
        updateMonthView((MaterialButton) controls.getChildAt(0),
                (MaterialButton) controls.getChildAt(2));
    }

    private void updateMonthView(MaterialButton previousMonth, MaterialButton nextMonth) {
        int year = selectedMonth.get(Calendar.YEAR);
        int month = selectedMonth.get(Calendar.MONTH);
        monthLabel.setText(String.format(java.util.Locale.getDefault(),
                "Tháng %02d năm %d", month + 1, year));

        Calendar current = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        nextMonth.setEnabled(year < current.get(Calendar.YEAR)
                || month < current.get(Calendar.MONTH));
        calendarContent.removeAllViews();

        Calendar day = (Calendar) selectedMonth.clone();
        int completedCount = 0;
        int dayCount = day.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int date = 1; date <= dayCount; date++) {
            day.set(Calendar.DAY_OF_MONTH, date);
            if (streak.completedDates.contains(StudyClock.date(day.getTimeInMillis()))) {
                completedCount++;
            }
        }
        badge(calendarContent, "Đạt mục tiêu " + completedCount + " ngày trong tháng",
                R.drawable.bg_mint, R.color.secondary);

        StreakCalendarView chart = new StreakCalendarView(this, streak.completedDates,
                year, month, dataNow);
        LinearLayout.LayoutParams chartLayout = new LinearLayout.LayoutParams(-1, dp(220));
        chartLayout.topMargin = dp(8);
        calendarContent.addView(chart, chartLayout);
        TextView legend = text(calendarContent,
                "Ô màu xanh là ngày đạt mục tiêu; viền cam đánh dấu hôm nay.");
        legend.setTextSize(13);

        previousMonth.setEnabled(year > MIN_CALENDAR_YEAR || month > Calendar.JANUARY);
    }

    private void showMonthPicker() {
        Calendar current = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        int currentYear = current.get(Calendar.YEAR);
        NumberPicker monthPicker = new NumberPicker(this);
        NumberPicker yearPicker = new NumberPicker(this);
        yearPicker.setMinValue(MIN_CALENDAR_YEAR);
        yearPicker.setMaxValue(currentYear);
        yearPicker.setValue(selectedMonth.get(Calendar.YEAR));
        setMonthValues(monthPicker, selectedMonth.get(Calendar.MONTH) + 1);
        int maximumMonth = selectedMonth.get(Calendar.YEAR) == currentYear
                ? current.get(Calendar.MONTH) + 1 : 12;
        setMaximumMonth(monthPicker, maximumMonth);
        yearPicker.setOnValueChangedListener((picker, oldValue, newValue) -> {
            int maxMonth = newValue == currentYear ? current.get(Calendar.MONTH) + 1 : 12;
            setMaximumMonth(monthPicker, maxMonth);
        });

        LinearLayout pickers = new LinearLayout(this);
        pickers.setGravity(Gravity.CENTER);
        pickers.setPadding(dp(16), dp(8), dp(16), dp(8));
        pickers.addView(monthPicker, new LinearLayout.LayoutParams(0, dp(160), 1f));
        pickers.addView(yearPicker, new LinearLayout.LayoutParams(0, dp(160), 1f));
        new MaterialAlertDialogBuilder(this)
                .setTitle("Chọn tháng")
                .setView(pickers)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Chọn", (dialog, which) -> {
                    selectedMonth.set(Calendar.YEAR, yearPicker.getValue());
                    selectedMonth.set(Calendar.MONTH, monthPicker.getValue() - 1);
                    selectedMonth.set(Calendar.DAY_OF_MONTH, 1);
                    LinearLayout controls = (LinearLayout) monthLabel.getParent();
                    updateMonthView((MaterialButton) controls.getChildAt(0),
                            (MaterialButton) controls.getChildAt(2));
                })
                .show();
    }

    private void setMonthValues(NumberPicker picker, int selectedMonth) {
        picker.setMinValue(1);
        picker.setMaxValue(12);
        String[] values = new String[12];
        for (int month = 1; month <= 12; month++) {
            values[month - 1] = "Tháng " + month;
        }
        picker.setDisplayedValues(values);
        picker.setValue(selectedMonth);
    }

    private void setMaximumMonth(NumberPicker picker, int maximumMonth) {
        int selectedMonth = Math.min(picker.getValue(), maximumMonth);
        picker.setDisplayedValues(null);
        picker.setMinValue(1);
        picker.setMaxValue(maximumMonth);
        String[] values = new String[maximumMonth];
        for (int month = 1; month <= maximumMonth; month++) {
            values[month - 1] = "Tháng " + month;
        }
        picker.setDisplayedValues(values);
        picker.setValue(selectedMonth);
    }

    private void showError(String message) {
        body.removeAllViews();
        LinearLayout error = section("Chưa thể hiển thị chuỗi", R.color.rose);
        text(error, message);
        primary("Thử lại", this::loadData);
    }

    private void metricRow(LinearLayout parent, String firstLabel, String first,
            String secondLabel, String second) {
        LinearLayout row = new LinearLayout(this);
        metric(row, firstLabel, first, R.drawable.bg_tint, R.color.primary_dark, false);
        metric(row, secondLabel, second, R.drawable.bg_mint, R.color.secondary, true);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        parent.addView(row, layout);
    }

    private void metric(LinearLayout row, String label, String value, int background, int tint,
            boolean second) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundResource(background);
        column.setPadding(dp(12), dp(6), dp(12), dp(6));
        TextView amount = text(column, value);
        amount.setTextColor(getColor(tint));
        amount.setTextSize(23);
        amount.setTypeface(null, android.graphics.Typeface.BOLD);
        text(column, label).setTextSize(14);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -1, 1f);
        if (second) layout.setMarginStart(dp(8));
        row.addView(column, layout);
    }
}
