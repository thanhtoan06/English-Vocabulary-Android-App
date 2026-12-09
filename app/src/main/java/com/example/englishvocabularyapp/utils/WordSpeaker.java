package com.example.englishvocabularyapp.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import java.util.Locale;

/** Reusable English pronunciation for screens that own an Activity lifecycle. */
public final class WordSpeaker implements AutoCloseable {
    private final Context context;
    private TextToSpeech engine;
    private boolean ready;
    private boolean unavailable;
    private String pendingText;
    private boolean pendingSlow;

    public WordSpeaker(Context context) {
        this.context = context.getApplicationContext();
        engine = new TextToSpeech(this.context, status ->
                new Handler(Looper.getMainLooper()).post(() -> initialize(status)));
    }

    private void initialize(int status) {
        if (engine == null) {
            return;
        }
        ready = status == TextToSpeech.SUCCESS
                && engine.setLanguage(Locale.US) >= TextToSpeech.LANG_AVAILABLE;
        unavailable = !ready;
        if (pendingText != null) {
            String text = pendingText;
            pendingText = null;
            speak(text, pendingSlow);
        }
    }

    public void speak(String text, boolean slow) {
        if (engine == null || unavailable) {
            showUnavailable();
        } else if (!ready) {
            pendingText = text;
            pendingSlow = slow;
        } else {
            engine.setSpeechRate(slow ? 0.65f : 1.0f);
            int result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vocabulary-word");
            if (result == TextToSpeech.ERROR) {
                showUnavailable();
            }
        }
    }

    private void showUnavailable() {
        Toast.makeText(context, "Thiết bị chưa có giọng đọc tiếng Anh.", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void close() {
        if (engine != null) {
            engine.stop();
            engine.shutdown();
            engine = null;
            pendingText = null;
        }
    }
}
