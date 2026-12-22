package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyReviewBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class VocabularyReviewActivity extends AppCompatActivity {
    static final String MODE_DUE = "due";
    static final String MODE_MASTERED = "mastered";
    static final String MODE_REVIEWED_TODAY = "reviewed_today";
    static final String MODE_HISTORY = "history";
    private static final String EXTRA_MODE = "review_mode";

    private ActivityVocabularyReviewBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private List<Word> allWords;
    private List<Word> words;
    private VocabularyWordAdapter wordAdapter;
    private String mode;
    private Calendar selectedDate;
    private String requestedHistoryDate;
    private boolean historyLoading;
    private boolean historyFailed;
    private int historyRequest;
    private final Set<String> historyWordIds = new HashSet<>();
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    static Intent intent(Context context, String mode) {
        return new Intent(context, VocabularyReviewActivity.class).putExtra(EXTRA_MODE, mode);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        mode = getIntent().getStringExtra(EXTRA_MODE);
        if (!MODE_DUE.equals(mode)
                && !MODE_MASTERED.equals(mode)
                && !MODE_HISTORY.equals(mode)
                && !MODE_REVIEWED_TODAY.equals(mode)) {
            Toast.makeText(this, R.string.vocabulary_review_mode_invalid, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        store = new VocabularyStore(this);
        binding = ActivityVocabularyReviewBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(binding.getRoot());
        new WindowInsetsControllerCompat(getWindow(), binding.getRoot())
                .setAppearanceLightStatusBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            return insets;
        });
        binding.btnBack.setOnClickListener(view -> finish());
        selectedDate = Calendar.getInstance(
                TimeZone.getTimeZone("Asia/Ho_Chi_Minh"), Locale.getDefault());
        selectedDate.set(Calendar.HOUR_OF_DAY, 12);
        selectedDate.set(Calendar.MINUTE, 0);
        selectedDate.set(Calendar.SECOND, 0);
        selectedDate.set(Calendar.MILLISECOND, 0);
        binding.btnPreviousDate.setOnClickListener(view -> changeSelectedDate(-1));
        binding.btnNextDate.setOnClickListener(view -> changeSelectedDate(1));
        binding.btnSelectDate.setOnClickListener(view -> chooseDate());
        binding.btnJumpToday.setOnClickListener(view -> jumpToToday());
        binding.content.wordFilters.getRoot().setVisibility(View.GONE);
        binding.content.btnPrimary.setOnClickListener(view -> {
            boolean historical = MODE_HISTORY.equals(mode) || isPastSelectedDate();
            if (historical && historyFailed) {
                requestedHistoryDate = null;
                render();
            } else if (historical
                    && !historyLoading && words != null && !words.isEmpty()) {
                openFlashcards();
            } else if (StudyClock.dayOf(selectedDate.getTimeInMillis()) == StudyClock.today()) {
                openFlashcards();
            }
        });
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store == null || !store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        store.data.observe(dataChanged);
        dataChanged.run();
        catalogWatch = CatalogRepository.watch(this, dataChanged);
    }

    @Override
    protected void onPause() {
        if (catalogWatch != null) {
            catalogWatch.remove();
            catalogWatch = null;
        }
        if (store != null) store.data.remove(dataChanged);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (wordAdapter != null) wordAdapter.close();
        super.onDestroy();
    }

    private void render() {
        if (MODE_HISTORY.equals(mode)) {
            binding.dateNavigation.setVisibility(View.VISIBLE);
            long day = StudyClock.dayOf(selectedDate.getTimeInMillis());
            long today = StudyClock.today();
            binding.btnNextDate.setEnabled(day < today);
            binding.tvTomorrowPreview.setVisibility(View.GONE);
            binding.btnJumpToday.setVisibility(day < today ? View.VISIBLE : View.GONE);
            binding.reviewMetaRow.setVisibility(day < today ? View.VISIBLE : View.GONE);
            updateDateButton();
            renderHistoryDate();
            return;
        }
        if (MODE_DUE.equals(mode)) {
            renderDueDate();
            return;
        }

        int title;
        String description;
        boolean mastered = MODE_MASTERED.equals(mode);
        allWords = store.reviewed(mastered);
        title = mastered ? R.string.vocabulary_mastered_title
                : R.string.vocabulary_reviewed_title;
        description = getString(R.string.total_words, allWords.size());
        binding.content.btnPrimary.setText(R.string.vocabulary_study_by_flashcard);
        binding.tvTitle.setText(title);
        binding.content.tvDescription.setText(description);
        binding.dateNavigation.setVisibility(View.GONE);
        binding.reviewMetaRow.setVisibility(View.GONE);
        binding.progressHistory.setVisibility(View.GONE);
        binding.content.wordFilters.getRoot().setVisibility(View.GONE);
        words = allWords;
        renderWordList();
        binding.content.btnPrimary.setVisibility(words.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderDueDate() {
        binding.dateNavigation.setVisibility(View.VISIBLE);
        binding.progressHistory.setVisibility(View.GONE);
        updateDateButton();
        long selectedDay = StudyClock.dayOf(selectedDate.getTimeInMillis());
        long today = StudyClock.today();
        updateMetaRow(selectedDay, today);
        if (selectedDay < today) {
            renderHistoryDate();
            return;
        }

        binding.tvTitle.setText(selectedDay == today
                ? R.string.vocabulary_due_title : R.string.review_due_date_title);
        allWords = selectedDay == today ? store.dueWords() : store.dueOnDay(selectedDay);
        if (selectedDay == today) {
            int overdue = 0;
            for (Word word : allWords) {
                if (store.overdueDays(word) > 0) overdue++;
            }
            if (allWords.isEmpty()) {
                binding.content.tvDescription.setText(R.string.vocabulary_due_empty);
            } else if (overdue > 0) {
                binding.content.tvDescription.setText(
                        getString(R.string.review_due_breakdown, allWords.size(), overdue));
            } else {
                binding.content.tvDescription.setText(
                        getString(R.string.vocabulary_due_count, allWords.size()));
            }
        } else {
            binding.content.tvDescription.setText(allWords.isEmpty()
                    ? getString(R.string.review_due_date_empty)
                    : getString(R.string.review_due_date_count, allWords.size()));
        }
        binding.content.btnPrimary.setText(selectedDay == today && allWords.isEmpty()
                ? R.string.review_explore_decks : R.string.vocabulary_due_start);
        binding.content.wordFilters.getRoot().setVisibility(View.GONE);
        words = allWords;
        renderWordList();
        binding.content.btnPrimary.setVisibility(
                selectedDay == today ? View.VISIBLE : View.GONE);
    }

    private void renderHistoryDate() {
        String date = StudyClock.date(selectedDate.getTimeInMillis());
        binding.tvTitle.setText(R.string.review_history_title);
        if (!date.equals(requestedHistoryDate)) {
            loadHistory(date);
        }
        if (historyLoading) {
            binding.progressHistory.setVisibility(View.VISIBLE);
            binding.content.tvDescription.setText(R.string.review_history_loading);
            binding.content.wordFilters.getRoot().setVisibility(View.GONE);
            binding.content.emptyState.setVisibility(View.GONE);
            binding.content.listWords.setVisibility(View.GONE);
            binding.content.btnPrimary.setVisibility(View.GONE);
            return;
        }
        binding.progressHistory.setVisibility(View.GONE);
        if (historyFailed) {
            binding.content.tvDescription.setText(R.string.review_history_load_failed);
            binding.content.wordFilters.getRoot().setVisibility(View.GONE);
            binding.content.emptyState.setVisibility(View.GONE);
            binding.content.listWords.setVisibility(View.GONE);
            binding.content.btnPrimary.setText(R.string.review_history_retry);
            binding.content.btnPrimary.setVisibility(View.VISIBLE);
            return;
        }
        allWords = wordsForIds(historyWordIds);
        binding.content.tvDescription.setText(allWords.isEmpty()
                ? getString(R.string.review_history_empty)
                : getString(R.string.review_history_count, allWords.size()));
        binding.content.btnPrimary.setText(R.string.review_again);
        binding.content.wordFilters.getRoot().setVisibility(View.GONE);
        words = allWords;
        renderWordList();
        binding.content.btnPrimary.setVisibility(words.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderWordList() {
        boolean empty = words.isEmpty();
        binding.content.listWords.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.content.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.content.tvEmptyMessage.setText(binding.content.tvDescription.getText());
        }
        boolean isDueToday = MODE_DUE.equals(mode)
                && StudyClock.dayOf(selectedDate.getTimeInMillis()) == StudyClock.today();
        if (wordAdapter != null) wordAdapter.close();
        wordAdapter = new VocabularyWordAdapter(this, words, store,
                position -> openWordDetails(words.get(position)), this::openWordDetails,
                word -> {
                    if (isDueToday) {
                        long overdue = store.overdueDays(word);
                        if (overdue > 0) {
                            return new VocabularyWordAdapter.MetaBadge(
                                    getString(R.string.review_overdue_badge, overdue), true);
                        }
                        return new VocabularyWordAdapter.MetaBadge(
                                word.topic.isEmpty() ? getString(R.string.review_due_today_badge)
                                        : word.topic, false);
                    }
                    return word.topic.isEmpty() ? null
                            : new VocabularyWordAdapter.MetaBadge(word.topic, false);
                });
        binding.content.listWords.setAdapter(wordAdapter);
        binding.content.listWords.setOnItemClickListener((parent, view, position, id) ->
                openWordDetails(words.get(position)));
    }

    private void updateMetaRow(long selectedDay, long today) {
        boolean isToday = selectedDay == today;
        int tomorrowCount = isToday ? store.dueOnDay(today + 1).size() : 0;
        boolean showTomorrow = isToday && tomorrowCount > 0;
        boolean showJump = !isToday;
        binding.tvTomorrowPreview.setVisibility(showTomorrow ? View.VISIBLE : View.GONE);
        if (showTomorrow) {
            binding.tvTomorrowPreview.setText(getString(R.string.review_tomorrow_preview, tomorrowCount));
        }
        binding.btnJumpToday.setVisibility(showJump ? View.VISIBLE : View.GONE);
        binding.reviewMetaRow.setVisibility(showTomorrow || showJump ? View.VISIBLE : View.GONE);
    }

    private void jumpToToday() {
        selectedDate = Calendar.getInstance(
                TimeZone.getTimeZone("Asia/Ho_Chi_Minh"), Locale.getDefault());
        selectedDate.set(Calendar.HOUR_OF_DAY, 12);
        selectedDate.set(Calendar.MINUTE, 0);
        selectedDate.set(Calendar.SECOND, 0);
        selectedDate.set(Calendar.MILLISECOND, 0);
        resetHistoryRequest();
        render();
    }

    private List<Word> wordsForIds(Set<String> ids) {
        ArrayList<Word> result = new ArrayList<>();
        for (Word word : store.allWords()) {
            if (ids.contains(word.id)) result.add(word);
        }
        return result;
    }

    private void loadHistory(String date) {
        requestedHistoryDate = date;
        historyLoading = true;
        historyFailed = false;
        historyWordIds.clear();
        int request = ++historyRequest;
        String uid = store.data.uid;
        FirebaseManager.getInstance().getFirestore()
                .collection(Constants.COLLECTION_DAILY_STATS)
                .document(uid + "_" + date)
                .get()
                .addOnSuccessListener(document -> {
                    if (request != historyRequest || isFinishing() || isDestroyed()
                            || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
                    Object rawWords = document.get("flashcardWords");
                    if (rawWords instanceof Map) {
                        for (Object value : ((Map<?, ?>) rawWords).values()) {
                            if (!(value instanceof Map)) continue;
                            Object wordId = ((Map<?, ?>) value).get("wordId");
                            if (wordId instanceof String) historyWordIds.add((String) wordId);
                        }
                    }
                    Object rawPracticeWords = document.get("practiceWords");
                    if (rawPracticeWords instanceof Map) {
                        for (Object value : ((Map<?, ?>) rawPracticeWords).values()) {
                            if (!(value instanceof Map)) continue;
                            Object wordId = ((Map<?, ?>) value).get("wordId");
                            if (wordId instanceof String) historyWordIds.add((String) wordId);
                        }
                    }
                    historyLoading = false;
                    renderHistoryDate();
                })
                .addOnFailureListener(error -> {
                    if (request != historyRequest || isFinishing() || isDestroyed()) return;
                    Log.e("VocabularyReview", "Cannot load review history for " + date, error);
                    historyLoading = false;
                    historyFailed = true;
                    renderHistoryDate();
                });
    }

    private void changeSelectedDate(int days) {
        selectedDate.add(Calendar.DAY_OF_YEAR, days);
        resetHistoryRequest();
        render();
    }

    private void chooseDate() {
        CalendarConstraints.Builder constraints =
                new CalendarConstraints.Builder()
                        .setEnd(System.currentTimeMillis());
        MaterialDatePicker<Long> picker =
                MaterialDatePicker.Builder.datePicker()
                        .setTitleText(R.string.vocabulary_select_date)
                        .setSelection(selectedDate.getTimeInMillis())
                        .setCalendarConstraints(constraints.build())
                        .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            selectedDate.setTimeInMillis(selection);
            selectedDate.set(Calendar.HOUR_OF_DAY, 12);
            selectedDate.set(Calendar.MINUTE, 0);
            selectedDate.set(Calendar.SECOND, 0);
            selectedDate.set(Calendar.MILLISECOND, 0);
            resetHistoryRequest();
            render();
        });
        picker.show(getSupportFragmentManager(), "review_date");
    }

    private void resetHistoryRequest() {
        historyRequest++;
        requestedHistoryDate = null;
        historyLoading = false;
        historyFailed = false;
        historyWordIds.clear();
    }

    private boolean isPastSelectedDate() {
        return selectedDate != null
                && StudyClock.dayOf(selectedDate.getTimeInMillis()) < StudyClock.today();
    }

    private void updateDateButton() {
        long day = StudyClock.dayOf(selectedDate.getTimeInMillis());
        long today = StudyClock.today();
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        format.setTimeZone(selectedDate.getTimeZone());
        String formatted = format.format(selectedDate.getTime());
        int label = day == today ? R.string.review_date_today
                : day == today - 1 ? R.string.review_date_yesterday
                : day == today + 1 ? R.string.review_date_tomorrow
                : R.string.review_date_other;
        binding.btnSelectDate.setText(getString(label, formatted));
    }

    private void openWordDetails(Word word) {
        startActivity(VocabularyWordDetailActivity.intent(this, word.id));
    }

    private void openFlashcards() {
        if (words.isEmpty()) {
            startActivity(VocabularySourcesActivity.intent(this, false));
            return;
        }
        store.startSession(words, 0, VocabularyStore.SOURCE_MIXED, "");
        startActivity(new Intent(this, FlashcardActivity.class));
    }
}
