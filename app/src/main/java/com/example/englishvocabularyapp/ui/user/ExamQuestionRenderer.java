package com.example.englishvocabularyapp.ui.user;

import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.button.MaterialButton;
import java.util.List;

final class ExamQuestionRenderer {
    private final VocabularyExamActivity activity;

    ExamQuestionRenderer(VocabularyExamActivity activity) {
        this.activity = activity;
    }

    void render(List<ExamQuestion> questions, String[] answers, int index, int done, WordSpeaker speaker) {
        bindProgress(index, done, questions.size());
        bindQuestion(questions.get(index), index, answers, speaker);
        bindNavigation(index, done, questions.size());
    }

    private void bindProgress(int index, int done, int total) {
        TextView position = activity.body.findViewById(R.id.examPosition);
        position.setText(activity.getString(R.string.exam_question_position, index + 1, total));
        TextView answered = activity.body.findViewById(R.id.answeredCount);
        answered.setText(activity.getString(R.string.exam_answered_count, done, total));
        activity.bindTimer(activity.body.findViewById(R.id.examTimer));

        LinearProgressIndicator indicator = activity.body.findViewById(R.id.examProgress);
        indicator.setTrackCornerRadius(activity.dp(4));
        indicator.setTrackThickness(activity.dp(6));
        indicator.setMax(total);
        indicator.setProgress(index + 1);
    }

    private void bindQuestion(ExamQuestion question, int current, String[] answers, WordSpeaker speaker) {
        int accent = ExamModeStyle.accent(question.type);
        int background = ExamModeStyle.background(question.type);
        activity.body.findViewById(R.id.questionModeBadge)
                .setBackground(activity.roundedRect(background, 0, 10));
        ImageView icon = activity.body.findViewById(R.id.questionModeIcon);
        icon.setImageResource(ExamModeStyle.icon(question.type));
        icon.setImageTintList(ColorStateList.valueOf(accent));
        TextView mode = activity.body.findViewById(R.id.questionMode);
        mode.setText(ExamModeStyle.name(question.type));
        mode.setTextColor(accent);
        TextView instruction = activity.body.findViewById(R.id.questionInstruction);
        instruction.setText(activity.instruction(question));

        if (question.type == 3 && question.audio != null) {
            showPrompt(R.id.audioPrompt);
            activity.body.findViewById(R.id.playAudio)
                    .setOnClickListener(view -> speaker.speak(question.audio, false));
        } else if (question.type == 2) {
            showPrompt(R.id.fillPrompt);
            String[] parts = question.prompt.split("\n", 2);
            TextView meaning = activity.body.findViewById(R.id.fillMeaning);
            meaning.setText(parts[0]);
            TextView sentence = activity.body.findViewById(R.id.fillSentence);
            if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                sentence.setText(parts[1]);
            } else {
                sentence.setVisibility(View.GONE);
            }
        } else if (question.type != 4) {
            showPrompt(R.id.wordPrompt);
            TextView word = activity.body.findViewById(R.id.questionWord);
            word.setText(question.prompt);
        }

        LinearLayout answerArea = activity.body.findViewById(R.id.answerArea);
        if (question.type == 2) {
            answerArea.removeView(answerArea.findViewById(R.id.answerPreview));
            answerArea.findViewById(R.id.fillAnswerBox).setVisibility(View.VISIBLE);
            android.widget.EditText input = answerArea.findViewById(R.id.fillAnswer);
            input.setText(answers[current]);
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    answers[current] = s.toString();
                }
                @Override public void afterTextChanged(Editable value) {}
            });
        } else {
            ExamAnswerRenderer renderer = new ExamAnswerRenderer(activity);
            if (question.type == 4) {
                renderer.renderMatchAnswers(answerArea, question, current, answers);
            } else {
                answerArea.removeAllViews();
                renderer.renderChoiceAnswers(answerArea, question, current, answers);
            }
        }
    }

    private void showPrompt(int id) {
        View prompt = activity.body.findViewById(id);
        prompt.setBackground(activity.roundedRect(0xFFF6F8FC, 0xFFE2E8F4, 16));
        prompt.setVisibility(View.VISIBLE);
    }

    private void bindNavigation(int index, int done, int total) {
        bindStep(R.id.previousQuestion, index > 0, -1);
        bindStep(R.id.nextQuestion, index + 1 < total, 1);
        MaterialButton list = activity.body.findViewById(R.id.questionList);
        list.setText(activity.getString(R.string.exam_question_list_count,
                activity.getString(R.string.exam_question_list), done, total));
        list.setOnClickListener(view -> activity.showQuestionList());
        MaterialButton submit = activity.body.findViewById(R.id.submitExam);
        submit.setBackgroundTintList(ColorStateList.valueOf(done == total ? 0xFF087960 : 0xFF3453C6));
        submit.setOnClickListener(view -> activity.showSubmitDialog());
    }

    private void bindStep(int id, boolean enabled, int offset) {
        MaterialButton button = activity.body.findViewById(id);
        button.setTextColor(enabled ? 0xFF191D39 : 0xFF9AA3B5);
        button.setBackgroundTintList(ColorStateList.valueOf(enabled ? 0xFFFFFFFF : 0xFFF4F6FA));
        button.setEnabled(enabled);
        if (enabled) button.setOnClickListener(view -> activity.moveBy(offset));
    }
}
