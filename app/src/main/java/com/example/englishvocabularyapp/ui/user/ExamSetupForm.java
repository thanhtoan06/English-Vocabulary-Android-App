package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.domain.exam.ExamPolicy;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.englishvocabularyapp.R;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class ExamSetupForm {
    private static final String EXTRA_EXAM_NAME = "exam_name";
    private static final String STATE_PASS_THRESHOLD = "pass_threshold";
    private static final int TIME_AUTO = -1;
    private static final int TIME_UNLIMITED = 0;
    private static final int TIME_CUSTOM = -2;
    private final VocabularyExamActivity activity;
    private final ActivityResultLauncher<Intent> sourcePicker;
    private VocabularyStore store;
    private ExamQuestionFactory questionFactory;
    private TextView timePreview;
    private TextView availableText;
    private TextView modeSummary;
    private EditText count;
    private EditText customTimeInput;
    private LinearLayout customTimeWrap;
    private int timeMode = TIME_AUTO;
    private boolean[] modeSelected;
    private View[] modeRows;
    private CheckBox[] modeChecks;
    private MaterialButton selectAllModesButton;
    String examName = "";
    private com.google.android.material.textfield.TextInputEditText examNameInput;
    private EditText passThresholdInput;
    int passThreshold = 80;
    private boolean customWords;
    private LinearLayout wordPicker;
    private final Set<String> selectedIds = new LinkedHashSet<>();

    ExamSetupForm(VocabularyExamActivity activity) {
        this.activity = activity;
        sourcePicker = activity.registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() != android.app.Activity.RESULT_OK || result.getData() == null) return;
                    ArrayList<String> ids = result.getData().getStringArrayListExtra(VocabularySourcesActivity.RESULT_WORDS);
                    if (ids == null) return;
                    store.reload();
                    selectedIds.clear();
                    selectedIds.addAll(ids);
                    updateAvailableCount();
                });
    }

    void initialize(VocabularyStore store) {
        this.store = store;
        questionFactory = new ExamQuestionFactory(activity, store);
    }

    boolean hasSelection() {
        return !selectedIds.isEmpty();
    }

    void restoreSelection(Bundle state) {
        if (state != null) {
            customWords = state.getBoolean("custom_words",
                    activity.getIntent().getBooleanExtra(VocabularyExamActivity.EXTRA_PICK_WORDS_FIRST, false));
            timeMode = state.getInt("time_mode", TIME_AUTO);
            ArrayList<String> saved = state.getStringArrayList("selected_exam_ids");
            if (saved != null) selectedIds.addAll(saved);
        } else {
            ArrayList<String> preselected = activity.getIntent().getStringArrayListExtra(VocabularyExamActivity.EXTRA_PRESELECTED_IDS);
            if (preselected != null && !preselected.isEmpty()) {
                customWords = true;
                selectedIds.addAll(preselected);
            } else {
                customWords = activity.getIntent().getBooleanExtra(VocabularyExamActivity.EXTRA_PICK_WORDS_FIRST, false);
            }
        }
    }

    void saveState(Bundle state) {
        if (count != null) {
            state.putString("question_count", count.getText().toString());
            state.putBoolean("custom_words", customWords);
            state.putInt("time_mode", timeMode);
            state.putString(EXTRA_EXAM_NAME, examNameInput == null ? examName :
                    examNameInput.getText().toString().trim());
            state.putString(STATE_PASS_THRESHOLD,
                    passThresholdInput == null ? String.valueOf(passThreshold)
                            : passThresholdInput.getText().toString());
            if (customTimeInput != null) {
                state.putString("custom_minutes", customTimeInput.getText().toString());
            }
            state.putStringArrayList("selected_exam_ids", new ArrayList<>(selectedIds));
            if (modeSelected != null) {
                state.putBooleanArray("question_types", modeSelected.clone());
            }
        }
    }

    void updateAvailableCount() {
        if (availableText == null) return;
        if (customWords) {
            int size = pickedWords().size();
            int target = questionCount();
            availableText.setText(target > 0 ? activity.getString(R.string.exam_picked_count, size, target)
                    : activity.getString(R.string.exam_source_count, size));
            return;
        }
        int size = store.allWords().size();
        availableText.setText(size == 0 ? activity.getString(R.string.exam_no_words)
                : activity.getString(R.string.exam_pool_size, size));
    }

    private List<VocabularyStore.Word> pickedWords() {
        Map<String, VocabularyStore.Word> result = new LinkedHashMap<>();
        for (VocabularyStore.Word word : store.allWords()) {
            if (selectedIds.contains(word.id)) result.putIfAbsent(word.id, word);
        }
        return new ArrayList<>(result.values());
    }

    private int questionCount() {
        if (count == null) return 0;
        try { return Integer.parseInt(count.getText().toString().trim()); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private static int parseThreshold(String raw) {
        try {
            int value = Integer.parseInt(raw == null ? "" : raw.trim());
            if (value < 1) return 1;
            return Math.min(value, 100);
        } catch (NumberFormatException ignored) {
            return 80;
        }
    }

    private int selectedMinutes() {
        if (timeMode == TIME_AUTO) return ExamPolicy.minutesFor(questionCount());
        if (timeMode == TIME_UNLIMITED) return 0;
        if (timeMode == TIME_CUSTOM) {
            if (customTimeInput == null) return -1;
            try {
                int parsed = Integer.parseInt(customTimeInput.getText().toString().trim());
                return parsed >= 1 && parsed <= 300 ? parsed : -1;
            } catch (NumberFormatException ignored) {
                return -1;
            }
        }
        return timeMode;
    }

    private void updateTimePreview() {
        if (timePreview == null || count == null) return;
        if (timeMode == TIME_UNLIMITED) {
            timePreview.setText(R.string.exam_time_unlimited);
            return;
        }
        int minutes = selectedMinutes();
        if (timeMode == TIME_AUTO) {
            timePreview.setText(minutes <= 0 ? activity.getString(R.string.exam_time_enter_count)
                    : activity.getString(R.string.exam_time_auto_preview, minutes));
        } else if (timeMode == TIME_CUSTOM) {
            timePreview.setText(minutes <= 0 ? activity.getString(R.string.exam_duration_hint)
                    : activity.getString(R.string.exam_time_custom_preview, minutes));
        } else {
            timePreview.setText(activity.getString(R.string.exam_time_fixed_preview, minutes));
        }
    }

    private void updateModeSummary() {
        if (modeSelected == null) return;
        int checkedCount = 0;
        for (boolean selected : modeSelected) if (selected) checkedCount++;
        if (modeSummary != null) {
            modeSummary.setText(checkedCount == 0 ? activity.getString(R.string.exam_modes_none)
                    : activity.getString(R.string.exam_modes_selected,
                    checkedCount, modeSelected.length));
        }
        if (selectAllModesButton != null) {
            selectAllModesButton.setText(checkedCount == modeSelected.length
                    ? R.string.exam_modes_deselect_all : R.string.exam_modes_select_all);
        }
    }

    private void updateModeRowStyle(int position) {
        if (modeRows == null || modeChecks == null || modeSelected == null) return;
        boolean selected = modeSelected[position];
        modeChecks[position].setChecked(selected);
        modeRows[position].setBackgroundResource(selected
                ? R.drawable.bg_learning_picker_row_selected
                : R.drawable.bg_learning_picker_row);
    }

    private void updateSourceSegment(MaterialButton randomButton, MaterialButton manualButton) {
        randomButton.setBackgroundTintList(ColorStateList.valueOf(customWords ? 0x00000000 : 0xFFFFFFFF));
        randomButton.setTextColor(customWords ? 0xFF585F79 : 0xFF3453C6);
        randomButton.setTypeface(null, customWords ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        manualButton.setBackgroundTintList(ColorStateList.valueOf(customWords ? 0xFFFFFFFF : 0x00000000));
        manualButton.setTextColor(customWords ? 0xFF3453C6 : 0xFF585F79);
        manualButton.setTypeface(null, customWords ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    void show(Bundle state) {
        activity.screen(activity.examTitle(), R.layout.activity_vocabulary_exam);
        styleHeader(R.id.examNameIcon, R.id.examNameTitle, 0xFF3453C6, 0xFFEDF2FF);
        styleHeader(R.id.thresholdIcon, R.id.thresholdTitle, 0xFF087960, 0xFFE8F7F2);
        styleHeader(R.id.examSourceIcon, R.id.examSourceTitle, 0xFF3453C6, 0xFFEDF2FF);
        styleHeader(R.id.examConfigIcon, R.id.examConfigTitle, 0xFF087960, 0xFFE8F7F2);
        styleHeader(R.id.examModesIcon, R.id.examModesTitle, 0xFFD97706, 0xFFFFF5E1);

        com.google.android.material.textfield.TextInputLayout nameBox =
                activity.body.findViewById(R.id.examNameInputBox);
        nameBox.setHint(R.string.exam_name_example);
        examNameInput = activity.body.findViewById(R.id.examNameInput);
        examNameInput.setText(state == null ? examName : state.getString(EXTRA_EXAM_NAME, examName));
        bindThreshold(state);
        bindSource();
        bindConfiguration(state);
        bindQuestionTypes(state);
        bindStartButton();
    }

    private void styleHeader(int iconId, int titleId, int tint, int background) {
        ImageView icon = activity.body.findViewById(iconId);
        icon.setImageTintList(ColorStateList.valueOf(tint));
        icon.setBackground(activity.roundedRect(background, 0, 10));
        androidx.core.view.ViewCompat.setAccessibilityHeading(activity.body.findViewById(titleId), true);
    }

    private void bindThreshold(Bundle state) {
        ChipGroup thresholds = activity.body.findViewById(R.id.thresholdChoices);
        Map<Integer, Chip> thresholdChips = new LinkedHashMap<>();
        thresholdChips.put(50, choiceChip(R.id.threshold50));
        thresholdChips.put(75, choiceChip(R.id.threshold75));
        thresholdChips.put(80, choiceChip(R.id.threshold80));
        thresholdChips.put(90, choiceChip(R.id.threshold90));
        thresholdChips.forEach((threshold, chip) -> chip.setOnClickListener(view -> {
            passThreshold = threshold;
            passThresholdInput.setText(String.valueOf(threshold));
        }));
        passThresholdInput = activity.body.findViewById(R.id.passThresholdInput);
        passThresholdInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        passThresholdInput.setText(state == null
                ? String.valueOf(passThreshold)
                : state.getString(STATE_PASS_THRESHOLD, String.valueOf(passThreshold)));
        passThresholdInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                int value = parseThreshold(s.toString());
                passThreshold = value;
                Chip preset = thresholdChips.get(value);
                if (preset != null) thresholds.check(preset.getId());
                else thresholds.clearCheck();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        Chip selectedThreshold = thresholdChips.get(parseThreshold(passThresholdInput.getText().toString()));
        if (selectedThreshold != null) thresholds.check(selectedThreshold.getId());
    }

    private void bindSource() {
        View segment = activity.body.findViewById(R.id.sourceSegment);
        segment.setBackground(activity.roundedRect(0xFFF1F4F9, 0xFFE2E8F4, 12));
        MaterialButton randomButton = activity.body.findViewById(R.id.randomWords);
        MaterialButton manualButton = activity.body.findViewById(R.id.manualWords);
        availableText = activity.body.findViewById(R.id.availableWords);
        availableText.setBackground(activity.roundedRect(0xFFEDF2FF, 0xFFD6E0FA, 10));
        wordPicker = activity.body.findViewById(R.id.examWordPicker);
        wordPicker.setVisibility(customWords ? View.VISIBLE : View.GONE);
        activity.body.findViewById(R.id.pickWords).setOnClickListener(view -> pickWords());

        updateSourceSegment(randomButton, manualButton);
        randomButton.setOnClickListener(v -> {
            if (!customWords) return;
            customWords = false;
            updateSourceSegment(randomButton, manualButton);
            wordPicker.setVisibility(View.GONE);
            updateAvailableCount();
        });
        manualButton.setOnClickListener(v -> {
            if (customWords) return;
            customWords = true;
            updateSourceSegment(randomButton, manualButton);
            wordPicker.setVisibility(View.VISIBLE);
            updateAvailableCount();
        });
    }

    private void bindConfiguration(Bundle state) {
        ChipGroup sizes = activity.body.findViewById(R.id.countChoices);
        Map<Integer, Chip> presets = new LinkedHashMap<>();
        presets.put(10, choiceChip(R.id.count10));
        presets.put(20, choiceChip(R.id.count20));
        presets.put(30, choiceChip(R.id.count30));
        presets.put(40, choiceChip(R.id.count40));
        presets.forEach((size, preset) -> preset.setOnClickListener(view -> {
            count.setText(String.valueOf(size));
            count.clearFocus();
            hideKeyboard();
        }));
        count = activity.body.findViewById(R.id.questionCountInput);
        count.setInputType(InputType.TYPE_CLASS_NUMBER);
        String defaultCount = selectedIds.isEmpty() ? "10"
                : String.valueOf(Math.min(selectedIds.size(), VocabularyCsv.MAX_ROWS));
        count.setText(state == null ? defaultCount : state.getString("question_count", defaultCount));
        Chip currentPreset = presets.get(questionCount());
        if (currentPreset != null) sizes.check(currentPreset.getId());

        ChipGroup timeChips = activity.body.findViewById(R.id.durationChoices);
        int[] timeValues = {TIME_AUTO, 5, 10, 15, 30, TIME_UNLIMITED, TIME_CUSTOM};
        int[] timeIds = {R.id.durationAuto, R.id.duration5, R.id.duration10, R.id.duration15,
                R.id.duration30, R.id.durationUnlimited, R.id.durationCustom};
        Map<Integer, Integer> modeToChipId = new LinkedHashMap<>();
        for (int i = 0; i < timeValues.length; i++) {
            int modeVal = timeValues[i];
            Chip chip = choiceChip(timeIds[i]);
            modeToChipId.put(modeVal, chip.getId());
            chip.setOnClickListener(v -> {
                timeMode = modeVal;
                if (customTimeWrap != null) {
                    customTimeWrap.setVisibility(timeMode == TIME_CUSTOM ? View.VISIBLE : View.GONE);
                }
                if (timeMode != TIME_CUSTOM) hideKeyboard();
                updateTimePreview();
            });
        }
        Integer checkedTimeChip = modeToChipId.get(timeMode);
        if (checkedTimeChip != null) timeChips.check(checkedTimeChip);

        customTimeWrap = activity.body.findViewById(R.id.customTimeWrap);
        customTimeInput = activity.body.findViewById(R.id.customTimeInput);
        customTimeInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        customTimeInput.setText(state == null ? "15" : state.getString("custom_minutes", "15"));
        customTimeWrap.setVisibility(timeMode == TIME_CUSTOM ? View.VISIBLE : View.GONE);
        customTimeInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int length, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int length) {
                if (timeMode == TIME_CUSTOM) updateTimePreview();
            }
            @Override public void afterTextChanged(Editable text) {}
        });

        timePreview = activity.body.findViewById(R.id.examTimePreview);
        timePreview.setBackground(activity.roundedRect(0xFFE8F7F2, 0xFFC6E8DC, 10));

        count.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int length, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int length) {
                Chip current = presets.get(questionCount());
                if (current != null) sizes.check(current.getId()); else sizes.clearCheck();
                updateTimePreview();
                if (customWords) updateAvailableCount();
            }
            @Override public void afterTextChanged(Editable text) {}
        });

        updateTimePreview();
        updateAvailableCount();
    }

    private void bindQuestionTypes(Bundle state) {
        modeSummary = activity.body.findViewById(R.id.modeSummary);
        selectAllModesButton = activity.body.findViewById(R.id.selectAllModes);
        LinearLayout questionTypes = activity.body.findViewById(R.id.modeRows);
        int[] rowIds = {R.id.modeRowEnVi, R.id.modeRowViEn, R.id.modeRowFill,
                R.id.modeRowListen, R.id.modeRowMatch};
        int[] iconIds = {R.id.modeIconEnVi, R.id.modeIconViEn, R.id.modeIconFill,
                R.id.modeIconListen, R.id.modeIconMatch};
        int[] labelIds = {R.id.modeLabelEnVi, R.id.modeLabelViEn, R.id.modeLabelFill,
                R.id.modeLabelListen, R.id.modeLabelMatch};
        int[] checkIds = {R.id.modeCheckEnVi, R.id.modeCheckViEn, R.id.modeCheckFill,
                R.id.modeCheckListen, R.id.modeCheckMatch};
        int modeCount = ExamModeStyle.count();
        if (questionTypes.getChildCount() != modeCount) {
            throw new IllegalStateException("Exam mode rows do not match the available question types.");
        }
        modeSelected = new boolean[modeCount];
        modeRows = new View[modeCount];
        modeChecks = new CheckBox[modeCount];
        boolean[] checks = state == null ? null : state.getBooleanArray("question_types");
        for (int i = 0; i < modeCount; i++) {
            final int position = i;
            modeSelected[i] = checks == null || i >= checks.length || checks[i];

            View row = activity.body.findViewById(rowIds[i]);
            ImageView icon = activity.body.findViewById(iconIds[i]);
            icon.setImageResource(ExamModeStyle.icon(i));
            icon.setImageTintList(ColorStateList.valueOf(ExamModeStyle.accent(i)));
            icon.setBackground(activity.roundedRect(ExamModeStyle.background(i), 0, 10));
            TextView label = activity.body.findViewById(labelIds[i]);
            label.setText(ExamModeStyle.name(i));
            CheckBox check = activity.body.findViewById(checkIds[i]);

            modeRows[i] = row;
            modeChecks[i] = check;
            updateModeRowStyle(i);

            row.setOnClickListener(v -> {
                modeSelected[position] = !modeSelected[position];
                updateModeRowStyle(position);
                updateModeSummary();
            });
        }

        selectAllModesButton.setOnClickListener(v -> {
            boolean allChecked = true;
            for (boolean selected : modeSelected) if (!selected) { allChecked = false; break; }
            for (int i = 0; i < modeSelected.length; i++) {
                modeSelected[i] = !allChecked;
                updateModeRowStyle(i);
            }
            updateModeSummary();
        });
        updateModeSummary();
    }

    private void bindStartButton() {
        MaterialButton startButton = activity.body.findViewById(R.id.startExam);
        startButton.setOnClickListener(v -> {
            examName = examNameInput == null ? "" : examNameInput.getText().toString().trim();
            passThreshold = parseThreshold(passThresholdInput == null
                    ? String.valueOf(passThreshold) : passThresholdInput.getText().toString());
            int size = questionCount();
            if (size < 1 || size > VocabularyCsv.MAX_ROWS) {
                count.setError(activity.getString(R.string.exam_count_range_error, VocabularyCsv.MAX_ROWS));
                return;
            }
            int minutes = selectedMinutes();
            if (timeMode == TIME_CUSTOM && minutes < 1) {
                customTimeInput.setError(activity.getString(R.string.exam_custom_time_range_error));
                return;
            }
            Random draw = new Random();
            List<VocabularyStore.Word> pool = customWords ? pickedWords() : WordSelectionSampler.pick(
                    store.allWords(), word -> word.id, Collections.emptySet(), size, draw);
            if (pool.size() != size) {
                if (customWords) {
                    activity.message(activity.getString(pool.size() < size ? R.string.exam_pick_more : R.string.exam_pick_fewer,
                            Math.abs(size - pool.size())));
                } else {
                    count.setError(pool.isEmpty() ? activity.getString(R.string.exam_no_words)
                            : activity.getString(R.string.exam_pool_size, pool.size()));
                }
                return;
            }
            List<Integer> types = new ArrayList<>();
            for (int i = 0; i < modeSelected.length; i++) if (modeSelected[i]) types.add(i);
            if (types.isEmpty()) {
                activity.message(activity.getString(R.string.exam_modes_required));
                return;
            }
            if (types.contains(4) && !questionFactory.canBuildMatchingQuestionForEveryWord(pool)) {
                activity.message(activity.getString(R.string.exam_pair_not_possible));
                return;
            }
            for (int type : types) {
                if (type != 2 && type != 4 && !questionFactory.canBuildChoiceQuestionForEveryWord(type, pool)) {
                    activity.message(activity.getString(R.string.exam_choices_not_possible));
                    return;
                }
            }
            Collections.shuffle(types, draw);
            Collections.shuffle(pool, draw);
            ArrayList<ExamQuestion> questions = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                int type = types.get(i % types.size());
                ExamQuestion question = questionFactory.create(type, pool, i, draw);
                if (question == null) {
                    activity.message(activity.getString(type == 4 ? R.string.exam_pair_not_possible
                            : R.string.exam_choices_not_possible));
                    return;
                }
                questions.add(question);
            }

            activity.beginExam(questions, minutes);
        });
    }

    private void pickWords() {
        int target = questionCount();
        if (target < 1 || target > VocabularyCsv.MAX_ROWS) {
            count.setError(activity.getString(R.string.exam_count_required_to_pick));
            return;
        }
        ArrayList<String> ids = new ArrayList<>();
        for (VocabularyStore.Word word : pickedWords()) ids.add(word.id);
        hideKeyboard();
        sourcePicker.launch(VocabularySourcesActivity.intentForPracticeExam(activity, target, ids));
    }

    private Chip choiceChip(int id) {
        Chip chip = activity.body.findViewById(id);
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipBackgroundColor(new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{0xFFEDF2FF, 0xFFF6F8FC}));
        chip.setChipStrokeColor(new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{0xFF3453C6, 0xFFE2E8F4}));
        chip.setTextColor(new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{0xFF3453C6, 0xFF4B546E}));
        return chip;
    }

    void hideKeyboard() {
        new androidx.core.view.WindowInsetsControllerCompat(activity.getWindow(), count)
                .hide(androidx.core.view.WindowInsetsCompat.Type.ime());
    }
}
