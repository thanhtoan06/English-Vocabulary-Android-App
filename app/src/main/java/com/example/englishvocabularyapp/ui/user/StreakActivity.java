package com.example.englishvocabularyapp.ui.user;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.NumberPicker;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ContentStreakBinding;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class StreakActivity extends LearningSectionActivity {
    private static final int MIN_CALENDAR_YEAR = 2000;
    private String uid;
    private StreakManager.Result streak;
    private long dataNow;
    private Calendar selectedMonth;
    private ContentStreakBinding binding;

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
        text("Đang tải lịch sử học tập…").setGravity(Gravity.CENTER);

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

        binding = ContentStreakBinding.inflate(getLayoutInflater(), body, true);
        binding.currentStreak.setText(getString(R.string.streak_duration, streak.currentStreak));
        binding.record.setText(getString(R.string.streak_record, streak.longestStreak));
        if (streak.todayCompleted) {
            binding.todayStatus.setText(R.string.streak_complete);
            binding.todayStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    R.drawable.ic_streak_complete, 0, 0, 0);
        } else {
            Double minutes = dailyMinutes.get(StudyClock.date(dataNow));
            int learned = minutes == null ? 0 : Math.max(0, minutes.intValue());
            int message = streak.currentStreak > 0 ? R.string.streak_continue : R.string.streak_start;
            binding.todayStatus.setText(getString(message, Math.max(1, goal - learned)));
            binding.todayStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    R.drawable.ic_target, 0, 0, 0);
            binding.todayStatus.setCompoundDrawableTintList(
                    ColorStateList.valueOf(getColor(R.color.accent_amber)));
        }

        selectedMonth = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        selectedMonth.setTimeInMillis(dataNow);
        selectedMonth.set(Calendar.DAY_OF_MONTH, 1);
        binding.previousMonth.setOnClickListener(view -> moveMonth(-1));
        binding.nextMonth.setOnClickListener(view -> moveMonth(1));
        binding.monthLabel.setOnClickListener(view -> showMonthPicker());
        updateMonthView();
    }

    private void moveMonth(int offset) {
        selectedMonth.add(Calendar.MONTH, offset);
        updateMonthView();
    }

    private void updateMonthView() {
        int year = selectedMonth.get(Calendar.YEAR);
        int month = selectedMonth.get(Calendar.MONTH);
        binding.monthLabel.setText(getString(R.string.streak_month, month + 1, year));
        Calendar current = Calendar.getInstance(selectedMonth.getTimeZone());
        current.setTimeInMillis(dataNow);
        setMonthButtonEnabled(binding.previousMonth,
                year > MIN_CALENDAR_YEAR || month > Calendar.JANUARY);
        setMonthButtonEnabled(binding.nextMonth,
                year < current.get(Calendar.YEAR) || month < current.get(Calendar.MONTH));

        int completed = binding.calendar.setMonth(selectedMonth, streak.completedDates, dataNow);
        binding.monthCount.setText(getString(R.string.streak_month_count, completed));
    }

    private void setMonthButtonEnabled(View button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.25f);
    }

    private void showMonthPicker() {
        Calendar current = Calendar.getInstance(selectedMonth.getTimeZone());
        current.setTimeInMillis(dataNow);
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
                    updateMonthView();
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
}
