package com.example.englishvocabularyapp.ui.user;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.NumberPicker;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityStreakBinding;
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
    private ActivityStreakBinding binding;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) {
            finish();
            return;
        }
        screen(getString(R.string.streak_title), R.layout.activity_streak);
        binding = ActivityStreakBinding.bind(findViewById(R.id.sectionRoot));
        loadData();
    }

    private void loadData() {
        binding.streakContent.setVisibility(View.GONE);
        body.findViewById(R.id.sectionNotice).setVisibility(View.GONE);
        body.findViewById(R.id.sectionRetry).setVisibility(View.GONE);
        TextView loading = body.findViewById(R.id.streakLoading);
        loading.setText(R.string.streak_loading);
        loading.setGravity(Gravity.CENTER);
        loading.setVisibility(View.VISIBLE);

        FirebaseManager firebase = FirebaseManager.getInstance();
        firebase.getFirestore().collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnCompleteListener(this, profileTask -> {
                    if (!uid.equals(firebase.getCurrentUid())) {
                        finish();
                        return;
                    }
                    if (!profileTask.isSuccessful()) {
                        showError(getString(R.string.streak_profile_load_error));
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
                                    showError(getString(R.string.streak_stats_load_error));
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
        body.findViewById(R.id.streakLoading).setVisibility(View.GONE);
        dataNow = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                .getTimeInMillis();
        streak = StreakManager.calculate(dailyMinutes, metDates, goal, dataNow);

        binding.streakContent.setVisibility(View.VISIBLE);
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
        View pickers = getLayoutInflater().inflate(R.layout.dialog_streak_month, null);
        NumberPicker monthPicker = pickers.findViewById(R.id.monthPicker);
        NumberPicker yearPicker = pickers.findViewById(R.id.yearPicker);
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

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.streak_select_month)
                .setView(pickers)
                .setNegativeButton(R.string.personal_cancel, null)
                .setPositiveButton(R.string.streak_choose_month, (dialog, which) -> {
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
            values[month - 1] = getString(R.string.streak_picker_month_label, month);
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
            values[month - 1] = getString(R.string.streak_picker_month_label, month);
        }
        picker.setDisplayedValues(values);
        picker.setValue(selectedMonth);
    }

    private void showError(String message) {
        body.findViewById(R.id.streakLoading).setVisibility(View.GONE);
        showNotice(getString(R.string.streak_unavailable), message, R.color.rose);
        showAction(R.id.sectionRetry, getString(R.string.streak_retry), this::loadData);
    }
}
