package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.Gravity;
import android.widget.*;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.*;

public class SangExamActivity extends SangActivity {
    private static final String EXTRA_PRACTICE_EXAM = "practice_exam";
    private static final String EXTRA_PICK_WORDS_FIRST = "pick_words_first";
    private static final String EXTRA_PRESELECTED_IDS = "preselected_ids";
    private static final String EXTRA_RETRY_PRACTICE = "retry_practice";
    private static final String EXTRA_EXAM_NAME = "exam_name";
    private static final String EXTRA_RETRY_NAME = "retry_name";
    private static final String EXTRA_RETRY_THRESHOLD = "retry_threshold";
    private static final String EXTRA_RETRY_TIME = "retry_time";
    private static final String STATE_PASS_THRESHOLD = "pass_threshold";
    private static final int TIME_AUTO = -1;
    private static final int TIME_UNLIMITED = 0;
    private static final int TIME_CUSTOM = -2;
    private static final int[] MODE_NAMES = {
            R.string.practice_mode_en_vi_name,
            R.string.practice_mode_vi_en_name,
            R.string.practice_mode_fill_name,
            R.string.practice_mode_listen_name,
            R.string.practice_mode_match_name
    };
    private String uid;
    private VocabularyStore store;
    private WordSpeaker speaker;
    private ListenerRegistration catalog;
    private ArrayList<Question> questions;
    private String[] answers;
    private int index;
    private long deadline;
    private CountDownTimer timer;
    private TextView time;
    private boolean submitted;
    private long studyStartedAt = -1;
    private String checkpoint;
    private boolean keepCheckpointOnFinish;
    private boolean checkedSavedCheckpoint;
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
    private com.google.android.material.button.MaterialButton selectAllModesBtn;
    private boolean practiceExam;
    private String examName = "";
    private com.google.android.material.textfield.TextInputEditText examNameInput;
    private EditText passThresholdInput;
    private int passThreshold = 80;
    private boolean customWords;
    private LinearLayout wordPicker;
    private final Set<String> selectedIds = new LinkedHashSet<>();
    private final ActivityResultLauncher<Intent> sourcePicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                ArrayList<String> ids = result.getData().getStringArrayListExtra(VocabularySourcesActivity.RESULT_WORDS);
                if (ids == null) return;
                store.reload();
                selectedIds.clear();
                selectedIds.addAll(ids);
                textAvailable();
            });

    static Intent practiceIntent(Context context) {
        return new Intent(context, SangExamActivity.class)
                .putExtra(EXTRA_PRACTICE_EXAM, true)
                .putExtra(EXTRA_PICK_WORDS_FIRST, true);
    }

    static Intent intent(Context context, boolean pickWordsFirst) {
        return new Intent(context, SangExamActivity.class)
                .putExtra(EXTRA_PICK_WORDS_FIRST, pickWordsFirst);
    }

    static Intent intentWithWords(Context context, ArrayList<String> wordIds) {
        return new Intent(context, SangExamActivity.class)
                .putExtra(EXTRA_PICK_WORDS_FIRST, true)
                .putStringArrayListExtra(EXTRA_PRESELECTED_IDS, wordIds);
    }

    static Intent intentRetry(Context context, long time, boolean practice, String name, int threshold) {
        return new Intent(context, SangExamActivity.class)
                .putExtra(EXTRA_RETRY_PRACTICE, practice)
                .putExtra(EXTRA_RETRY_NAME, name)
                .putExtra(EXTRA_RETRY_THRESHOLD, threshold)
                .putExtra(EXTRA_RETRY_TIME, time);
    }

    @Override int activeTab() { return practiceExam ? R.id.nav_practice : R.id.nav_exam; }

    private String examTitle() {
        return getString(practiceExam ? R.string.sang_training_exam_title : R.string.mock_test);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        practiceExam = getIntent().getBooleanExtra(EXTRA_PRACTICE_EXAM, false);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        store = new VocabularyStore(this);
        speaker = new WordSpeaker(this);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                navigateFromSection(SangExamActivity.this::finish);
            }
        });
        long retryTime = getIntent().getLongExtra(EXTRA_RETRY_TIME, -1L);
        if (retryTime > 0L) {
            screen(getString(R.string.sang_exam_restore_title));
            String recordKey = LearningData.key(LearningData.EXAMS, String.valueOf(retryTime));
            String recordId = recordKey.substring(recordKey.indexOf('/') + 1);
            DocumentReference examRecord = FirebaseManager.getInstance().getUsersRef()
                    .document(uid).collection(LearningData.EXAMS)
                    .document(recordId);
            examRecord.get().addOnCompleteListener(this, task -> {
                if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) {
                    Toast.makeText(this,
                            "Không thể tải dữ liệu bài kiểm tra từ Firebase.",
                            Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                Object payload = task.getResult().get("payload");
                if (!(payload instanceof String)) {
                    Toast.makeText(this,
                            "Không thể làm lại bài: dữ liệu câu hỏi không còn đầy đủ.",
                            Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                try {
                    JSONObject record = new JSONObject((String) payload);
                    JSONArray retryQuestions = record.optJSONArray("questions");
                    if (retryQuestions == null || !restoreRetryQuestions(retryQuestions)) {
                        Toast.makeText(this,
                                "Không thể làm lại bài: dữ liệu câu hỏi không còn đầy đủ.",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    practiceExam = getIntent().getBooleanExtra(EXTRA_RETRY_PRACTICE, false);
                    examName = getIntent().getStringExtra(EXTRA_RETRY_NAME);
                    if (examName == null) examName = "";
                    passThreshold = getIntent().getIntExtra(EXTRA_RETRY_THRESHOLD, 80);
                    deadline = 0L;
                    hideKeyboard();
                    try { question(); } catch (RuntimeException error) {
                        Toast.makeText(this,
                                "Không thể làm lại bài: dữ liệu câu hỏi không thể hiển thị.",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    startTimer();
                } catch (JSONException ignored) {
                    Toast.makeText(this,
                            "Không thể làm lại bài: dữ liệu câu hỏi bị lỗi.",
                            Toast.LENGTH_LONG).show();
                    finish();
                }
            });
            return;
        }
        if (state != null && state.getString("checkpoint") != null) {
            restoreCheckpoint(state);
        } else {
            if (state != null) {
                customWords = state.getBoolean("custom_words",
                        getIntent().getBooleanExtra(EXTRA_PICK_WORDS_FIRST, false));
                timeMode = state.getInt("time_mode", TIME_AUTO);
                ArrayList<String> saved = state.getStringArrayList("selected_exam_ids");
                if (saved != null) selectedIds.addAll(saved);
            } else {
                ArrayList<String> preselected = getIntent().getStringArrayListExtra(EXTRA_PRESELECTED_IDS);
                if (preselected != null && !preselected.isEmpty()) {
                    customWords = true;
                    selectedIds.addAll(preselected);
                } else {
                    customWords = getIntent().getBooleanExtra(EXTRA_PICK_WORDS_FIRST, false);
                }
            }
            setup(state);
            catalog = CatalogRepository.watch(this, () -> {
                store.reload();
                documentSourceCount();
            });
            if (state == null && selectedIds.isEmpty()) {
                checkSavedCheckpoint();
            }
        }
    }

    private void checkSavedCheckpoint() {
        if (checkedSavedCheckpoint || uid == null || questions != null) return;
        checkedSavedCheckpoint = true;
        checkpointReference().get().addOnCompleteListener(this, task -> {
            if (isFinishing() || isDestroyed() || questions != null) return;
            if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
            if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) return;
            DocumentSnapshot doc = task.getResult();
            if (Boolean.TRUE.equals(doc.getBoolean("submitted"))) return;
            View content = getLayoutInflater().inflate(R.layout.dialog_exam_resume, null);
            Object rawAnswers = doc.get("answers");
            Object rawQuestions = doc.get("questions");
            int totalQ = rawQuestions instanceof List ? ((List<?>) rawQuestions).size() : 0;
            int doneQ = 0;
            if (rawAnswers instanceof List) {
                for (Object a : (List<?>) rawAnswers) {
                    if (a instanceof String && !((String) a).trim().isEmpty()) doneQ++;
                }
            }
            TextView sub = content.findViewById(R.id.examResumeSubtitle);
            sub.setText(totalQ > 0 ? "Đã làm " + doneQ + "/" + totalQ + " câu" : "Tiến độ đã được lưu");
            androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                    .setView(content)
                    .create();
            content.findViewById(R.id.examResumeDiscard).setOnClickListener(v -> {
                dialog.dismiss();
                checkpoint = "active";
                deleteCheckpoint();
            });
            content.findViewById(R.id.examResumeContinue).setOnClickListener(v -> {
                dialog.dismiss();
                if (questions != null) return;
                if (restoreCheckpoint(doc)) {
                    checkpoint = "active";
                    if (deadline > 0 && deadline <= System.currentTimeMillis()) {
                        result(true);
                    } else {
                        question();
                        startTimer();
                    }
                } else {
                    message("Không thể khôi phục bài kiểm tra đã lưu.");
                }
            });
            stylePopupDialog(dialog);
            dialog.show();
        });
    }

    private void documentSourceCount() {
        if (questions != null) return;
        textAvailable();
    }

    private void textAvailable() {
        if (availableText == null) return;
        if (customWords) {
            int size = pickedWords().size();
            int target = questionCount();
            availableText.setText(target > 0 ? getString(R.string.sang_exam_picked_count, size, target)
                    : getString(R.string.sang_source_count, size));
            return;
        }
        int size = store.allWords().size();
        availableText.setText(size == 0 ? getString(R.string.sang_exam_no_words)
                : getString(R.string.sang_exam_pool_size, size));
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
        if (timeMode == TIME_AUTO) return SangExamPolicy.minutesFor(questionCount());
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
            timePreview.setText("Không giới hạn thời gian");
            return;
        }
        int minutes = selectedMinutes();
        if (timeMode == TIME_AUTO) {
            timePreview.setText(minutes <= 0 ? "Nhập số câu để tính thời gian"
                    : "Thời gian tự động · " + minutes + " phút");
        } else if (timeMode == TIME_CUSTOM) {
            timePreview.setText(minutes <= 0 ? "Nhập số phút (1–300)"
                    : "Thời gian tự nhập · " + minutes + " phút");
        } else {
            timePreview.setText("Thời gian cố định · " + minutes + " phút");
        }
    }

    private void updateModeSummary() {
        if (modeSelected == null) return;
        int checkedCount = 0;
        for (boolean selected : modeSelected) if (selected) checkedCount++;
        if (modeSummary != null) {
            modeSummary.setText(checkedCount == 0
                    ? "Chưa chọn dạng câu hỏi nào"
                    : "Đã chọn " + checkedCount + "/" + modeSelected.length
                    + " dạng · Trộn ngẫu nhiên khi kiểm tra");
        }
        if (selectAllModesBtn != null) {
            selectAllModesBtn.setText(checkedCount == modeSelected.length ? "Bỏ chọn hết" : "Chọn tất cả");
        }
    }

    private void updateModeRowStyle(int position) {
        if (modeRows == null || modeChecks == null || modeSelected == null) return;
        boolean selected = modeSelected[position];
        modeChecks[position].setChecked(selected);
        modeRows[position].setBackgroundResource(selected
                ? R.drawable.bg_sang_picker_row_selected
                : R.drawable.bg_sang_picker_row);
    }

    private void updateSourceSegment(MaterialButton randomBtn, MaterialButton manualBtn) {
        randomBtn.setBackgroundTintList(ColorStateList.valueOf(customWords ? 0x00000000 : 0xFFFFFFFF));
        randomBtn.setTextColor(customWords ? 0xFF585F79 : 0xFF3453C6);
        randomBtn.setTypeface(null, customWords ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        manualBtn.setBackgroundTintList(ColorStateList.valueOf(customWords ? 0xFFFFFFFF : 0x00000000));
        manualBtn.setTextColor(customWords ? 0xFF3453C6 : 0xFF585F79);
        manualBtn.setTypeface(null, customWords ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private LinearLayout setupCard(String headingText, int iconRes, int iconTint, int iconBg) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(getColor(R.color.surface));
        card.setStrokeColor(getColor(R.color.border));
        card.setStrokeWidth(dp(1));
        card.setRadius(dp(20));
        card.setCardElevation(0f);
        card.setUseCompatPadding(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(iconTint));
        android.graphics.drawable.GradientDrawable iconShape = new android.graphics.drawable.GradientDrawable();
        iconShape.setColor(iconBg);
        iconShape.setCornerRadius(dp(10));
        icon.setBackground(iconShape);
        icon.setPadding(dp(8), dp(8), dp(8), dp(8));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(36), dp(36));
        iconParams.setMarginEnd(dp(10));
        heading.addView(icon, iconParams);

        TextView titleView = new TextView(this);
        titleView.setText(headingText);
        titleView.setTextSize(16);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);
        titleView.setTextColor(getColor(R.color.text_primary));
        androidx.core.view.ViewCompat.setAccessibilityHeading(titleView, true);
        heading.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        card.addView(content, new android.view.ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(12);
        body.addView(card, cardParams);
        return content;
    }

    private TextView setupPill(LinearLayout parent, String value, int fillColor, int strokeColor, int textColor) {
        TextView pill = new TextView(this);
        pill.setText(value);
        pill.setTextSize(12);
        pill.setTypeface(null, android.graphics.Typeface.BOLD);
        pill.setTextColor(textColor);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(fillColor);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), strokeColor);
        pill.setBackground(bg);
        pill.setPadding(dp(10), dp(5), dp(10), dp(5));
        parent.addView(pill, new LinearLayout.LayoutParams(-2, -2));
        return pill;
    }

    private TextView sectionLabel(LinearLayout parent, String label, int topMarginDp) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13.5f);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setTextColor(getColor(R.color.text_primary));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(topMarginDp);
        params.bottomMargin = dp(8);
        parent.addView(tv, params);
        return tv;
    }

    private void setup(Bundle state) {
        screen(examTitle());

        LinearLayout nameCard = setupCard("Tên bài kiểm tra", R.drawable.ic_assignment,
                0xFF3453C6, 0xFFEDF2FF);
        com.google.android.material.textfield.TextInputLayout nameLayout =
                new com.google.android.material.textfield.TextInputLayout(
                        new androidx.appcompat.view.ContextThemeWrapper(this, R.style.AppInput));
        nameLayout.setBoxBackgroundMode(com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE);
        nameLayout.setBoxBackgroundColor(0xFFFFFFFF);
        nameLayout.setBoxCornerRadii(dp(14), dp(14), dp(14), dp(14));
        nameLayout.setHint("Ví dụ: Ôn Du lịch - Ngày 21");
        examNameInput = new com.google.android.material.textfield.TextInputEditText(nameLayout.getContext());
        examNameInput.setSingleLine(true);
        examNameInput.setTextSize(15);
        examNameInput.setText(state == null ? examName : state.getString(EXTRA_EXAM_NAME, examName));
        nameLayout.addView(examNameInput, new LinearLayout.LayoutParams(-1, -2));
        nameCard.addView(nameLayout, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout thresholdCard = setupCard("Mức đạt bài kiểm tra", R.drawable.ic_target,
                0xFF087960, 0xFFE8F7F2);
        sectionLabel(thresholdCard, "Chọn tỷ lệ làm đúng", 12);
        ChipGroup thresholds = new ChipGroup(this);
        thresholds.setSingleSelection(true);
        thresholds.setSelectionRequired(true);
        thresholds.setChipSpacingHorizontal(dp(8));
        Map<Integer, Chip> thresholdChips = new LinkedHashMap<>();
        for (int threshold : new int[]{50, 75, 80, 90}) {
            Chip chip = choiceChip(threshold + "%");
            thresholdChips.put(threshold, chip);
            thresholds.addView(chip);
            chip.setOnClickListener(v -> {
                passThreshold = threshold;
                passThresholdInput.setText(String.valueOf(threshold));
            });
        }
        thresholdCard.addView(thresholds, new LinearLayout.LayoutParams(-1, -2));
        passThresholdInput = field(thresholdCard, "Tỷ lệ tùy chỉnh (%)");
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
        TextView thresholdHint = new TextView(this);
        thresholdHint.setText("Từ tỷ lệ này trở lên sẽ được gắn nhãn Đạt.");
        thresholdHint.setTextSize(12);
        thresholdHint.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams thresholdHintParams = new LinearLayout.LayoutParams(-1, -2);
        thresholdHintParams.topMargin = dp(8);
        thresholdCard.addView(thresholdHint, thresholdHintParams);

        LinearLayout source = setupCard("Nguồn từ kiểm tra", R.drawable.ic_book,
                0xFF3453C6, 0xFFEDF2FF);

        LinearLayout segment = new LinearLayout(this);
        segment.setOrientation(LinearLayout.HORIZONTAL);
        android.graphics.drawable.GradientDrawable segBg = new android.graphics.drawable.GradientDrawable();
        segBg.setColor(0xFFF1F4F9);
        segBg.setCornerRadius(dp(12));
        segBg.setStroke(dp(1), 0xFFE2E8F4);
        segment.setBackground(segBg);
        segment.setPadding(dp(4), dp(4), dp(4), dp(4));

        MaterialButton randomBtn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        randomBtn.setText("Bốc ngẫu nhiên");
        randomBtn.setAllCaps(false);
        randomBtn.setTextSize(13);
        randomBtn.setCornerRadius(dp(9));
        randomBtn.setInsetTop(0);
        randomBtn.setInsetBottom(0);
        randomBtn.setMinHeight(dp(38));
        randomBtn.setMinimumHeight(dp(38));
        randomBtn.setElevation(0f);

        MaterialButton manualBtn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        manualBtn.setText("Chọn bộ từ / từ");
        manualBtn.setAllCaps(false);
        manualBtn.setTextSize(13);
        manualBtn.setCornerRadius(dp(9));
        manualBtn.setInsetTop(0);
        manualBtn.setInsetBottom(0);
        manualBtn.setMinHeight(dp(38));
        manualBtn.setMinimumHeight(dp(38));
        manualBtn.setElevation(0f);

        segment.addView(randomBtn, new LinearLayout.LayoutParams(0, dp(38), 1));
        LinearLayout.LayoutParams manualParams = new LinearLayout.LayoutParams(0, dp(38), 1);
        manualParams.setMarginStart(dp(4));
        segment.addView(manualBtn, manualParams);

        LinearLayout.LayoutParams segParams = new LinearLayout.LayoutParams(-1, -2);
        segParams.topMargin = dp(12);
        source.addView(segment, segParams);

        TextView sourceHint = new TextView(this);
        sourceHint.setText("Chọn chủ đề, bộ từ cá nhân hoặc bốc từ ngẫu nhiên trong toàn bộ kho.");
        sourceHint.setTextSize(12.5f);
        sourceHint.setTextColor(getColor(R.color.text_secondary));
        sourceHint.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = dp(10);
        source.addView(sourceHint, hintParams);

        availableText = setupPill(source, "", 0xFFEDF2FF, 0xFFD6E0FA, 0xFF3453C6);
        ((LinearLayout.LayoutParams) availableText.getLayoutParams()).topMargin = dp(10);

        wordPicker = new LinearLayout(this);
        wordPicker.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pickerParams = new LinearLayout.LayoutParams(-1, -2);
        pickerParams.topMargin = dp(10);
        source.addView(wordPicker, pickerParams);
        wordPicker.setVisibility(customWords ? View.VISIBLE : View.GONE);

        MaterialButton pickBtn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        pickBtn.setText("Chọn từ kiểm tra");
        pickBtn.setAllCaps(false);
        pickBtn.setTextSize(14);
        pickBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        pickBtn.setTextColor(0xFF3453C6);
        pickBtn.setBackgroundTintList(ColorStateList.valueOf(0xFFEDF2FF));
        pickBtn.setStrokeColor(ColorStateList.valueOf(0xFFD6E0FA));
        pickBtn.setStrokeWidth(dp(1));
        pickBtn.setCornerRadius(dp(14));
        pickBtn.setIconResource(R.drawable.ic_folder);
        pickBtn.setIconTint(ColorStateList.valueOf(0xFF3453C6));
        pickBtn.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        pickBtn.setInsetTop(0);
        pickBtn.setInsetBottom(0);
        pickBtn.setOnClickListener(v -> pickWords());
        wordPicker.addView(pickBtn, new LinearLayout.LayoutParams(-1, dp(46)));

        updateSourceSegment(randomBtn, manualBtn);
        randomBtn.setOnClickListener(v -> {
            if (!customWords) return;
            customWords = false;
            updateSourceSegment(randomBtn, manualBtn);
            wordPicker.setVisibility(View.GONE);
            textAvailable();
        });
        manualBtn.setOnClickListener(v -> {
            if (customWords) return;
            customWords = true;
            updateSourceSegment(randomBtn, manualBtn);
            wordPicker.setVisibility(View.VISIBLE);
            textAvailable();
        });

        LinearLayout configuration = setupCard("Số câu & Thời gian", R.drawable.ic_target,
                0xFF087960, 0xFFE8F7F2);

        sectionLabel(configuration, "Số câu hỏi", 12);

        ChipGroup sizes = new ChipGroup(this);
        sizes.setSingleSelection(true);
        sizes.setChipSpacingHorizontal(dp(8));
        Map<Integer, Chip> presets = new LinkedHashMap<>();
        for (int size : new int[]{10, 20, 30, 40}) {
            Chip preset = choiceChip(size + " câu");
            presets.put(size, preset);
            sizes.addView(preset);
            preset.setOnClickListener(view -> {
                count.setText(String.valueOf(size));
                count.clearFocus();
                hideKeyboard();
            });
        }
        configuration.addView(sizes, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout countWrap = new LinearLayout(this);
        countWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams countWrapParams = new LinearLayout.LayoutParams(-1, -2);
        countWrapParams.topMargin = dp(10);
        configuration.addView(countWrap, countWrapParams);
        count = field(countWrap, "Số câu hỏi tùy chỉnh");
        count.setInputType(InputType.TYPE_CLASS_NUMBER);
        String defaultCount = selectedIds.isEmpty() ? "10"
                : String.valueOf(Math.min(selectedIds.size(), VocabularyCsv.MAX_ROWS));
        count.setText(state == null ? defaultCount : state.getString("question_count", defaultCount));
        Chip currentPreset = presets.get(questionCount());
        if (currentPreset != null) sizes.check(currentPreset.getId());

        View configDivider = new View(this);
        configDivider.setBackgroundColor(getColor(R.color.divider));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.topMargin = dp(14);
        configuration.addView(configDivider, dividerParams);

        sectionLabel(configuration, "Thời gian làm bài", 14);

        ChipGroup timeChips = new ChipGroup(this);
        timeChips.setSingleSelection(true);
        timeChips.setSelectionRequired(true);
        timeChips.setChipSpacingHorizontal(dp(8));
        timeChips.setChipSpacingVertical(dp(6));
        int[] timeValues = {TIME_AUTO, 5, 10, 15, 30, TIME_UNLIMITED, TIME_CUSTOM};
        String[] timeLabels = {"Tự động", "5 phút", "10 phút", "15 phút", "30 phút", "Không giới hạn", "Tự nhập"};
        Map<Integer, Integer> modeToChipId = new LinkedHashMap<>();
        for (int i = 0; i < timeValues.length; i++) {
            int modeVal = timeValues[i];
            Chip chip = choiceChip(timeLabels[i]);
            modeToChipId.put(modeVal, chip.getId());
            timeChips.addView(chip);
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
        configuration.addView(timeChips, new LinearLayout.LayoutParams(-1, -2));

        customTimeWrap = new LinearLayout(this);
        customTimeWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams customWrapParams = new LinearLayout.LayoutParams(-1, -2);
        customWrapParams.topMargin = dp(10);
        configuration.addView(customTimeWrap, customWrapParams);
        customTimeInput = field(customTimeWrap, "Nhập số phút (1–300)");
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

        timePreview = setupPill(configuration, "", 0xFFE8F7F2, 0xFFC6E8DC, 0xFF087960);
        ((LinearLayout.LayoutParams) timePreview.getLayoutParams()).topMargin = dp(12);

        TextView autoNote = new TextView(this);
        autoNote.setText("Tự động: 10 câu / 5 phút · 20 câu / 10 phút · 40 câu / 30 phút");
        autoNote.setTextSize(12);
        autoNote.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams autoNoteParams = new LinearLayout.LayoutParams(-1, -2);
        autoNoteParams.topMargin = dp(8);
        configuration.addView(autoNote, autoNoteParams);

        count.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int length, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int length) {
                Chip current = presets.get(questionCount());
                if (current != null) sizes.check(current.getId()); else sizes.clearCheck();
                updateTimePreview();
                if (customWords) textAvailable();
            }
            @Override public void afterTextChanged(Editable text) {}
        });

        updateTimePreview();
        textAvailable();

        LinearLayout questionTypes = setupCard("Dạng câu hỏi", R.drawable.ic_assignment,
                0xFFD97706, 0xFFFFF5E1);

        LinearLayout modeHeaderRow = new LinearLayout(this);
        modeHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        modeHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams modeHeaderParams = new LinearLayout.LayoutParams(-1, -2);
        modeHeaderParams.topMargin = dp(10);
        modeHeaderParams.bottomMargin = dp(10);

        modeSummary = new TextView(this);
        modeSummary.setTextSize(12.5f);
        modeSummary.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(0, -2, 1);
        summaryParams.setMarginEnd(dp(8));
        modeHeaderRow.addView(modeSummary, summaryParams);

        selectAllModesBtn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        selectAllModesBtn.setTextSize(12);
        selectAllModesBtn.setAllCaps(false);
        selectAllModesBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        selectAllModesBtn.setTextColor(0xFF3453C6);
        selectAllModesBtn.setBackgroundTintList(ColorStateList.valueOf(0xFFEDF2FF));
        selectAllModesBtn.setStrokeColor(ColorStateList.valueOf(0xFFD6E0FA));
        selectAllModesBtn.setStrokeWidth(dp(1));
        selectAllModesBtn.setCornerRadius(dp(10));
        selectAllModesBtn.setMinHeight(dp(34));
        selectAllModesBtn.setMinimumHeight(dp(34));
        selectAllModesBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
        selectAllModesBtn.setInsetTop(0);
        selectAllModesBtn.setInsetBottom(0);
        modeHeaderRow.addView(selectAllModesBtn, new LinearLayout.LayoutParams(-2, -2));
        questionTypes.addView(modeHeaderRow, modeHeaderParams);

        int[] modeIcons = {
                R.drawable.ic_practice_en_vi,
                R.drawable.ic_practice_vi_en,
                R.drawable.ic_practice_fill,
                R.drawable.ic_practice_listen,
                R.drawable.ic_practice_match
        };
        int[] modeIconBgs = {0xFFEDF2FF, 0xFFE8F7F2, 0xFFFFF5E1, 0xFFEDF2FF, 0xFFFFE9EF};
        int[] modeIconTints = {0xFF4845CE, 0xFF087960, 0xFFA85B06, 0xFF3453C6, 0xFFBC3045};

        modeSelected = new boolean[MODE_NAMES.length];
        modeRows = new View[MODE_NAMES.length];
        modeChecks = new CheckBox[MODE_NAMES.length];
        boolean[] checks = state == null ? null : state.getBooleanArray("question_types");
        for (int i = 0; i < MODE_NAMES.length; i++) {
            final int position = i;
            modeSelected[i] = checks == null || i >= checks.length || checks[i];

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(8), dp(10));
            row.setClickable(true);
            row.setFocusable(true);

            ImageView icon = new ImageView(this);
            icon.setImageResource(modeIcons[i]);
            icon.setImageTintList(ColorStateList.valueOf(modeIconTints[i]));
            android.graphics.drawable.GradientDrawable iconBgShape = new android.graphics.drawable.GradientDrawable();
            iconBgShape.setColor(modeIconBgs[i]);
            iconBgShape.setCornerRadius(dp(10));
            icon.setBackground(iconBgShape);
            icon.setPadding(dp(8), dp(8), dp(8), dp(8));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));

            TextView label = new TextView(this);
            label.setText(modeName(i));
            label.setTextSize(14);
            label.setTypeface(null, android.graphics.Typeface.BOLD);
            label.setTextColor(getColor(R.color.text_primary));
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1);
            labelParams.setMarginStart(dp(12));
            labelParams.setMarginEnd(dp(8));
            row.addView(label, labelParams);

            CheckBox check = new CheckBox(this);
            check.setButtonTintList(ColorStateList.valueOf(0xFF3453C6));
            check.setClickable(false);
            check.setFocusable(false);
            check.setFocusableInTouchMode(false);
            check.setMinWidth(0);
            check.setMinimumWidth(0);
            check.setMinHeight(0);
            check.setMinimumHeight(0);
            row.addView(check, new LinearLayout.LayoutParams(-2, -2));

            modeRows[i] = row;
            modeChecks[i] = check;
            updateModeRowStyle(i);

            row.setOnClickListener(v -> {
                modeSelected[position] = !modeSelected[position];
                updateModeRowStyle(position);
                updateModeSummary();
            });

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) rowParams.topMargin = dp(8);
            questionTypes.addView(row, rowParams);
        }

        selectAllModesBtn.setOnClickListener(v -> {
            boolean allChecked = true;
            for (boolean selected : modeSelected) if (!selected) { allChecked = false; break; }
            for (int i = 0; i < modeSelected.length; i++) {
                modeSelected[i] = !allChecked;
                updateModeRowStyle(i);
            }
            updateModeSummary();
        });
        updateModeSummary();

        MaterialButton startBtn = new MaterialButton(this);
        startBtn.setText("Bắt đầu kiểm tra");
        startBtn.setAllCaps(false);
        startBtn.setTextSize(15.5f);
        startBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        startBtn.setTextColor(getColor(R.color.white));
        startBtn.setBackgroundTintList(ColorStateList.valueOf(0xFF3453C6));
        startBtn.setCornerRadius(dp(16));
        startBtn.setInsetTop(0);
        startBtn.setInsetBottom(0);
        startBtn.setStateListAnimator(android.animation.AnimatorInflater.loadStateListAnimator(
                this, R.animator.press_feedback));
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(-1, dp(54));
        startParams.topMargin = dp(4);
        startParams.bottomMargin = dp(12);
        body.addView(startBtn, startParams);
        startBtn.setOnClickListener(v -> {
            examName = examNameInput == null ? "" : examNameInput.getText().toString().trim();
            passThreshold = parseThreshold(passThresholdInput == null
                    ? String.valueOf(passThreshold) : passThresholdInput.getText().toString());
            int size = questionCount();
            if (size < 1 || size > VocabularyCsv.MAX_ROWS) {
                count.setError("Nhập từ 1 đến " + VocabularyCsv.MAX_ROWS + " câu");
                return;
            }
            int minutes = selectedMinutes();
            if (timeMode == TIME_CUSTOM && minutes < 1) {
                customTimeInput.setError("Nhập số phút từ 1 đến 300");
                return;
            }
            Random draw = new Random();
            List<VocabularyStore.Word> pool = customWords ? pickedWords() : WordSelectionSampler.pick(
                    store.allWords(), word -> word.id, Collections.emptySet(), size, draw);
            if (pool.size() != size) {
                if (customWords) {
                    message(getString(pool.size() < size ? R.string.sang_exam_pick_more : R.string.sang_exam_pick_fewer,
                            Math.abs(size - pool.size())));
                } else {
                    count.setError(pool.isEmpty() ? getString(R.string.sang_exam_no_words)
                            : getString(R.string.sang_exam_pool_size, pool.size()));
                }
                return;
            }
            List<Integer> types = new ArrayList<>();
            for (int i = 0; i < modeSelected.length; i++) if (modeSelected[i]) types.add(i);
            if (types.isEmpty()) {
                message("Chọn ít nhất một dạng câu hỏi.");
                return;
            }
            if (types.contains(4) && !canBuildMatchingQuestionForEveryWord(pool)) {
                message(getString(R.string.sang_exam_pair_not_possible));
                return;
            }
            for (int type : types) {
                if (type != 2 && type != 4 && !canBuildChoiceQuestionForEveryWord(type, pool)) {
                    message(getString(R.string.sang_exam_choices_not_possible));
                    return;
                }
            }
            Collections.shuffle(types, draw);
            Collections.shuffle(pool, draw);
            questions = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                int type = types.get(i % types.size());
                Question question = create(type, pool, i, draw);
                if (question == null) {
                    questions = null;
                    message(getString(type == 4 ? R.string.sang_exam_pair_not_possible
                            : R.string.sang_exam_choices_not_possible));
                    return;
                }
                questions.add(question);
            }
            answers = new String[size];
            deadline = minutes <= 0 ? 0L : System.currentTimeMillis() + minutes * 60000L;
            hideKeyboard();
            question();
            startTimer();
        });
    }

    private void pickWords() {
        int target = questionCount();
        if (target < 1 || target > VocabularyCsv.MAX_ROWS) {
            count.setError("Nhập số câu trước khi chọn từ");
            return;
        }
        ArrayList<String> ids = new ArrayList<>();
        for (VocabularyStore.Word word : pickedWords()) ids.add(word.id);
        hideKeyboard();
        sourcePicker.launch(VocabularySourcesActivity.intentForPracticeExam(this, target, ids));
    }

    private Chip choiceChip(String label) {
        Chip chip = new Chip(this);
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setTextSize(13);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipCornerRadius(dp(12));
        chip.setChipStrokeWidth(dp(1));
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipMinHeight(dp(38));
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

    private void hideKeyboard() {
        new androidx.core.view.WindowInsetsControllerCompat(getWindow(), count)
                .hide(androidx.core.view.WindowInsetsCompat.Type.ime());
    }

    private String modeName(int type) {
        return getString(MODE_NAMES[type]);
    }

    private Question create(int type, List<VocabularyStore.Word> pool, int position, Random random) {
        VocabularyStore.Word word = pool.get(position);
        Question item = new Question();
        item.type = type;
        if (type == 4) {
            for (int step = 1; step < pool.size(); step++) {
                VocabularyStore.Word other = pool.get((position + step) % pool.size());
                if (PracticeQuestion.normalize(word.summary()).equals(
                        PracticeQuestion.normalize(other.summary()))
                        || PracticeQuestion.normalize(word.english).equals(
                        PracticeQuestion.normalize(other.english))) continue;
                item.prompt = word.english + "   /   " + other.english;
                item.matchWords = new String[]{word.english, other.english};
                item.options = new ArrayList<>(Arrays.asList(word.summary(), other.summary()));
                Collections.shuffle(item.options, random);
                item.correct = word.summary() + "\n" + other.summary();
                item.instruction = getString(R.string.sang_exam_match_instruction);
                return item;
            }
            return null;
        }
        PracticeQuestion q = PracticeQuestion.create(
                PracticeQuestion.Type.values()[type], word, pool, store, random);
        if (type == 2) {
            item.type = 2;
            item.prompt = word.summary() + (q.blankExample == null ? "" : "\n" + q.blankExample);
            item.correct = word.english;
            item.instruction = getString(R.string.practice_ask_fill);
            item.options = new ArrayList<>();
        } else {
            if (q.options.size() < 2) return null;
            item.prompt = type == 0 ? word.english : type == 1 ? word.summary()
                    : getString(R.string.practice_listen_replay);
            item.options = new ArrayList<>(q.options);
            item.correct = q.options.get(q.correctIndex);
            item.instruction = type == 0 ? getString(R.string.practice_ask_en_vi)
                    : type == 1 ? getString(R.string.practice_ask_vi_en)
                    : getString(q.listenEnglish
                    ? R.string.practice_ask_listen_en : R.string.practice_ask_listen_vi);
            if (type == 3) item.audio = word.english;
        }
        return item;
    }

    private boolean canBuildChoiceQuestionForEveryWord(
            int type, List<VocabularyStore.Word> pool) {
        for (VocabularyStore.Word word : pool) {
            PracticeQuestion question = PracticeQuestion.create(
                    PracticeQuestion.Type.values()[type], word, pool, store, new Random());
            if (question.options.size() < 2) return false;
        }
        return true;
    }

    private boolean canBuildMatchingQuestionForEveryWord(List<VocabularyStore.Word> pool) {
        for (VocabularyStore.Word word : pool) {
            boolean hasPair = false;
            String english = PracticeQuestion.normalize(word.english);
            String meaning = PracticeQuestion.normalize(word.summary());
            for (VocabularyStore.Word other : pool) {
                if (word.id.equals(other.id)) continue;
                if (!english.equals(PracticeQuestion.normalize(other.english))
                        && !meaning.equals(PracticeQuestion.normalize(other.summary()))) {
                    hasPair = true;
                    break;
                }
            }
            if (!hasPair) return false;
        }
        return true;
    }

    private int answeredCount() {
        if (answers == null) return 0;
        int done = 0;
        for (int i = 0; i < answers.length; i++) if (answered(i)) done++;
        return done;
    }

    private void stylePopupDialog(androidx.appcompat.app.AlertDialog dialog) {
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
                int horizontalMargin = dp(20);
                int width = getResources().getDisplayMetrics().widthPixels - horizontalMargin * 2;
                dialog.getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
    }

    private android.graphics.drawable.GradientDrawable roundedRect(int fill, int stroke, int radiusDp) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(radiusDp));
        if (stroke != 0) bg.setStroke(dp(1), stroke);
        return bg;
    }

    private int modeIconRes(int type) {
        switch (type) {
            case 1: return R.drawable.ic_practice_vi_en;
            case 2: return R.drawable.ic_practice_fill;
            case 3: return R.drawable.ic_practice_listen;
            case 4: return R.drawable.ic_practice_match;
            default: return R.drawable.ic_practice_en_vi;
        }
    }

    private int modeAccent(int type) {
        switch (type) {
            case 1: return 0xFF087960;
            case 2: return 0xFFA85B06;
            case 3: return 0xFF3453C6;
            case 4: return 0xFFBC3045;
            default: return 0xFF4845CE;
        }
    }

    private int modeSoftBg(int type) {
        switch (type) {
            case 1: return 0xFFE8F7F2;
            case 2: return 0xFFFFF5E1;
            case 3: return 0xFFEDF2FF;
            case 4: return 0xFFFFE9EF;
            default: return 0xFFEDF2FF;
        }
    }

    private void question() {
        screen(examTitle());
        int done = answeredCount();
        int totalQ = questions.size();

        MaterialCardView progressCard = new MaterialCardView(this);
        progressCard.setCardBackgroundColor(getColor(R.color.surface));
        progressCard.setStrokeColor(getColor(R.color.border));
        progressCard.setStrokeWidth(dp(1));
        progressCard.setRadius(dp(18));
        progressCard.setCardElevation(0f);

        LinearLayout progress = new LinearLayout(this);
        progress.setOrientation(LinearLayout.VERTICAL);
        progress.setPadding(dp(15), dp(13), dp(15), dp(13));

        LinearLayout progressRow = new LinearLayout(this);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout posCol = new LinearLayout(this);
        posCol.setOrientation(LinearLayout.VERTICAL);
        TextView position = new TextView(this);
        position.setText(getString(R.string.sang_exam_question_position, index + 1, totalQ));
        position.setTextColor(getColor(R.color.text_primary));
        position.setTextSize(16);
        position.setTypeface(null, android.graphics.Typeface.BOLD);
        posCol.addView(position);
        TextView doneTv = new TextView(this);
        doneTv.setText("Đã trả lời " + done + "/" + totalQ + " câu");
        doneTv.setTextColor(getColor(R.color.text_secondary));
        doneTv.setTextSize(11.5f);
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(-2, -2);
        doneParams.topMargin = dp(2);
        posCol.addView(doneTv, doneParams);
        progressRow.addView(posCol, new LinearLayout.LayoutParams(0, -2, 1));

        time = new TextView(this);
        time.setTextSize(12);
        time.setTypeface(null, android.graphics.Typeface.BOLD);
        time.setTextColor(0xFF087960);
        time.setBackground(roundedRect(0xFFE8F7F2, 0xFFC6E8DC, 12));
        time.setPadding(dp(10), dp(6), dp(10), dp(6));
        progressRow.addView(time, new LinearLayout.LayoutParams(-2, -2));
        progress.addView(progressRow, new LinearLayout.LayoutParams(-1, -2));
        updateTimer();

        LinearProgressIndicator indicator = new LinearProgressIndicator(this);
        indicator.setIndicatorColor(0xFF3453C6);
        indicator.setTrackColor(0xFFE6EAF2);
        indicator.setTrackCornerRadius(dp(4));
        indicator.setTrackThickness(dp(6));
        indicator.setMax(totalQ);
        indicator.setProgress(index + 1);
        LinearLayout.LayoutParams indicatorParams = new LinearLayout.LayoutParams(-1, dp(6));
        indicatorParams.topMargin = dp(11);
        progress.addView(indicator, indicatorParams);

        progressCard.addView(progress, new android.view.ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams pCardParams = new LinearLayout.LayoutParams(-1, -2);
        pCardParams.bottomMargin = dp(12);
        body.addView(progressCard, pCardParams);

        Question q = questions.get(index);
        final int current = index;
        int accent = modeAccent(q.type);
        int softBg = modeSoftBg(q.type);

        MaterialCardView qCard = new MaterialCardView(this);
        qCard.setCardBackgroundColor(getColor(R.color.surface));
        qCard.setStrokeColor(getColor(R.color.border));
        qCard.setStrokeWidth(dp(1));
        qCard.setRadius(dp(20));
        qCard.setCardElevation(0f);

        LinearLayout qContent = new LinearLayout(this);
        qContent.setOrientation(LinearLayout.VERTICAL);
        qContent.setPadding(dp(16), dp(16), dp(16), dp(18));

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.setGravity(Gravity.CENTER_VERTICAL);
        badgeRow.setBackground(roundedRect(softBg, 0, 10));
        badgeRow.setPadding(dp(9), dp(5), dp(11), dp(5));

        ImageView modeIcon = new ImageView(this);
        modeIcon.setImageResource(modeIconRes(q.type));
        modeIcon.setImageTintList(ColorStateList.valueOf(accent));
        modeIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams mIconParams = new LinearLayout.LayoutParams(dp(15), dp(15));
        mIconParams.setMarginEnd(dp(6));
        badgeRow.addView(modeIcon, mIconParams);

        TextView modeLabel = new TextView(this);
        modeLabel.setText(modeName(q.type));
        modeLabel.setTextColor(accent);
        modeLabel.setTextSize(12);
        modeLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        badgeRow.addView(modeLabel);
        qContent.addView(badgeRow, new LinearLayout.LayoutParams(-2, -2));

        TextView inst = new TextView(this);
        inst.setText(instruction(q));
        inst.setTextSize(13);
        inst.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams instParams = new LinearLayout.LayoutParams(-1, -2);
        instParams.topMargin = dp(10);
        qContent.addView(inst, instParams);

        if (q.type == 3 && q.audio != null) {
            LinearLayout audioBox = new LinearLayout(this);
            audioBox.setOrientation(LinearLayout.VERTICAL);
            audioBox.setGravity(Gravity.CENTER_HORIZONTAL);
            audioBox.setBackground(roundedRect(0xFFF6F8FC, 0xFFE2E8F4, 16));
            audioBox.setPadding(dp(16), dp(22), dp(16), dp(20));
            LinearLayout.LayoutParams audioBoxParams = new LinearLayout.LayoutParams(-1, -2);
            audioBoxParams.topMargin = dp(12);

            MaterialButton playBtn = new MaterialButton(this);
            playBtn.setText(getString(R.string.sang_exam_play_audio));
            playBtn.setAllCaps(false);
            playBtn.setTextSize(14.5f);
            playBtn.setTypeface(null, android.graphics.Typeface.BOLD);
            playBtn.setTextColor(getColor(R.color.white));
            playBtn.setBackgroundTintList(ColorStateList.valueOf(0xFF3453C6));
            playBtn.setCornerRadius(dp(999));
            playBtn.setIconResource(R.drawable.ic_volume_up);
            playBtn.setIconTint(ColorStateList.valueOf(getColor(R.color.white)));
            playBtn.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
            playBtn.setIconPadding(dp(8));
            playBtn.setPadding(dp(22), dp(10), dp(22), dp(10));
            playBtn.setInsetTop(0);
            playBtn.setInsetBottom(0);
            playBtn.setOnClickListener(v -> speaker.speak(q.audio, false));
            audioBox.addView(playBtn, new LinearLayout.LayoutParams(-2, dp(48)));
            qContent.addView(audioBox, audioBoxParams);
        } else if (q.type == 2) {
            LinearLayout promptBox = new LinearLayout(this);
            promptBox.setOrientation(LinearLayout.VERTICAL);
            promptBox.setBackground(roundedRect(0xFFF6F8FC, 0xFFE2E8F4, 16));
            promptBox.setPadding(dp(14), dp(14), dp(14), dp(14));
            LinearLayout.LayoutParams promptBoxParams = new LinearLayout.LayoutParams(-1, -2);
            promptBoxParams.topMargin = dp(12);

            String[] parts = q.prompt.split("\n", 2);
            TextView meaningTv = new TextView(this);
            meaningTv.setText(parts[0]);
            meaningTv.setTextSize(20);
            meaningTv.setTypeface(null, android.graphics.Typeface.BOLD);
            meaningTv.setTextColor(getColor(R.color.text_primary));
            promptBox.addView(meaningTv, new LinearLayout.LayoutParams(-1, -2));

            if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                TextView sentenceTv = new TextView(this);
                sentenceTv.setText(parts[1]);
                sentenceTv.setTextSize(15);
                sentenceTv.setTextColor(0xFF4B546E);
                sentenceTv.setLineSpacing(dp(3), 1f);
                LinearLayout.LayoutParams sParams = new LinearLayout.LayoutParams(-1, -2);
                sParams.topMargin = dp(8);
                promptBox.addView(sentenceTv, sParams);
            }
            qContent.addView(promptBox, promptBoxParams);
        } else if (q.type != 4) {
            LinearLayout promptBox = new LinearLayout(this);
            promptBox.setOrientation(LinearLayout.VERTICAL);
            promptBox.setGravity(Gravity.CENTER);
            promptBox.setBackground(roundedRect(0xFFF6F8FC, 0xFFE2E8F4, 16));
            promptBox.setPadding(dp(16), dp(22), dp(16), dp(22));
            LinearLayout.LayoutParams promptBoxParams = new LinearLayout.LayoutParams(-1, -2);
            promptBoxParams.topMargin = dp(12);

            TextView wordTv = new TextView(this);
            wordTv.setText(q.prompt);
            wordTv.setTextSize(24);
            wordTv.setGravity(Gravity.CENTER);
            wordTv.setTypeface(null, android.graphics.Typeface.BOLD);
            wordTv.setTextColor(getColor(R.color.text_primary));
            promptBox.addView(wordTv, new LinearLayout.LayoutParams(-1, -2));
            qContent.addView(promptBox, promptBoxParams);
        }

        LinearLayout answerArea = new LinearLayout(this);
        answerArea.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams answerParams = new LinearLayout.LayoutParams(-1, -2);
        answerParams.topMargin = dp(16);

        if (q.type == 2) {
            com.google.android.material.textfield.TextInputLayout inputLayout =
                    new com.google.android.material.textfield.TextInputLayout(
                            new androidx.appcompat.view.ContextThemeWrapper(this, R.style.AppInput));
            inputLayout.setBoxBackgroundMode(com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE);
            inputLayout.setBoxBackgroundColor(0xFFFFFFFF);
            inputLayout.setBoxCornerRadii(dp(14), dp(14), dp(14), dp(14));
            inputLayout.setHint(getString(R.string.practice_answer_hint));
            com.google.android.material.textfield.TextInputEditText input =
                    new com.google.android.material.textfield.TextInputEditText(inputLayout.getContext());
            input.setSingleLine(true);
            input.setTextSize(16);
            input.setText(answers[current]);
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    answers[current] = s.toString();
                }
                @Override public void afterTextChanged(Editable value) {}
            });
            inputLayout.addView(input, new LinearLayout.LayoutParams(-1, -2));
            answerArea.addView(inputLayout, new LinearLayout.LayoutParams(-1, -2));
        } else if (q.type == 4) {
            renderMatchAnswers(answerArea, q, current);
        } else {
            renderChoiceAnswers(answerArea, q, current);
        }
        qContent.addView(answerArea, answerParams);

        qCard.addView(qContent, new android.view.ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams qCardParams = new LinearLayout.LayoutParams(-1, -2);
        qCardParams.bottomMargin = dp(14);
        body.addView(qCard, qCardParams);

        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER_VERTICAL);

        MaterialButton prevBtn = createNavPill("← Trước", index > 0, () -> move(index - 1));
        LinearLayout.LayoutParams prevParams = new LinearLayout.LayoutParams(0, dp(46), 1);
        prevParams.setMarginEnd(dp(8));
        navRow.addView(prevBtn, prevParams);

        MaterialButton nextBtn = createNavPill("Tiếp →", index + 1 < totalQ, () -> move(index + 1));
        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(0, dp(46), 1);
        navRow.addView(nextBtn, nextParams);

        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(-1, -2);
        navParams.bottomMargin = dp(8);
        body.addView(navRow, navParams);

        MaterialButton listBtn = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        listBtn.setText(getString(R.string.sang_exam_question_list) + " (" + done + "/" + totalQ + ")");
        listBtn.setAllCaps(false);
        listBtn.setTextSize(14);
        listBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        listBtn.setTextColor(0xFF3453C6);
        listBtn.setBackgroundTintList(ColorStateList.valueOf(0xFFEDF2FF));
        listBtn.setStrokeColor(ColorStateList.valueOf(0xFFD6E0FA));
        listBtn.setStrokeWidth(dp(1));
        listBtn.setCornerRadius(dp(14));
        listBtn.setIconResource(R.drawable.ic_assignment);
        listBtn.setIconTint(ColorStateList.valueOf(0xFF3453C6));
        listBtn.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        listBtn.setIconPadding(dp(8));
        listBtn.setIconSize(dp(18));
        listBtn.setInsetTop(0);
        listBtn.setInsetBottom(0);
        listBtn.setOnClickListener(v -> showQuestionList(doneTv));
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(-1, dp(46));
        listParams.bottomMargin = dp(10);
        body.addView(listBtn, listParams);

        MaterialButton submitBtn = new MaterialButton(this);
        submitBtn.setText(getString(R.string.sang_exam_submit));
        submitBtn.setAllCaps(false);
        submitBtn.setTextSize(15);
        submitBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        submitBtn.setTextColor(getColor(R.color.white));
        submitBtn.setBackgroundTintList(ColorStateList.valueOf(done == totalQ ? 0xFF087960 : 0xFF3453C6));
        submitBtn.setCornerRadius(dp(16));
        submitBtn.setInsetTop(0);
        submitBtn.setInsetBottom(0);
        submitBtn.setOnClickListener(v -> showSubmitDialog());
        LinearLayout.LayoutParams submitParams = new LinearLayout.LayoutParams(-1, dp(52));
        submitParams.bottomMargin = dp(12);
        body.addView(submitBtn, submitParams);
    }

    private void showRetryConfirmation(JSONArray retryQuestions) {
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_retry, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examRetryCancel).setOnClickListener(v -> dialog.dismiss());
        content.findViewById(R.id.examRetryConfirm).setOnClickListener(v -> {
            dialog.dismiss();
            if (questions == null || questions.isEmpty()) {
                Toast.makeText(this,
                        "Không thể làm lại bài: dữ liệu câu hỏi không còn đầy đủ.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            answers = new String[questions.size()];
            submitted = false;
            index = 0;
            deadline = 0L;
            keepCheckpointOnFinish = false;
            studyStartedAt = System.currentTimeMillis();
            hideKeyboard();
            question();
            startTimer();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        dialog.show();
    }

    private void showSubmitDialog() {
        int done = answeredCount();
        int totalQ = questions.size();
        int remaining = totalQ - done;
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_submit, null);
        TextView subtitle = content.findViewById(R.id.examSubmitSubtitle);
        subtitle.setText("Đã trả lời " + done + "/" + totalQ + " câu");
        TextView messageTv = content.findViewById(R.id.examSubmitMessage);
        if (remaining > 0) {
            messageTv.setText("Bạn còn " + remaining + " câu chưa trả lời. Bạn có chắc muốn nộp bài ngay không?");
        } else {
            messageTv.setText("Bạn đã hoàn thành tất cả câu hỏi. Sẵn sàng xem kết quả chưa?");
        }
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examSubmitCancel).setOnClickListener(v -> dialog.dismiss());
        content.findViewById(R.id.examSubmitConfirm).setOnClickListener(v -> {
            dialog.dismiss();
            result(true);
        });
        stylePopupDialog(dialog);
        dialog.show();
    }

    private MaterialButton createNavPill(String label, boolean enabled, Runnable action) {
        MaterialButton btn = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextSize(13);
        btn.setTypeface(null, android.graphics.Typeface.BOLD);
        btn.setTextColor(enabled ? 0xFF191D39 : 0xFF9AA3B5);
        btn.setBackgroundTintList(ColorStateList.valueOf(enabled ? 0xFFFFFFFF : 0xFFF4F6FA));
        btn.setStrokeColor(ColorStateList.valueOf(0xFFE2E8F4));
        btn.setStrokeWidth(dp(1));
        btn.setCornerRadius(dp(14));
        btn.setPadding(dp(6), 0, dp(6), 0);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setEnabled(enabled);
        if (enabled) btn.setOnClickListener(v -> action.run());
        return btn;
    }

    private void showQuestionList(TextView doneTv) {
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_question_list, null);
        int done = answeredCount();
        int totalQ = answers.length;
        TextView countBadge = content.findViewById(R.id.examListCount);
        countBadge.setText(done + "/" + totalQ);

        LinearLayout legend = content.findViewById(R.id.examListLegend);
        addLegendDot(legend, 0xFF3453C6, "Đang xem");
        addLegendDot(legend, 0xFF087960, "Đã làm");
        addLegendDot(legend, 0xFFD6DCE9, "Chưa làm");

        LinearLayout grid = content.findViewById(R.id.examListGrid);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();

        int columns = 5;
        int rows = (totalQ + columns - 1) / columns;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (r > 0) rowParams.topMargin = dp(8);
            for (int c = 0; c < columns; c++) {
                int pos = r * columns + c;
                if (pos >= totalQ) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(42), 1);
                    if (c > 0) sp.setMarginStart(dp(8));
                    row.addView(spacer, sp);
                    continue;
                }
                boolean isCurrent = pos == index;
                boolean isDone = answered(pos);
                TextView cell = new TextView(this);
                cell.setText(String.valueOf(pos + 1));
                cell.setTextSize(14);
                cell.setTypeface(null, android.graphics.Typeface.BOLD);
                cell.setGravity(Gravity.CENTER);
                if (isCurrent) {
                    cell.setBackground(roundedRect(0xFF3453C6, 0xFF3453C6, 12));
                    cell.setTextColor(0xFFFFFFFF);
                } else if (isDone) {
                    cell.setBackground(roundedRect(0xFFE8F7F2, 0xFF087960, 12));
                    cell.setTextColor(0xFF087960);
                } else {
                    cell.setBackground(roundedRect(0xFFF6F8FC, 0xFFE2E8F4, 12));
                    cell.setTextColor(0xFF585F79);
                }
                cell.setClickable(true);
                cell.setFocusable(true);
                cell.setOnClickListener(v -> {
                    dialog.dismiss();
                    move(pos);
                });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(42), 1);
                if (c > 0) cp.setMarginStart(dp(8));
                row.addView(cell, cp);
            }
            grid.addView(row, rowParams);
        }

        content.findViewById(R.id.examListClose).setOnClickListener(v -> dialog.dismiss());
        stylePopupDialog(dialog);
        dialog.show();
    }

    private void addLegendDot(LinearLayout parent, int color, String label) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(roundedRect(color, 0, 999));
        LinearLayout.LayoutParams dpParams = new LinearLayout.LayoutParams(dp(10), dp(10));
        dpParams.setMarginEnd(dp(5));
        item.addView(dot, dpParams);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTextColor(getColor(R.color.text_secondary));
        item.addView(tv);
        parent.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void renderChoiceAnswers(LinearLayout parent, Question question, int current) {
        String[] letters = {"A", "B", "C", "D", "E", "F"};
        List<View> optionRows = new ArrayList<>();
        if (question.options == null) question.options = new ArrayList<>();
        for (int i = 0; i < question.options.size(); i++) {
            final int pos = i;
            String label = question.options.get(i);
            String letter = i < letters.length ? letters[i] : String.valueOf(i + 1);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(12), dp(14), dp(12));
            row.setClickable(true);
            row.setFocusable(true);
            row.setTag(label);

            TextView badge = new TextView(this);
            badge.setText(letter);
            badge.setTextSize(13);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            row.addView(badge, new LinearLayout.LayoutParams(dp(32), dp(32)));

            TextView text = new TextView(this);
            text.setText(label);
            text.setTextSize(15);
            text.setTextColor(getColor(R.color.text_primary));
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1);
            textParams.setMarginStart(dp(12));
            row.addView(text, textParams);

            styleChoiceRow(row, badge, text, label.equals(answers[current]));
            optionRows.add(row);

            row.setOnClickListener(view -> {
                answers[current] = label;
                for (int j = 0; j < optionRows.size(); j++) {
                    LinearLayout r = (LinearLayout) optionRows.get(j);
                    TextView b = (TextView) r.getChildAt(0);
                    TextView t = (TextView) r.getChildAt(1);
                    styleChoiceRow(r, b, t, label.equals(r.getTag()));
                }
            });

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (pos > 0) rowParams.topMargin = dp(9);
            parent.addView(row, rowParams);
        }
    }

    private void styleChoiceRow(LinearLayout row, TextView badge, TextView text, boolean selected) {
        row.setBackground(roundedRect(
                selected ? 0xFFEEF3FF : 0xFFF7F9FC,
                selected ? 0xFF3453C6 : 0xFFE2E8F4,
                14));
        badge.setBackground(roundedRect(
                selected ? 0xFF3453C6 : 0xFFFFFFFF,
                selected ? 0xFF3453C6 : 0xFFD6DCE9,
                10));
        badge.setTextColor(selected ? 0xFFFFFFFF : 0xFF585F79);
        text.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        text.setTextColor(selected ? 0xFF1E3A8A : 0xFF191D39);
    }

    private void renderMatchAnswers(LinearLayout parent, Question question, int current) {
        if (question.matchWords == null || question.matchWords.length != 2
                || question.options == null || question.options.size() < 2) {
            TextView unavailable = new TextView(this);
            unavailable.setText("Câu nối cặp không còn dữ liệu đầy đủ.");
            unavailable.setTextSize(14);
            unavailable.setTextColor(getColor(R.color.text_secondary));
            unavailable.setGravity(Gravity.CENTER);
            unavailable.setPadding(dp(12), dp(16), dp(12), dp(16));
            parent.addView(unavailable, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        String[] selected = matchSelections(answers[current]);
        int[] activeLeft = {-1};

        TextView hint = new TextView(this);
        hint.setText("Chạm từ tiếng Anh bên trái rồi chạm nghĩa tương ứng bên phải.");
        hint.setTextSize(12.5f);
        hint.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.bottomMargin = dp(10);
        parent.addView(hint, hintParams);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView leftHead = new TextView(this);
        leftHead.setText("TIẾNG ANH");
        leftHead.setTextSize(10.5f);
        leftHead.setTypeface(null, android.graphics.Typeface.BOLD);
        leftHead.setTextColor(0xFF66748D);
        leftHead.setGravity(Gravity.CENTER);
        headerRow.addView(leftHead, new LinearLayout.LayoutParams(0, -2, 1));
        TextView rightHead = new TextView(this);
        rightHead.setText("NGHĨA TIẾNG VIỆT");
        rightHead.setTextSize(10.5f);
        rightHead.setTypeface(null, android.graphics.Typeface.BOLD);
        rightHead.setTextColor(0xFF66748D);
        rightHead.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rhParams = new LinearLayout.LayoutParams(0, -2, 1);
        rhParams.setMarginStart(dp(10));
        headerRow.addView(rightHead, rhParams);
        LinearLayout.LayoutParams headParams = new LinearLayout.LayoutParams(-1, -2);
        headParams.bottomMargin = dp(6);
        parent.addView(headerRow, headParams);

        LinearLayout columns = new LinearLayout(this);
        columns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout colLeft = new LinearLayout(this);
        colLeft.setOrientation(LinearLayout.VERTICAL);
        LinearLayout colRight = new LinearLayout(this);
        colRight.setOrientation(LinearLayout.VERTICAL);
        columns.addView(colLeft, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams rightColParams = new LinearLayout.LayoutParams(0, -2, 1);
        rightColParams.setMarginStart(dp(10));
        columns.addView(colRight, rightColParams);
        parent.addView(columns, new LinearLayout.LayoutParams(-1, -2));

        int pairCount = question.matchWords.length;
        int optionCount = question.options.size();
        LinearLayout[] leftCards = new LinearLayout[pairCount];
        TextView[] leftBadges = new TextView[pairCount];
        TextView[] leftTexts = new TextView[pairCount];
        LinearLayout[] rightCards = new LinearLayout[optionCount];
        TextView[] rightBadges = new TextView[optionCount];
        TextView[] rightTexts = new TextView[optionCount];

        int[] pairColors = {0xFF3453C6, 0xFF087960, 0xFFD97706, 0xFFBC3045};
        int[] pairBgs = {0xFFEEF3FF, 0xFFE8F7F2, 0xFFFFF5E1, 0xFFFFE9EF};

        MaterialButton clearBtn = new MaterialButton(this, null,
                android.R.attr.borderlessButtonStyle);
        clearBtn.setText("Bỏ ghép cặp");
        clearBtn.setAllCaps(false);
        clearBtn.setTextSize(12.5f);
        clearBtn.setTextColor(0xFF585F79);
        clearBtn.setMinHeight(dp(34));
        clearBtn.setMinimumHeight(dp(34));
        clearBtn.setInsetTop(0);
        clearBtn.setInsetBottom(0);

        Runnable refreshMatch = () -> {
            boolean anyPaired = false;
            for (int i = 0; i < pairCount; i++) {
                boolean paired = !selected[i].isEmpty();
                if (paired) anyPaired = true;
                boolean isActive = activeLeft[0] == i;
                int color = pairColors[i % pairColors.length];
                int bg = pairBgs[i % pairBgs.length];
                if (isActive) {
                    leftCards[i].setBackground(roundedRect(bg, color, 14));
                    leftBadges[i].setVisibility(View.VISIBLE);
                    leftBadges[i].setText(String.valueOf(i + 1));
                    leftBadges[i].setBackground(roundedRect(color, 0, 999));
                    leftBadges[i].setTextColor(0xFFFFFFFF);
                    leftTexts[i].setTextColor(color);
                    leftTexts[i].setTypeface(null, android.graphics.Typeface.BOLD);
                } else if (paired) {
                    leftCards[i].setBackground(roundedRect(bg, color, 14));
                    leftBadges[i].setVisibility(View.VISIBLE);
                    leftBadges[i].setText(String.valueOf(i + 1));
                    leftBadges[i].setBackground(roundedRect(color, 0, 999));
                    leftBadges[i].setTextColor(0xFFFFFFFF);
                    leftTexts[i].setTextColor(0xFF191D39);
                    leftTexts[i].setTypeface(null, android.graphics.Typeface.BOLD);
                } else {
                    leftCards[i].setBackground(roundedRect(0xFFF7F9FC, 0xFFE2E8F4, 14));
                    leftBadges[i].setVisibility(View.GONE);
                    leftTexts[i].setTextColor(0xFF191D39);
                    leftTexts[i].setTypeface(null, android.graphics.Typeface.BOLD);
                }
            }
            for (int j = 0; j < optionCount; j++) {
                String meaning = question.options.get(j);
                int matchedPair = -1;
                for (int i = 0; i < pairCount; i++) {
                    if (meaning.equals(selected[i])) {
                        matchedPair = i;
                        break;
                    }
                }
                if (matchedPair >= 0) {
                    int color = pairColors[matchedPair % pairColors.length];
                    int bg = pairBgs[matchedPair % pairBgs.length];
                    rightCards[j].setBackground(roundedRect(bg, color, 14));
                    rightBadges[j].setVisibility(View.VISIBLE);
                    rightBadges[j].setText(String.valueOf(matchedPair + 1));
                    rightBadges[j].setBackground(roundedRect(color, 0, 999));
                    rightBadges[j].setTextColor(0xFFFFFFFF);
                    rightTexts[j].setTextColor(0xFF191D39);
                    rightTexts[j].setTypeface(null, android.graphics.Typeface.BOLD);
                } else {
                    rightCards[j].setBackground(roundedRect(0xFFF7F9FC, 0xFFE2E8F4, 14));
                    rightBadges[j].setVisibility(View.GONE);
                    rightTexts[j].setTextColor(0xFF191D39);
                    rightTexts[j].setTypeface(null, android.graphics.Typeface.NORMAL);
                }
            }
            clearBtn.setVisibility(anyPaired ? View.VISIBLE : View.GONE);
        };

        for (int i = 0; i < pairCount; i++) {
            final int wordIndex = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setMinimumHeight(dp(74));
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            card.setClickable(true);
            card.setFocusable(true);

            TextView badge = new TextView(this);
            badge.setTextSize(10.5f);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            bParams.bottomMargin = dp(4);
            card.addView(badge, bParams);

            TextView label = new TextView(this);
            label.setText(question.matchWords[i]);
            label.setTextSize(15);
            label.setGravity(Gravity.CENTER);
            card.addView(label, new LinearLayout.LayoutParams(-1, -2));

            leftCards[i] = card;
            leftBadges[i] = badge;
            leftTexts[i] = label;
            card.setOnClickListener(v -> {
                if (activeLeft[0] == wordIndex) {
                    activeLeft[0] = -1;
                } else {
                    activeLeft[0] = wordIndex;
                }
                refreshMatch.run();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) cp.topMargin = dp(8);
            colLeft.addView(card, cp);
        }

        for (int j = 0; j < optionCount; j++) {
            final String meaning = question.options.get(j);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setMinimumHeight(dp(74));
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            card.setClickable(true);
            card.setFocusable(true);

            TextView badge = new TextView(this);
            badge.setTextSize(10.5f);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            bParams.bottomMargin = dp(4);
            card.addView(badge, bParams);

            TextView label = new TextView(this);
            label.setText(meaning);
            label.setTextSize(14);
            label.setGravity(Gravity.CENTER);
            card.addView(label, new LinearLayout.LayoutParams(-1, -2));

            rightCards[j] = card;
            rightBadges[j] = badge;
            rightTexts[j] = label;
            card.setOnClickListener(v -> {
                int target = activeLeft[0];
                if (target < 0) {
                    for (int k = 0; k < pairCount; k++) {
                        if (selected[k].isEmpty()) {
                            target = k;
                            break;
                        }
                    }
                }
                if (target < 0) return;
                for (int k = 0; k < pairCount; k++) {
                    if (k != target && meaning.equals(selected[k])) selected[k] = "";
                }
                selected[target] = meaning;
                answers[current] = selected[0].isEmpty() && selected[1].isEmpty()
                        ? null : selected[0] + "\n" + selected[1];
                activeLeft[0] = -1;
                refreshMatch.run();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            if (j > 0) cp.topMargin = dp(8);
            colRight.addView(card, cp);
        }

        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(-2, -2);
        clearParams.gravity = Gravity.END;
        clearParams.topMargin = dp(8);
        parent.addView(clearBtn, clearParams);
        clearBtn.setOnClickListener(v -> {
            for (int k = 0; k < pairCount; k++) selected[k] = "";
            answers[current] = null;
            activeLeft[0] = -1;
            refreshMatch.run();
        });

        refreshMatch.run();
    }

    private static String[] matchSelections(String answer) {
        if (answer == null) return new String[]{"", ""};
        String[] parts = answer.split("\n", -1);
        return parts.length == 2 ? parts : new String[]{"", ""};
    }

    private void addNavigationButton(LinearLayout parent, String label, Runnable action) {
        MaterialButton button = (MaterialButton) getLayoutInflater()
                .inflate(R.layout.item_sang_button, parent, false);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        if (parent.getChildCount() > 0) params.leftMargin = dp(8);
        parent.addView(button, params);
    }

    private String instruction(Question question) {
        if (question.instruction != null) return question.instruction;
        switch (question.type) {
            case 0: return getString(R.string.practice_ask_en_vi);
            case 1: return getString(R.string.practice_ask_vi_en);
            case 2: return getString(R.string.practice_ask_fill);
            case 3: return getString(R.string.practice_listen_replay);
            default: return getString(R.string.sang_exam_match_instruction);
        }
    }

    private boolean answered(int i) {
        if (answers[i] == null || answers[i].trim().isEmpty()) return false;
        if (questions.get(i).type != 4) return true;
        String[] meanings = matchSelections(answers[i]);
        return !meanings[0].isEmpty() && !meanings[1].isEmpty();
    }
    private void move(int next) {
        if (submitted) return;
        android.widget.ScrollView scroll =
                findViewById(R.id.sangScroll);
        int scrollY = scroll == null ? 0 : scroll.getScrollY();
        speaker.stop();
        index = next;
        question();
        if (scroll == null) return;
        android.widget.ScrollView rebuilt = findViewById(R.id.sangScroll);
        if (rebuilt != null) rebuilt.post(() -> rebuilt.scrollTo(0, scrollY));
    }
    private void startTimer() {
        if (deadline == 0) return;
        timer = new CountDownTimer(Math.max(1, deadline - System.currentTimeMillis()), 250) {
            public void onTick(long left) { updateTimer(); }
            public void onFinish() { result(true); }
        }.start();
    }
    private void updateTimer() {
        if (time == null) return;
        if (deadline == 0) {
            time.setText(R.string.sang_exam_time_unlimited);
            time.setTextColor(0xFF087960);
            time.setBackground(roundedRect(0xFFE8F7F2, 0xFFC6E8DC, 12));
            return;
        }
        long seconds = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        time.setText(getString(R.string.sang_exam_time_remaining, seconds / 60, seconds % 60));
        boolean urgent = seconds < 60;
        time.setTextColor(urgent ? 0xFFBC3045 : 0xFF087960);
        time.setBackground(roundedRect(urgent ? 0xFFFFE9EF : 0xFFE8F7F2,
                urgent ? 0xFFF5CBD2 : 0xFFC6E8DC, 12));
    }

    private void result(boolean save) {
        if (save && submitted) return;
        flushStudyTime();
        submitted = true;
        if (timer != null) timer.cancel();
        speaker.stop();
        deleteCheckpoint();
        int correct = 0, skipped = 0;
        JSONArray rows = new JSONArray();
        int[] modeTotal = new int[MODE_NAMES.length], modeRight = new int[MODE_NAMES.length];
        for (int i = 0; i < answers.length; i++) {
            Question q = questions.get(i);
            boolean hasAnswer = answered(i);
            boolean right = hasAnswer && (q.type == 2 ? PracticeQuestion.normalize(answers[i])
                    .equals(PracticeQuestion.normalize(q.correct)) : q.correct.equals(answers[i]));
            modeTotal[q.type]++;
            if (right) { correct++; modeRight[q.type]++; }
            if (!hasAnswer) skipped++;
            String prompt = q.audio == null ? q.prompt
                    : getString(R.string.sang_review_audio, q.audio);
            String answer = hasAnswer ? formatReviewAnswer(q, answers[i]) : "";
            rows.put(new SangExamReview(prompt, instruction(q), answer,
                    formatReviewAnswer(q, q.correct), right).toJson());
        }
        int percent = correct * 100 / answers.length;
        boolean celebrate = SangExamPolicy.passes(percent, passThreshold);
        String score = correct + "/" + answers.length + " câu đúng · " + percent + "%";
        if (examName == null || examName.trim().isEmpty()) examName = examTitle();
        if (save && uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            try {
                long time = System.currentTimeMillis();
                JSONArray totals = new JSONArray(), right = new JSONArray();
                JSONArray retryQuestions = new JSONArray();
                for (int i = 0; i < MODE_NAMES.length; i++) {
                    totals.put(modeTotal[i]);
                    right.put(modeRight[i]);
                }
                for (Question question : questions) retryQuestions.put(questionToJson(question));
                JSONObject record = new JSONObject()
                        .put("time", time)
                        .put("score", score)
                        .put("percent", percent)
                        .put("mode", examTitle())
                        .put("rows", rows)
                        .put("totals", totals)
                        .put("right", right)
                        .put("questions", retryQuestions)
                        .put("practice", practiceExam)
                        .put("name", examName)
                        .put("threshold", passThreshold)
                        .put("passed", SangExamPolicy.passes(percent, passThreshold));
                LearningData data = LearningData.get(this);
                if (data != null) {
                    data.put(LearningData.key(LearningData.EXAMS, String.valueOf(time)),
                            LearningData.fields(
                                    "time", time,
                                    "score", score,
                                    "percent", (long) percent,
                                    "mode", examTitle(),
                                    "payload", record.toString()
                            ));
                }
            } catch (JSONException error) {
                message(getString(R.string.sang_exam_result_history_error));
            }
        }
        screen(getString(R.string.sang_exam_result_title));
        int wrong = answers.length - correct - skipped;
        int accent = celebrate ? 0xFF087960 : percent >= 50 ? 0xFF3453C6 : 0xFFBC3045;
        int badgeBg = celebrate ? 0xFFE8F7F2 : percent >= 50 ? 0xFFEDF2FF : 0xFFFFE9EF;
        int badgeStroke = celebrate ? 0xFFC6E8DC : percent >= 50 ? 0xFFD6E0FA : 0xFFF5CBD2;

        MaterialCardView summaryCard = new MaterialCardView(this);
        summaryCard.setCardBackgroundColor(getColor(R.color.surface));
        summaryCard.setStrokeColor(getColor(R.color.border));
        summaryCard.setStrokeWidth(dp(1));
        summaryCard.setRadius(dp(22));
        summaryCard.setCardElevation(0f);

        LinearLayout summary = new LinearLayout(this);
        summary.setOrientation(LinearLayout.VERTICAL);
        summary.setGravity(Gravity.CENTER_HORIZONTAL);
        summary.setPadding(dp(18), dp(20), dp(18), dp(18));

        TextView percentBadge = new TextView(this);
        percentBadge.setText(percent + "%");
        percentBadge.setTextSize(28);
        percentBadge.setTypeface(null, android.graphics.Typeface.BOLD);
        percentBadge.setTextColor(accent);
        percentBadge.setGravity(Gravity.CENTER);
        percentBadge.setBackground(roundedRect(badgeBg, badgeStroke, 999));
        summary.addView(percentBadge, new LinearLayout.LayoutParams(dp(92), dp(92)));

        TextView headingTv = new TextView(this);
        headingTv.setText(celebrate ? "Chúc mừng, bạn làm rất tốt!"
                : getString(R.string.sang_exam_result_completed));
        headingTv.setTextSize(18);
        headingTv.setTypeface(null, android.graphics.Typeface.BOLD);
        headingTv.setTextColor(getColor(R.color.text_primary));
        headingTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hParams = new LinearLayout.LayoutParams(-1, -2);
        hParams.topMargin = dp(12);
        summary.addView(headingTv, hParams);

        TextView scoreTv = new TextView(this);
        scoreTv.setText(correct + " / " + answers.length + " câu đúng");
        scoreTv.setTextSize(13.5f);
        scoreTv.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams scParams = new LinearLayout.LayoutParams(-2, -2);
        scParams.topMargin = dp(4);
        summary.addView(scoreTv, scParams);

        TextView statusTv = new TextView(this);
        statusTv.setText((celebrate ? "Đạt" : "Chưa đạt") + " · mức yêu cầu " + passThreshold + "%");
        statusTv.setTextSize(12.5f);
        statusTv.setTypeface(null, android.graphics.Typeface.BOLD);
        statusTv.setTextColor(accent);
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setBackground(roundedRect(badgeBg, badgeStroke, 12));
        statusTv.setPadding(dp(12), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-2, -2);
        statusParams.topMargin = dp(10);
        summary.addView(statusTv, statusParams);

        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sRowParams = new LinearLayout.LayoutParams(-1, -2);
        sRowParams.topMargin = dp(16);
        addResultStatTile(statsRow, String.valueOf(correct), "Đúng", 0xFF087960, 0xFFE8F7F2, false);
        addResultStatTile(statsRow, String.valueOf(wrong), "Sai", 0xFFBC3045, 0xFFFFE9EF, false);
        addResultStatTile(statsRow, String.valueOf(skipped), "Bỏ qua", 0xFF585F79, 0xFFF1F4F9, true);
        summary.addView(statsRow, sRowParams);

        summaryCard.addView(summary, new android.view.ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(-1, -2);
        summaryParams.bottomMargin = dp(14);
        body.addView(summaryCard, summaryParams);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton historyBtn = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        historyBtn.setText(getString(R.string.sang_exam_open_history));
        historyBtn.setAllCaps(false);
        historyBtn.setTextSize(12.5f);
        historyBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        historyBtn.setGravity(Gravity.CENTER);
        historyBtn.setMaxLines(2);
        historyBtn.setMinHeight(dp(56));
        historyBtn.setPadding(dp(6), 0, dp(6), 0);
        historyBtn.setTextColor(0xFF3453C6);
        historyBtn.setStrokeColor(ColorStateList.valueOf(0xFFD6E0FA));
        historyBtn.setBackgroundTintList(ColorStateList.valueOf(0xFFEDF2FF));
        historyBtn.setStrokeWidth(dp(1));
        historyBtn.setCornerRadius(dp(14));
        historyBtn.setInsetTop(0);
        historyBtn.setInsetBottom(0);
        historyBtn.setOnClickListener(v -> open(SangExamHistoryActivity.class));
        LinearLayout.LayoutParams histParams = new LinearLayout.LayoutParams(0, dp(56), 1);
        histParams.setMarginEnd(dp(8));
        actionRow.addView(historyBtn, histParams);

        MaterialButton retryBtn = new MaterialButton(this);
        retryBtn.setText(getString(R.string.sang_exam_retry));
        retryBtn.setAllCaps(false);
        retryBtn.setTextSize(12.5f);
        retryBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        retryBtn.setGravity(Gravity.CENTER);
        retryBtn.setMaxLines(2);
        retryBtn.setMinHeight(dp(56));
        retryBtn.setPadding(dp(6), 0, dp(6), 0);
        retryBtn.setTextColor(getColor(R.color.white));
        retryBtn.setBackgroundTintList(ColorStateList.valueOf(0xFF3453C6));
        retryBtn.setCornerRadius(dp(14));
        retryBtn.setInsetTop(0);
        retryBtn.setInsetBottom(0);
        retryBtn.setOnClickListener(v -> {
            try {
                JSONArray retryQuestions = new JSONArray();
                for (Question question : questions) retryQuestions.put(questionToJson(question));
                showRetryConfirmation(retryQuestions);
            } catch (JSONException error) {
                message(getString(R.string.sang_exam_result_history_error));
            }
        });
        actionRow.addView(retryBtn, new LinearLayout.LayoutParams(0, dp(56), 1));
        LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(-1, -2);
        actParams.bottomMargin = dp(16);
        body.addView(actionRow, actParams);

        TextView reviewHeading = new TextView(this);
        reviewHeading.setText("Chi tiết đáp án");
        reviewHeading.setTextSize(16);
        reviewHeading.setTypeface(null, android.graphics.Typeface.BOLD);
        reviewHeading.setTextColor(getColor(R.color.text_primary));
        LinearLayout.LayoutParams rhParams = new LinearLayout.LayoutParams(-1, -2);
        rhParams.bottomMargin = dp(10);
        body.addView(reviewHeading, rhParams);

        SangExamReview.render(this, rows);
        if (celebrate && save) SangCelebration.play(findViewById(android.R.id.content));
    }

    private void addResultStatTile(LinearLayout parent, String value, String label,
            int tint, int bg, boolean last) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(roundedRect(bg, 0, 14));
        tile.setPadding(dp(6), dp(8), dp(6), dp(8));

        TextView valTv = new TextView(this);
        valTv.setText(value);
        valTv.setTextSize(19);
        valTv.setTypeface(null, android.graphics.Typeface.BOLD);
        valTv.setTextColor(tint);
        valTv.setGravity(Gravity.CENTER);
        valTv.setWidth(dp(48));
        tile.addView(valTv);

        TextView lblTv = new TextView(this);
        lblTv.setText(label);
        lblTv.setTextSize(11.5f);
        lblTv.setTextColor(getColor(R.color.text_secondary));
        lblTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lParams = new LinearLayout.LayoutParams(-2, -2);
        lParams.topMargin = dp(2);
        tile.addView(lblTv, lParams);

        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(0, dp(64), 1);
        if (!last) tileParams.setMarginEnd(dp(8));
        parent.addView(tile, tileParams);
    }

    private static String formatReviewAnswer(Question question, String answer) {
        if (question.type != 4 || question.matchWords == null) return answer;
        String[] meanings = answer.split("\n", 2);
        if (meanings.length != 2) return answer;
        return question.matchWords[0] + " → " + meanings[0] + "\n"
                + question.matchWords[1] + " → " + meanings[1];
    }

    static JSONArray history(android.content.Context context, String uid) {
        JSONArray result = new JSONArray();
        if (uid == null) return result;
        LearningData data = LearningData.get(context);
        if (data == null) return result;
        List<Map<String, Object>> rows = data.list(LearningData.EXAMS);
        rows.sort((a, b) -> Long.compare(longValue(a.get("time")), longValue(b.get("time"))));
        for (Map<String, Object> row : rows) {
            Object payload = row.get("payload");
            if (payload instanceof String) {
                try {
                    result.put(new JSONObject((String) payload));
                } catch (JSONException ignored) {}
            }
        }
        return result;
    }

    private static long longValue(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        return 0L;
    }

    private DocumentReference checkpointReference() {
        return FirebaseManager.getInstance().getUsersRef().document(uid)
                .collection(Constants.COLLECTION_EXAM_CHECKPOINTS).document("active");
    }

    private void restoreCheckpoint(Bundle state) {
        checkpoint = state.getString("checkpoint");
        screen(getString(R.string.sang_exam_restore_title));
        text(section(getString(R.string.sang_exam_restore_title), R.color.primary_light),
                getString(R.string.sang_exam_restore_loading));
        checkpointReference().get().addOnCompleteListener(this, task -> {
            if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
                finish();
                return;
            }
            if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()
                    || !restoreCheckpoint(task.getResult())) {
                screen(getString(R.string.sang_exam_restore_failed_title));
                LinearLayout error = section("Tiến độ chưa tải được", R.color.rose);
                text(error, getString(R.string.sang_exam_restore_failed_message));
                primary(getString(R.string.sang_exam_retry_restore), () -> restoreCheckpoint(state));
                button(getString(R.string.sang_exam_discard_restore), () -> {
                    deleteCheckpoint();
                    checkpoint = null;
                    setup(null);
                    catalog = CatalogRepository.watch(this, () -> {
                        store.reload();
                        documentSourceCount();
                    });
                });
                return;
            }
            if (submitted) result(false);
            else if (deadline > 0 && deadline <= System.currentTimeMillis()) result(true);
            else {
                question();
                startTimer();
            }
        });
    }

    private boolean restoreCheckpoint(DocumentSnapshot document) {
        Object rawQuestions = document.get("questions");
        if (!(rawQuestions instanceof List) || ((List<?>) rawQuestions).isEmpty()) return false;

        ArrayList<Question> restoredQuestions = new ArrayList<>();
        for (Object value : (List<?>) rawQuestions) {
            if (!(value instanceof Map)) return false;
            Map<?, ?> fields = (Map<?, ?>) value;
            Object type = fields.get("type");
            if (!(type instanceof Number)) return false;
            Question question = new Question();
            question.type = ((Number) type).intValue();
            question.prompt = stringValue(fields.get("prompt"));
            question.correct = stringValue(fields.get("correct"));
            question.audio = stringValue(fields.get("audio"));
            question.matchWords = stringArray(fields.get("matchWords"));
            question.options = stringList(fields.get("options"));
            question.instruction = stringValue(fields.get("instruction"));
            if (question.type == 2 && question.options == null) {
                question.options = new ArrayList<>();
            }
            if (question.type < 0 || question.type >= MODE_NAMES.length || question.correct == null
                    || question.options == null
                    || (question.type == 4 && (question.matchWords == null
                    || question.matchWords.length != 2 || question.options.size() < 2))) return false;
            restoredQuestions.add(question);
        }

        questions = restoredQuestions;
        answers = new String[questions.size()];
        Object rawAnswers = document.get("answers");
        if (rawAnswers instanceof List) {
            List<?> savedAnswers = (List<?>) rawAnswers;
            for (int i = 0; i < Math.min(savedAnswers.size(), answers.length); i++) {
                String answer = stringValue(savedAnswers.get(i));
                answers[i] = answer == null || answer.isEmpty() ? null : answer;
            }
        }
        Object rawIndex = document.get("index");
        Number savedIndex = rawIndex instanceof Number ? (Number) rawIndex : null;
        index = savedIndex == null ? 0 : Math.max(0, Math.min(savedIndex.intValue(), questions.size() - 1));
        Object rawDeadline = document.get("deadline");
        Number savedDeadline = rawDeadline instanceof Number ? (Number) rawDeadline : null;
        deadline = savedDeadline == null ? 0L : savedDeadline.longValue();
        submitted = Boolean.TRUE.equals(document.getBoolean("submitted"));
        return true;
    }

    private static String stringValue(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static ArrayList<String> stringList(Object value) {
        if (!(value instanceof List)) return null;
        ArrayList<String> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (!(item instanceof String)) return null;
            result.add((String) item);
        }
        return result;
    }

    private static String[] stringArray(Object value) {
        if (value == null) return null;
        ArrayList<String> values = stringList(value);
        return values == null ? null : values.toArray(new String[0]);
    }

    private JSONObject questionToJson(Question question) throws JSONException {
        JSONObject fields = new JSONObject();
        fields.put("type", question.type);
        fields.put("prompt", question.prompt);
        fields.put("correct", question.correct);
        fields.put("instruction", question.instruction);
        fields.put("audio", question.audio);
        if (question.matchWords != null) fields.put("matchWords", new JSONArray(Arrays.asList(question.matchWords)));
        if (question.options != null) fields.put("options", new JSONArray(question.options));
        return fields;
    }

    private boolean restoreRetryQuestions(JSONArray rawQuestions) {
        if (rawQuestions == null || rawQuestions.length() == 0) return false;
        ArrayList<Question> restored = new ArrayList<>();
        for (int i = 0; i < rawQuestions.length(); i++) {
            JSONObject fields = rawQuestions.optJSONObject(i);
            if (fields == null) return false;
            Question question = new Question();
            question.type = fields.optInt("type", -1);
            question.prompt = fields.optString("prompt", null);
            question.correct = fields.optString("correct", null);
            question.instruction = fields.optString("instruction", "");
            question.audio = fields.optString("audio", "");
            if (question.audio != null && question.audio.isEmpty()) question.audio = null;
            JSONArray matchWords = fields.optJSONArray("matchWords");
            if (matchWords != null && matchWords.length() == 2) {
                question.matchWords = new String[]{matchWords.optString(0), matchWords.optString(1)};
            }
            JSONArray options = fields.optJSONArray("options");
            if (options != null) {
                question.options = new ArrayList<>();
                for (int j = 0; j < options.length(); j++) {
                    question.options.add(options.optString(j));
                }
            }
            if (question.type < 0 || question.type >= MODE_NAMES.length
                    || question.prompt == null || question.prompt.trim().isEmpty()
                    || question.correct == null || question.correct.trim().isEmpty()) return false;
            if (question.type == 4) {
                if (question.matchWords == null || question.matchWords.length != 2
                        || question.options == null || question.options.size() < 2) return false;
            } else if (question.type != 2) {
                if (question.options == null || question.options.size() < 2) return false;
            } else if (question.options == null) {
                question.options = new ArrayList<>();
            }
            restored.add(question);
        }
        questions = restored;
        answers = new String[questions.size()];
        submitted = false;
        index = 0;
        studyStartedAt = System.currentTimeMillis();
        keepCheckpointOnFinish = false;
        return true;
    }

    private void saveCheckpoint() {
        if (questions == null || submitted || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        List<Map<String, Object>> savedQuestions = new ArrayList<>();
        for (Question question : questions) {
            Map<String, Object> fields = new HashMap<>();
            fields.put("type", (long) question.type);
            fields.put("prompt", question.prompt);
            fields.put("correct", question.correct);
            fields.put("instruction", question.instruction);
            fields.put("audio", question.audio);
            fields.put("matchWords", question.matchWords == null
                    ? Collections.emptyList() : Arrays.asList(question.matchWords));
            fields.put("options", question.options);
            savedQuestions.add(fields);
        }
        List<String> savedAnswers = new ArrayList<>();
        for (String answer : answers) savedAnswers.add(answer == null ? "" : answer);
        Map<String, Object> values = new HashMap<>();
        values.put("uid", uid);
        values.put("questions", savedQuestions);
        values.put("answers", savedAnswers);
        values.put("index", (long) index);
        values.put("deadline", deadline);
        values.put("submitted", submitted);
        values.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        checkpoint = "active";
        checkpointReference().set(values)
                .addOnFailureListener(error ->
                        android.util.Log.e("SangExam", "Could not save the active exam to Firebase", error));
    }

    private void deleteCheckpoint() {
        if (checkpoint == null || uid == null
                || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        checkpointReference().delete().addOnFailureListener(error ->
                android.util.Log.e("SangExam", "Could not delete the completed exam checkpoint", error));
        checkpoint = null;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (questions == null) {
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
            return;
        }
        saveCheckpoint();
        state.putString("checkpoint", checkpoint);
        state.putLong("deadline", deadline); state.putInt("index", index);
        state.putBoolean("submitted", submitted);
    }

    @Override void navigateFromSection(Runnable navigate) {
        if (questions == null || submitted) { navigate.run(); return; }
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_leave, null);
        TextView subtitle = content.findViewById(R.id.examLeaveSubtitle);
        subtitle.setText("Đã làm " + answeredCount() + "/" + questions.size() + " câu");
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examLeaveSave).setOnClickListener(v -> {
            dialog.dismiss();
            keepCheckpointOnFinish = true;
            saveCheckpoint();
            navigate.run();
            if (!isFinishing()) finish();
        });
        content.findViewById(R.id.examLeaveSubmit).setOnClickListener(v -> {
            dialog.dismiss();
            keepCheckpointOnFinish = false;
            result(true);
        });
        content.findViewById(R.id.examLeaveResume).setOnClickListener(v -> dialog.dismiss());
        stylePopupDialog(dialog);
        dialog.show();
    }

    @Override protected void onResume() {
        super.onResume();
        if (studyStartedAt < 0 && !submitted) {
            studyStartedAt = SystemClock.elapsedRealtime();
        }
    }

    @Override protected void onPause() {
        flushStudyTime();
        saveCheckpoint();
        if (speaker != null) speaker.stop();
        super.onPause();
    }

    private void flushStudyTime() {
        if (studyStartedAt < 0 || submitted) {
            studyStartedAt = -1;
            return;
        }
        long elapsed = SystemClock.elapsedRealtime() - studyStartedAt;
        studyStartedAt = -1;
        if (questions != null && !questions.isEmpty() && elapsed > 0) {
            StudyClock.recordDuration(uid, elapsed);
        }
    }
    @Override protected void onDestroy() {
        if (timer != null) timer.cancel();
        if (speaker != null) speaker.close();
        if (catalog != null) catalog.remove();
        if (isFinishing() && !keepCheckpointOnFinish) deleteCheckpoint();
        super.onDestroy();
    }

    private static final class Question {
        int type;
        String prompt, correct, audio, instruction;
        String[] matchWords;
        ArrayList<String> options;
    }
}
