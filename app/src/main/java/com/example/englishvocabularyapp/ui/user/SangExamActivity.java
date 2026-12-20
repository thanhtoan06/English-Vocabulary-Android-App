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
    private TextView timePreview;
    private TextView availableText;
    private TextView modeSummary;
    private EditText count;
    private EditText customTimeInput;
    private LinearLayout customTimeWrap;
    private int timeMode = TIME_AUTO;
    private Chip[] modeChips;
    private com.google.android.material.button.MaterialButton selectAllModesBtn;
    private boolean practiceExam;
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
        }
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
        if (modeChips == null) return;
        int checkedCount = 0;
        for (Chip chip : modeChips) if (chip.isChecked()) checkedCount++;
        if (modeSummary != null) {
            modeSummary.setText(checkedCount == 0
                    ? "Chưa chọn dạng câu hỏi nào"
                    : "Đã chọn " + checkedCount + "/" + modeChips.length
                    + " dạng · Trộn ngẫu nhiên trong bài kiểm tra");
        }
        if (selectAllModesBtn != null) {
            selectAllModesBtn.setText(checkedCount == modeChips.length ? "Bỏ chọn tất cả" : "Chọn tất cả");
        }
    }

    private void setup(Bundle state) {
        screen(examTitle());

        // 1. Nguồn từ kiểm tra (cho chọn bộ từ hoặc bốc ngẫu nhiên)
        LinearLayout source = section("Nguồn từ kiểm tra", R.color.primary_light, R.drawable.art_book);
        ChipGroup choices = new ChipGroup(this);
        choices.setSingleSelection(true);
        choices.setSelectionRequired(true);
        Chip manual = choiceChip("Chọn bộ từ hoặc từ");
        Chip random = choiceChip("Bốc ngẫu nhiên");
        choices.addView(manual);
        choices.addView(random);
        choices.check(customWords ? manual.getId() : random.getId());
        source.addView(choices);
        text(source, "Chọn chủ đề, bộ từ cá nhân hoặc bốc từ ngẫu nhiên trong toàn bộ kho.");
        availableText = badge(source, "", R.drawable.bg_pill_primary, R.color.primary_dark);
        wordPicker = new LinearLayout(this);
        wordPicker.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pickerParams = new LinearLayout.LayoutParams(-1, -2);
        pickerParams.topMargin = dp(10);
        source.addView(wordPicker, pickerParams);
        wordPicker.setVisibility(customWords ? View.VISIBLE : View.GONE);
        button(wordPicker, "Chọn từ kiểm tra", true, this::pickWords);
        choices.setOnCheckedStateChangeListener((group, checked) -> {
            customWords = checked.contains(manual.getId());
            wordPicker.setVisibility(customWords ? View.VISIBLE : View.GONE);
            textAvailable();
        });

        // 2. Số câu & Thời gian làm bài
        LinearLayout configuration = section("Số câu & Thời gian", R.color.secondary_light, R.drawable.art_target);
        ChipGroup sizes = new ChipGroup(this);
        sizes.setSingleSelection(true);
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
        configuration.addView(sizes);
        count = field(configuration, "Số câu hỏi");
        count.setInputType(InputType.TYPE_CLASS_NUMBER);
        String defaultCount = selectedIds.isEmpty() ? "10"
                : String.valueOf(Math.min(selectedIds.size(), VocabularyCsv.MAX_ROWS));
        count.setText(state == null ? defaultCount : state.getString("question_count", defaultCount));
        Chip currentPreset = presets.get(questionCount());
        if (currentPreset != null) sizes.check(currentPreset.getId());

        TextView timeLabel = text(configuration, "Thời gian làm bài");
        timeLabel.setTextColor(getColor(R.color.text_primary));
        timeLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        timeLabel.setPadding(0, dp(14), 0, dp(6));

        ChipGroup timeChips = new ChipGroup(this);
        timeChips.setSingleSelection(true);
        timeChips.setSelectionRequired(true);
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
        configuration.addView(timeChips);

        customTimeWrap = new LinearLayout(this);
        customTimeWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams customWrapParams = new LinearLayout.LayoutParams(-1, -2);
        customWrapParams.topMargin = dp(8);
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

        timePreview = badge(configuration, "", R.drawable.bg_mint, R.color.secondary);
        LinearLayout.LayoutParams timeSpacing = (LinearLayout.LayoutParams) timePreview.getLayoutParams();
        timeSpacing.topMargin = dp(12);
        text(configuration, "Tự động: 10 câu / 5 phút · 20 câu / 10 phút · 40 câu / 30 phút");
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

        // 3. Dạng câu hỏi (chọn từng dạng, kết hợp nhiều dạng hoặc chọn tất cả)
        LinearLayout questionTypes = section("Dạng câu hỏi", R.color.peach);
        LinearLayout modeHeaderRow = new LinearLayout(this);
        modeHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        modeHeaderRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        modeSummary = new TextView(this);
        modeSummary.setTextSize(14);
        modeSummary.setTextColor(getColor(R.color.text_secondary));
        modeHeaderRow.addView(modeSummary, new LinearLayout.LayoutParams(0, -2, 1));
        selectAllModesBtn = new com.google.android.material.button.MaterialButton(
                this, null, android.R.attr.borderlessButtonStyle);
        selectAllModesBtn.setTextSize(13);
        selectAllModesBtn.setAllCaps(false);
        selectAllModesBtn.setTextColor(getColor(R.color.primary));
        selectAllModesBtn.setMinHeight(dp(40));
        selectAllModesBtn.setInsetTop(0);
        selectAllModesBtn.setInsetBottom(0);
        modeHeaderRow.addView(selectAllModesBtn, new LinearLayout.LayoutParams(-2, -2));
        questionTypes.addView(modeHeaderRow, new LinearLayout.LayoutParams(-1, -2));

        ChipGroup modeGroup = new ChipGroup(this);
        modeGroup.setSingleSelection(false);
        modeGroup.setChipSpacingHorizontal(dp(8));
        modeGroup.setChipSpacingVertical(dp(4));
        modeChips = new Chip[MODE_NAMES.length];
        boolean[] checks = state == null ? null : state.getBooleanArray("question_types");
        for (int i = 0; i < modeChips.length; i++) {
            Chip chip = choiceChip(modeName(i));
            chip.setChecked(checks == null || i >= checks.length || checks[i]);
            chip.setOnCheckedChangeListener((buttonView, isChecked) -> updateModeSummary());
            modeChips[i] = chip;
            modeGroup.addView(chip);
        }
        LinearLayout.LayoutParams modeGroupParams = new LinearLayout.LayoutParams(-1, -2);
        modeGroupParams.topMargin = dp(8);
        questionTypes.addView(modeGroup, modeGroupParams);
        selectAllModesBtn.setOnClickListener(v -> {
            boolean allChecked = true;
            for (Chip chip : modeChips) if (!chip.isChecked()) { allChecked = false; break; }
            for (Chip chip : modeChips) chip.setChecked(!allChecked);
            updateModeSummary();
        });
        updateModeSummary();

        primary("Bắt đầu kiểm tra", () -> {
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
            for (int i = 0; i < modeChips.length; i++) if (modeChips[i].isChecked()) types.add(i);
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
        chip.setCheckable(true);
        chip.setEnsureMinTouchTargetSize(true);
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

    private void question() {
        screen(examTitle());
        LinearLayout progress = section(getString(R.string.sang_exam_progress_title),
                R.color.secondary_light);
        LinearLayout progressRow = new LinearLayout(this);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView position = new TextView(this);
        position.setText(getString(R.string.sang_exam_question_position, index + 1, questions.size()));
        position.setTextColor(getColor(R.color.text_primary));
        position.setTextSize(16);
        position.setTypeface(null, android.graphics.Typeface.BOLD);
        progressRow.addView(position, new LinearLayout.LayoutParams(0, -2, 1));
        time = badge(progressRow, "", R.drawable.bg_mint, R.color.secondary);
        progress.addView(progressRow, new LinearLayout.LayoutParams(-1, -2));
        updateTimer();
        LinearProgressIndicator indicator = new LinearProgressIndicator(this);
        indicator.setIndicatorColor(getColor(R.color.primary));
        indicator.setTrackColor(getColor(R.color.primary_light));
        indicator.setTrackCornerRadius(dp(3));
        indicator.setMax(questions.size());
        indicator.setProgress(index + 1);
        LinearLayout.LayoutParams indicatorParams = new LinearLayout.LayoutParams(-1, dp(8));
        indicatorParams.topMargin = dp(12);
        progress.addView(indicator, indicatorParams);

        Question q = questions.get(index);
        final int current = index;
        LinearLayout questionCard = section(getString(R.string.sang_exam_question_title),
                R.color.primary_light);
        badge(questionCard, modeName(q.type), R.drawable.bg_tint, R.color.primary_dark);
        text(questionCard, instruction(q));
        if (q.type != 3 && q.type != 4) title(questionCard, q.prompt);
        if (q.audio != null) {
            button(questionCard, getString(R.string.sang_exam_play_audio), false,
                    () -> speaker.speak(q.audio, false));
        }

        LinearLayout answerCard = section(getString(R.string.sang_exam_answer_title), R.color.surface);
        if (q.type == 2) {
            EditText input = field(answerCard, getString(R.string.practice_answer_hint));
            input.setText(answers[current]);
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    answers[current] = s.toString();
                }
                @Override public void afterTextChanged(Editable value) {}
            });
        } else if (q.type == 4) {
            renderMatchAnswers(answerCard, q, current);
        } else {
            renderChoiceAnswers(answerCard, q, current);
        }

        LinearLayout navigation = section(getString(R.string.sang_exam_navigation_title),
                R.color.primary_light);
        LinearLayout navigationRow = new LinearLayout(this);
        navigationRow.setOrientation(LinearLayout.HORIZONTAL);
        if (index > 0) {
            addNavigationButton(navigationRow, getString(R.string.sang_exam_previous_question),
                    () -> move(index - 1));
        }
        if (index + 1 < questions.size()) {
            addNavigationButton(navigationRow, getString(R.string.sang_exam_next_question),
                    () -> move(index + 1));
        }
        navigation.addView(navigationRow, new LinearLayout.LayoutParams(-1, -2));
        button(navigation, getString(R.string.sang_exam_question_list), false, () -> {
            String[] rows = new String[answers.length];
            for (int i = 0; i < rows.length; i++) {
                rows[i] = getString(R.string.sang_exam_question_position, i + 1, rows.length)
                        + (answered(i) ? " · Đã làm" : " · Chưa làm");
            }
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.sang_exam_question_list)
                    .setItems(rows, (dialog, selected) -> move(selected))
                    .show();
        });
        primary(getString(R.string.sang_exam_submit), () -> new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.sang_exam_submit_confirm)
                .setNegativeButton(R.string.sang_exam_continue, null)
                .setPositiveButton(R.string.sang_exam_submit, (dialog, which) -> result(true))
                .show());
    }

    private void renderChoiceAnswers(LinearLayout parent, Question question, int current) {
        for (String label : question.options) {
            MaterialButton option = (MaterialButton) getLayoutInflater()
                    .inflate(R.layout.item_sang_button, parent, false);
            option.setText(label);
            option.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            option.setMinHeight(dp(60));
            styleAnswerOption(option, label.equals(answers[current]));
            option.setOnClickListener(view -> {
                answers[current] = label;
                for (int i = 0; i < parent.getChildCount(); i++) {
                    View child = parent.getChildAt(i);
                    if (child instanceof MaterialButton) {
                        MaterialButton choice = (MaterialButton) child;
                        styleAnswerOption(choice, label.equals(choice.getText().toString()));
                    }
                }
            });
            parent.addView(option, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void styleAnswerOption(MaterialButton button, boolean selected) {
        button.setBackgroundTintList(ColorStateList.valueOf(getColor(
                selected ? R.color.primary_light : R.color.surface)));
        button.setStrokeColor(ColorStateList.valueOf(getColor(
                selected ? R.color.primary : R.color.border)));
        button.setStrokeWidth(dp(selected ? 2 : 1));
        button.setTextColor(getColor(selected ? R.color.primary_dark : R.color.text_primary));
    }

    private void renderMatchAnswers(LinearLayout parent, Question question, int current) {
        String[] selected = matchSelections(answers[current]);
        text(parent, getString(R.string.sang_exam_meaning_unique));
        for (int i = 0; i < question.matchWords.length; i++) {
            final int wordIndex = i;
            MaterialCardView card = new MaterialCardView(this);
            card.setCardBackgroundColor(getColor(R.color.surface));
            card.setStrokeColor(getColor(R.color.border));
            card.setStrokeWidth(dp(1));
            card.setRadius(dp(18));
            card.setCardElevation(0f);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.bottomMargin = dp(10);
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(14), dp(12), dp(14), dp(8));
            TextView word = new TextView(this);
            word.setText(question.matchWords[i]);
            word.setTextColor(getColor(R.color.primary_dark));
            word.setTextSize(19);
            word.setTypeface(null, android.graphics.Typeface.BOLD);
            content.addView(word, new LinearLayout.LayoutParams(-1, -2));
            MaterialButton meaning = (MaterialButton) getLayoutInflater()
                    .inflate(R.layout.item_sang_button, content, false);
            meaning.setText(selected[i].isEmpty()
                    ? getString(R.string.sang_exam_choose_meaning) : selected[i]);
            meaning.setOnClickListener(view -> chooseMatchMeaning(question, current, wordIndex));
            content.addView(meaning, new LinearLayout.LayoutParams(-1, -2));
            card.addView(content);
            parent.addView(card, cardParams);
        }
    }

    private void chooseMatchMeaning(Question question, int current, int wordIndex) {
        String[] selected = matchSelections(answers[current]);
        String[] choices = new String[question.options.size() + 1];
        choices[0] = getString(R.string.sang_exam_clear_meaning);
        for (int i = 0; i < question.options.size(); i++) choices[i + 1] = question.options.get(i);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.sang_exam_meaning_for, question.matchWords[wordIndex]))
                .setItems(choices, (dialog, choice) -> {
                    String meaning = choice == 0 ? "" : choices[choice];
                    int otherIndex = 1 - wordIndex;
                    if (!meaning.isEmpty() && meaning.equals(selected[otherIndex])) {
                        message(getString(R.string.sang_exam_meaning_unique));
                        return;
                    }
                    selected[wordIndex] = meaning;
                    answers[current] = selected[0].isEmpty() && selected[1].isEmpty()
                            ? null : selected[0] + "\n" + selected[1];
                    question();
                })
                .show();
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
    private void move(int next) { if (!submitted) { speaker.stop(); index = next; question(); } }
    private void startTimer() {
        if (deadline == 0) return;
        timer = new CountDownTimer(Math.max(1, deadline - System.currentTimeMillis()), 250) {
            public void onTick(long left) { updateTimer(); }
            public void onFinish() { result(true); }
        }.start();
    }
    private void updateTimer() {
        if (deadline == 0) {
            time.setText(R.string.sang_exam_time_unlimited);
            return;
        }
        long seconds = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        time.setText(getString(R.string.sang_exam_time_remaining, seconds / 60, seconds % 60));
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
        boolean celebrate = SangExamPolicy.celebrates(correct, answers.length);
        String score = correct + "/" + answers.length + " câu đúng · " + percent + "%";
        if (save && uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            try {
                long time = System.currentTimeMillis();
                JSONArray totals = new JSONArray(), right = new JSONArray();
                for (int i = 0; i < MODE_NAMES.length; i++) {
                    totals.put(modeTotal[i]);
                    right.put(modeRight[i]);
                }
                JSONObject record = new JSONObject()
                        .put("time", time)
                        .put("score", score)
                        .put("percent", percent)
                        .put("mode", examTitle())
                        .put("rows", rows)
                        .put("totals", totals)
                        .put("right", right);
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
        LinearLayout summary = section(celebrate ? "Chúc mừng, bạn làm rất tốt!"
                        : getString(R.string.sang_exam_result_completed),
                celebrate ? R.color.secondary_light : R.color.primary_light);
        title(summary, score);
        text(summary, getString(R.string.sang_review_breakdown, correct, answers.length - correct - skipped, skipped));
        SangExamReview.render(this, rows);
        button(getString(R.string.sang_exam_open_history),
                () -> open(SangExamHistoryActivity.class));
        primary(getString(R.string.sang_exam_retry), () -> {
            startActivity(practiceExam ? practiceIntent(this) : intent(this, false));
            finish();
        });
        if (celebrate && save) SangCelebration.play(findViewById(android.R.id.content));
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
                if (customTimeInput != null) {
                    state.putString("custom_minutes", customTimeInput.getText().toString());
                }
                state.putStringArrayList("selected_exam_ids", new ArrayList<>(selectedIds));
                if (modeChips != null) {
                    boolean[] checks = new boolean[modeChips.length];
                    for (int i = 0; i < modeChips.length; i++) checks[i] = modeChips[i].isChecked();
                    state.putBooleanArray("question_types", checks);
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
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sang_exam_leave_title)
                .setMessage(R.string.sang_exam_not_submitted)
                .setNegativeButton(R.string.sang_exam_resume, null)
                .setPositiveButton(R.string.sang_exam_leave, (dialog, which) -> {
                    navigate.run();
                    if (!isFinishing()) finish();
                }).show();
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
        if (isFinishing()) deleteCheckpoint();
        super.onDestroy();
    }

    private static final class Question {
        int type;
        String prompt, correct, audio, instruction;
        String[] matchWords;
        ArrayList<String> options;
    }
}
