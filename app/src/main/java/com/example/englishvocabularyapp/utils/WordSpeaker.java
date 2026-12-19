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

/**
 * Bộ phát âm tiếng Anh DÙNG CHUNG cho toàn ứng dụng (Chi tiết từ, Flashcard, Luyện tập...).
 *
 * Cách dùng không đổi: {@code new WordSpeaker(context)}, gọi {@link #speak(String, boolean)}
 * (slow = true để đọc chậm) rồi {@link #close()} khi màn hình bị hủy.
 *
 * Điểm khác so với trước: mọi đối tượng WordSpeaker cùng chia sẻ MỘT engine TextToSpeech.
 * Nhờ vậy chuyển giữa các màn hình không phải khởi tạo lại giọng đọc (lần bấm loa đầu tiên
 * không còn bị trễ). Khi không còn màn hình nào dùng, engine được giữ thêm
 * {@link #IDLE_SHUTDOWN_MS} rồi mới giải phóng để tiết kiệm bộ nhớ.
 *
 * Tất cả phương thức phải được gọi trên luồng chính (main thread).
 */
public final class WordSpeaker implements AutoCloseable {
    public static final float RATE_NORMAL = 1.0f;
    public static final float RATE_SLOW = 0.65f;

    private static final String TAG = "WordSpeaker";
    private static final String UTTERANCE_ID = "vocabulary-word";
    private static final long IDLE_SHUTDOWN_MS = 60_000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable IDLE_SHUTDOWN = WordSpeaker::shutdownIfIdle;

    // Trạng thái dùng chung của engine.
    private static Context appContext;
    private static TextToSpeech engine;
    private static boolean ready;
    private static boolean unavailable;
    private static int handles;
    private static int generation;
    private static String pendingText;
    private static boolean pendingSlow;

    private boolean closed;

    public WordSpeaker(Context context) {
        appContext = context.getApplicationContext();
        handles++;
        MAIN.removeCallbacks(IDLE_SHUTDOWN);
        // Lần trước thiếu giọng đọc: thử khởi tạo lại (người dùng có thể vừa cài giọng).
        if (engine != null && unavailable && handles == 1) {
            discardEngine();
        }
        ensureEngine();
    }

    public void speak(String text, boolean slow) {
        if (closed || text == null || text.trim().isEmpty()) {
            return;
        }
        MAIN.removeCallbacks(IDLE_SHUTDOWN);
        ensureEngine();
        play(text, slow);
    }

    /** Dừng câu đang đọc (nếu có). */
    public void stop() {
        if (!closed && engine != null) {
            engine.stop();
        }
        pendingText = null;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (handles > 0) {
            handles--;
        }
        if (handles == 0) {
            if (engine != null) {
                engine.stop();
            }
            pendingText = null;
            MAIN.removeCallbacks(IDLE_SHUTDOWN);
            MAIN.postDelayed(IDLE_SHUTDOWN, IDLE_SHUTDOWN_MS);
        }
    }

    private static void ensureEngine() {
        if (engine != null || appContext == null) {
            return;
        }
        final int token = ++generation;
        ready = false;
        unavailable = false;
        engine = new TextToSpeech(appContext, status -> MAIN.post(() -> initialize(token, status)));
    }

    private static void initialize(int token, int status) {
        // Bỏ qua callback của engine cũ đã bị giải phóng.
        if (token != generation || engine == null) {
            return;
        }
        ready = false;
        if (status == TextToSpeech.SUCCESS) {
            int audioStatus = engine.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            if (audioStatus == TextToSpeech.ERROR) {
                Log.w(TAG, "Could not set speech audio attributes");
            }
            for (Locale locale : new Locale[]{Locale.US, Locale.UK, Locale.ENGLISH}) {
                if (engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
                        && engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE) {
                    ready = true;
                    break;
                }
            }
        } else {
            Log.e(TAG, "Text-to-speech initialization failed: " + status);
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
                Log.e(TAG, "Speech synthesis failed");
                showUnavailable();
            }
        });
        if (!ready) {
            Log.w(TAG, "No supported English text-to-speech voice is installed");
        }
        if (pendingText != null) {
            String text = pendingText;
            boolean slow = pendingSlow;
            pendingText = null;
            play(text, slow);
        }
    }

    private static void play(String text, boolean slow) {
        if (engine == null || unavailable) {
            showUnavailable();
        } else if (!ready) {
            // Engine đang khởi tạo: nhớ câu cuối cùng và đọc ngay khi sẵn sàng.
            pendingText = text;
            pendingSlow = slow;
        } else {
            if (engine.setSpeechRate(slow ? RATE_SLOW : RATE_NORMAL) == TextToSpeech.ERROR) {
                showUnavailable();
                return;
            }
            int result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID);
            if (result != TextToSpeech.SUCCESS) {
                Log.e(TAG, "Text-to-speech rejected the utterance: " + result);
                showUnavailable();
            }
        }
    }

    private static void shutdownIfIdle() {
        if (handles == 0) {
            discardEngine();
        }
    }

    private static void discardEngine() {
        generation++;
        if (engine != null) {
            engine.stop();
            engine.shutdown();
        }
        engine = null;
        ready = false;
        unavailable = false;
        pendingText = null;
    }

    private static void showUnavailable() {
        MAIN.post(() -> {
            if (appContext != null) {
                Toast.makeText(appContext, R.string.speech_unavailable, Toast.LENGTH_LONG).show();
            }
        });
    }
}
