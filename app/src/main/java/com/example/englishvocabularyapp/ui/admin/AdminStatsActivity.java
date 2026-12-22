package com.example.englishvocabularyapp.ui.admin;

import android.app.ActivityOptions;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityAdminStatsBinding;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class AdminStatsActivity extends AppCompatActivity {
    private static final TimeZone STATS_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private ActivityAdminStatsBinding binding;
    private Calendar customStartDate;
    private Calendar customEndDate;
    private int rangeMode;
    private int statsRequestId;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        binding = ActivityAdminStatsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        int headerTop = binding.headerBar.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            binding.headerBar.setPadding(binding.headerBar.getPaddingLeft(),
                    headerTop + bars.top, binding.headerBar.getPaddingRight(),
                    binding.headerBar.getPaddingBottom());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });

        binding.adminBottomNav.getRoot().setSelectedItemId(R.id.nav_admin_stats);
        binding.adminBottomNav.getRoot().setOnItemSelectedListener(item -> {
            openAdminSection(item.getItemId());
            return false;
        });
        binding.adminAvatar.setOnClickListener(view ->
                openAdminSection(R.id.nav_admin_profile));
        binding.statsRetry.setOnClickListener(view -> loadStats());
        customEndDate = today();
        customStartDate = (Calendar) customEndDate.clone();
        customStartDate.add(Calendar.DAY_OF_YEAR, -6);
        binding.dailyActivityRange.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view,
                                               int position, long id) {
                        if (rangeMode == position) {
                            return;
                        }
                        rangeMode = position;
                        binding.customDateRange.setVisibility(
                                position == 3 ? View.VISIBLE : View.GONE);
                        updateDateButtons();
                        loadStats();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });
        binding.startDateButton.setOnClickListener(view -> chooseDate(true));
        binding.endDateButton.setOnClickListener(view -> chooseDate(false));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            AdminHeaderAvatar.load(this, binding.adminAvatar);
            loadStats();
        }
    }

    private void openAdminSection(int section) {
        Intent intent;
        if (section == R.id.nav_admin_stats) {
            return;
        } else if (section == R.id.nav_admin_users) {
            intent = new Intent(this, AdminUsersActivity.class);
        } else if (section == R.id.nav_admin_profile) {
            intent = new Intent(this, AdminProfileActivity.class);
        } else {
            intent = new Intent(this, AdminHomeActivity.class);
            intent.putExtra(AdminHomeActivity.EXTRA_ADMIN_SECTION, section);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        ActivityOptions options = ActivityOptions.makeCustomAnimation(
                this, R.anim.tab_enter, R.anim.tab_exit);
        startActivity(intent, options.toBundle());
        finish();
    }

    private void loadStats() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        int requestId = ++statsRequestId;
        DateRange range = selectedRange();
        if (range == null || range.days() > 366) {
            binding.statsLoading.setVisibility(View.GONE);
            binding.statsError.setText(R.string.admin_stats_date_range_error);
            binding.statsError.setVisibility(View.VISIBLE);
            binding.statsRetry.setVisibility(View.GONE);
            return;
        }
        binding.statsLoading.setVisibility(View.VISIBLE);
        binding.statsError.setVisibility(View.GONE);
        binding.statsRetry.setVisibility(View.GONE);
        AdminOverviewStats.load(formatIso(range.start), formatIso(range.end))
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed() || requestId != statsRequestId) {
                        return;
                    }
                    binding.statsLoading.setVisibility(View.GONE);
                    if (!task.isSuccessful()) {
                        binding.statsError.setText(R.string.admin_stats_range_load_error);
                        binding.statsError.setVisibility(View.VISIBLE);
                        binding.statsRetry.setVisibility(View.VISIBLE);
                        return;
                    }
                    AdminOverviewStats stats = task.getResult();
                    NumberFormat format = NumberFormat.getIntegerInstance(new Locale("vi", "VN"));
                    binding.accountCount.setText(format.format(stats.accounts));
                    binding.topicCount.setText(format.format(stats.topics));
                    binding.wordCount.setText(format.format(stats.words));
                    binding.dailyActivityChart.setPoints(stats.dailyActivity);
                    double average = stats.dailyActivity.stream()
                            .mapToDouble(point -> point.percentage)
                            .average()
                            .orElse(0);
                    binding.dailyActivitySummary.setText(
                            getString(R.string.admin_stats_dau_average, average));
                });
    }

    private DateRange selectedRange() {
        Calendar end = today();
        Calendar start = (Calendar) end.clone();
        if (rangeMode == 1) {
            start.set(Calendar.DAY_OF_MONTH, 1);
        } else if (rangeMode == 2) {
            start.set(Calendar.DAY_OF_YEAR, 1);
        } else if (rangeMode == 3) {
            start = (Calendar) customStartDate.clone();
            end = (Calendar) customEndDate.clone();
        } else {
            start.add(Calendar.DAY_OF_YEAR, -6);
        }
        return start.after(end) ? null : new DateRange(start, end);
    }

    private void chooseDate(boolean startDate) {
        Calendar selected = startDate ? customStartDate : customEndDate;
        CalendarConstraints.Builder constraints =
                new CalendarConstraints.Builder()
                        .setEnd(today().getTimeInMillis());
        MaterialDatePicker<Long> picker =
                MaterialDatePicker.Builder.datePicker()
                        .setTitleText(startDate ? R.string.admin_stats_start_date_picker_title
                                : R.string.admin_stats_end_date_picker_title)
                        .setSelection(selected.getTimeInMillis())
                        .setCalendarConstraints(constraints.build())
                        .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            Calendar result = today();
            result.setTimeInMillis(selection);
            if (startDate) {
                customStartDate = result;
                if (customEndDate.before(customStartDate)) {
                    customEndDate = (Calendar) customStartDate.clone();
                }
            } else {
                customEndDate = result;
                if (customStartDate.after(customEndDate)) {
                    customStartDate = (Calendar) customEndDate.clone();
                }
            }
            updateDateButtons();
            loadStats();
        });
        picker.show(getSupportFragmentManager(), "admin_stats_date");
    }

    private void updateDateButtons() {
        binding.startDateButton.setText(getString(R.string.admin_stats_start_date_value,
                formatDate(customStartDate.getTime())));
        binding.endDateButton.setText(getString(R.string.admin_stats_end_date_value,
                formatDate(customEndDate.getTime())));
    }

    private static Calendar today() {
        Calendar calendar = Calendar.getInstance(STATS_TIME_ZONE, Locale.US);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar;
    }

    private static String formatIso(Calendar calendar) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(STATS_TIME_ZONE);
        return format.format(calendar.getTime());
    }

    private static String formatDate(Date date) {
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy", new Locale("vi", "VN"));
        format.setTimeZone(STATS_TIME_ZONE);
        return format.format(date);
    }

    private static final class DateRange {
        final Calendar start;
        final Calendar end;

        DateRange(Calendar start, Calendar end) {
            this.start = start;
            this.end = end;
        }

        int days() {
            return (int) ((end.getTimeInMillis() - start.getTimeInMillis())
                    / 86_400_000L) + 1;
        }
    }
}
