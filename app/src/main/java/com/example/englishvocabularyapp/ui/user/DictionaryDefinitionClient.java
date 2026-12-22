package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class DictionaryDefinitionClient implements AutoCloseable {
    interface Callback {
        void complete(String definition, boolean unavailable);
    }

    private final SharedPreferences cache;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Future<?> pending;
    private volatile HttpURLConnection active;
    private int generation;
    private boolean closed;

    DictionaryDefinitionClient(Context context) {
        cache = context.getApplicationContext()
                .getSharedPreferences("english_dictionary_cache", Context.MODE_PRIVATE);
    }

    void load(String word, String partOfSpeech, Callback callback) {
        cancel();
        if (closed) return;
        int requestGeneration = generation;
        String key = word.trim().toLowerCase(Locale.ROOT);
        String stored = cache.getString(key, null);
        if (stored != null) {
            try {
                callback.complete(definitions(stored, partOfSpeech), false);
                return;
            } catch (JSONException ignored) {
                cache.edit().remove(key).apply();
            }
        }
        pending = executor.submit(() -> {
            String result = "";
            boolean unavailable = false;
            try {
                String body = fetch(key);
                if (body != null) {
                    result = definitions(body, partOfSpeech);
                    cache.edit().putString(key, body).apply();
                }
            } catch (IOException | JSONException error) {
                unavailable = true;
            }
            String definition = result;
            boolean failed = unavailable;
            main.post(() -> {
                if (!closed && generation == requestGeneration) {
                    callback.complete(definition, failed);
                }
            });
        });
    }

    private String fetch(String word) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
        URL url = new URL("https://api.dictionaryapi.dev/api/v2/entries/en/"
                + URLEncoder.encode(word, StandardCharsets.UTF_8.name()).replace("+", "%20"));
        HttpURLConnection request = (HttpURLConnection) url.openConnection();
        active = request;
        try {
            request.setConnectTimeout(6000);
            request.setReadTimeout(6000);
            request.setRequestProperty("Accept", "application/json");
            request.setRequestProperty("User-Agent", "EnglishVocabularyApp/1.0");
            int status = request.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null;
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + status);
            try (InputStream input = request.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int size;
                while ((size = input.read(buffer)) != -1) {
                    if (Thread.currentThread().isInterrupted() || output.size() + size > 262144) {
                        throw new IOException("Response cancelled or too large");
                    }
                    output.write(buffer, 0, size);
                }
                return new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            request.disconnect();
            if (active == request) active = null;
        }
    }

    private static String definitions(String body, String partOfSpeech) throws JSONException {
        JSONArray entries = new JSONArray(body);
        Set<String> preferred = new LinkedHashSet<>();
        Set<String> fallback = new LinkedHashSet<>();
        String expected = normalizedPart(partOfSpeech);
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) continue;
            JSONArray meanings = entry.optJSONArray("meanings");
            if (meanings == null) continue;
            for (int j = 0; j < meanings.length(); j++) {
                JSONObject meaning = meanings.optJSONObject(j);
                if (meaning == null) continue;
                String part = meaning.optString("partOfSpeech");
                JSONArray senses = meaning.optJSONArray("definitions");
                if (senses == null) continue;
                for (int k = 0; k < senses.length(); k++) {
                    JSONObject sense = senses.optJSONObject(k);
                    if (sense == null) continue;
                    String definition = sense.optString("definition").trim();
                    if (definition.isEmpty()) continue;
                    String text = (part.isEmpty() ? "" : "(" + part + ") ") + definition;
                    fallback.add(text);
                    if (!expected.isEmpty() && expected.equals(normalizedPart(part))) {
                        preferred.add(text);
                    }
                }
            }
        }
        StringBuilder text = new StringBuilder();
        int count = 0;
        for (String definition : preferred.isEmpty() ? fallback : preferred) {
            if (count++ == 3) break;
            if (text.length() > 0) text.append("\n\n");
            text.append(definition);
        }
        return text.toString();
    }

    private static String normalizedPart(String part) {
        String value = part.trim().toLowerCase(Locale.ROOT).replace(".", "");
        switch (value) {
            case "n": return "noun";
            case "v": return "verb";
            case "adj": return "adjective";
            case "adv": return "adverb";
            case "prep": return "preposition";
            case "pron": return "pronoun";
            case "conj": return "conjunction";
            case "interj": return "interjection";
            default: return value;
        }
    }

    void cancel() {
        generation++;
        if (pending != null) {
            pending.cancel(true);
            pending = null;
        }
        HttpURLConnection request = active;
        if (request != null) request.disconnect();
    }

    @Override
    public void close() {
        closed = true;
        cancel();
        executor.shutdownNow();
    }
}
