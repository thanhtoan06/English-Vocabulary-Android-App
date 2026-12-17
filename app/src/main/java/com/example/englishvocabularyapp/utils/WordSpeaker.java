package com.example.englishvocabularyapp.utils;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import android.widget.Toast;

import com.example.englishvocabularyapp.R;

import java.util.Locale;

/** Reusable English pronunciation for screens that own an Activity lifecycle. */
public final class WordSpeaker implements AutoCloseable {
    private static final String UTTERANCE_ID = "vocabulary-word";
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech engine;
    private boolean ready;
    private boolean unavailable;
    private String pendingText;
    private boolean pendingSlow;

    public WordSpeaker(Context context) {
        this.context = context.getApplicationContext();
        engine = new TextToSpeech(this.context, status ->
                main.post(() -> initialize(status)));
    }

    private void initialize(int status) {
        if (engine == null) {
            return;
        }
        ready = false;
        if (status == TextToSpeech.SUCCESS) {
            int audioStatus = engine.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            if (audioStatus == TextToSpeech.ERROR) {
                Log.w("WordSpeaker", "Could not set speech audio attributes");
            }
            for (Locale locale : new Locale[]{Locale.US, Locale.UK, Locale.ENGLISH}) {
                if (engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
                        && engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE) {
                    ready = true;
                    break;
                }
            }
        } else {
            Log.e("WordSpeaker", "Text-to-speech initialization failed: " + status);
        }
        unavailable = !ready;
        engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
            }

            @Override
            public void onDone(String utteranceId) {
            }

            @Override
            public void onError(String utteranceId) {
                Log.e("WordSpeaker", "Speech synthesis failed");
                showUnavailable();
            }
        });
        if (!ready) {
            Log.w("WordSpeaker", "No supported English text-to-speech voice is installed");
        }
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
            int result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID);
            if (result != TextToSpeech.SUCCESS) {
                Log.e("WordSpeaker", "Text-to-speech rejected the utterance: " + result);
                showUnavailable();
            }
        }
    }

    private void showUnavailable() {
        main.post(() -> Toast.makeText(context, R.string.speech_unavailable,
                Toast.LENGTH_LONG).show());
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
