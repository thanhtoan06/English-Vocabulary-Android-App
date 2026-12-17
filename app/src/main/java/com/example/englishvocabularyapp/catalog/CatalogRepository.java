package com.example.englishvocabularyapp.catalog;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Transaction;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public final class CatalogRepository {
    private static final Executor IO = Executors.newSingleThreadExecutor();
    private static volatile Snapshot cached;
    private final Context app;
    private final FirebaseManager firebase = FirebaseManager.getInstance();
    private final DocumentReference meta = firebase.getFirestore().collection("catalog_meta").document("current");

    public CatalogRepository(Context context) {
        app = context.getApplicationContext();
    }

    public static final class Snapshot {
        public final LearningCatalog catalog;
        private final long revision;
        private final boolean seed;

        private Snapshot(LearningCatalog catalog, long revision, boolean seed) {
            this.catalog = catalog;
            this.revision = revision;
            this.seed = seed;
        }
    }

    public static LearningCatalog current() {
        Snapshot snapshot = cached;
        return snapshot == null ? null : snapshot.catalog;
    }

    private static synchronized Snapshot publish(Snapshot snapshot) {
        if (cached == null || snapshot.revision >= cached.revision) {
            cached = snapshot;
        }
        return cached;
    }

    public static com.google.firebase.firestore.ListenerRegistration watch(Activity activity, Runnable onChange) {
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) return () -> {};
        CatalogRepository repository = new CatalogRepository(activity);
        Snapshot[] displayed = {cached};
        boolean[] listening = {true};
        com.google.firebase.firestore.ListenerRegistration registration = repository.meta.addSnapshotListener(
                (state, error) -> {
                    if (!listening[0]) return;
                    if (error != null) {
                        Log.w("CatalogRepository", "Could not observe vocabulary catalog", error);
                        showLoadError(activity);
                        return;
                    }
                    if (state == null) return;
                    Object version = state.get("revision");
                    if (displayed[0] != null && Long.valueOf(displayed[0].revision).equals(version)) return;
                    repository.load(false).addOnCompleteListener(activity, task -> {
                        if (!listening[0] || activity.isFinishing()
                                || !uid.equals(repository.firebase.getCurrentUid())) return;
                        if (!task.isSuccessful()) {
                            Log.w("CatalogRepository", "Could not load vocabulary catalog",
                                    task.getException());
                            showLoadError(activity);
                            return;
                        }
                        Snapshot result = task.getResult();
                        if (result == displayed[0]) return;
                        displayed[0] = result;
                        onChange.run();
                    });
                });
        return () -> {
            listening[0] = false;
            registration.remove();
        };
    }

    private static void showLoadError(Activity activity) {
        if (!activity.isFinishing()) {
            Toast.makeText(activity, R.string.catalog_load_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static void requireAdmin(DocumentSnapshot user) throws FirebaseFirestoreException {
        if (!Constants.ROLE_ADMIN.equals(user.get(Constants.FIELD_ROLE))
                || !Boolean.FALSE.equals(user.get(Constants.FIELD_LOCKED))) {
            throw new FirebaseFirestoreException("Tài khoản không có quyền quản trị.",
                    FirebaseFirestoreException.Code.PERMISSION_DENIED);
        }
    }

    private static long revision(DocumentSnapshot state) {
        if (!state.exists()) {
            return 0;
        }
        Object value = state.get("revision");
        if (!(value instanceof Long) || (Long) value < 1) {
            throw new IllegalArgumentException("Phiên bản kho từ không hợp lệ.");
        }
        return (Long) value;
    }

    public Task<Snapshot> load(boolean admin) {
        String uid = firebase.getCurrentUid();
        return Tasks.forResult(null).continueWithTask(IO, ignored -> {
            if (uid == null) {
                throw new SecurityException();
            }
            Source source = admin ? Source.SERVER : Source.DEFAULT;
            try {
                if (admin) {
                    requireAdmin(Tasks.await(firebase.getUsersRef().document(uid).get(source)));
                }
                DocumentSnapshot state = Tasks.await(meta.get(source));
                long version = revision(state);
                Snapshot last = cached;
                if (!admin && last != null && last.revision == version) {
                    return Tasks.forResult(last);
                }
                Task<QuerySnapshot> topics = firebase.getTopicsRef().get(source);
                Task<QuerySnapshot> words = firebase.getWordsRef().get(source);
                LearningCatalog catalog = new LearningCatalog();
                for (DocumentSnapshot doc : Tasks.await(topics)) {
                    catalog.putTopic(doc.getId(), doc.getString("name"));
                }
                for (DocumentSnapshot doc : Tasks.await(words)) {
                    catalog.putWord(doc.getId(), new Entry(doc.getString("topicId"), doc.getString("word"),
                            doc.getString("meaning"), doc.getString("ipa"), doc.getString("partOfSpeech"),
                            doc.getString("exampleEn"), doc.getString("exampleVi")));
                }
                if (version != revision(Tasks.await(meta.get(source))) || !uid.equals(firebase.getCurrentUid())) {
                    throw new IOException("Kho từ hoặc tài khoản đã thay đổi. Vui lòng tải lại.");
                }
                if (version > 0 && (!Long.valueOf(catalog.topics.size()).equals(state.get("topicCount"))
                        || !Long.valueOf(catalog.words.size()).equals(state.get("wordCount")))) {
                    throw new IOException("Chưa tải đủ kho từ. Vui lòng tải lại.");
                }
                boolean seed = admin && version == 0
                        && catalog.topics.isEmpty() && catalog.words.isEmpty();
                if (seed) {
                    try (InputStream input = app.getAssets().open("sample_topics.csv")) {
                        catalog = CatalogImport.parse(input, false, catalog, true);
                    }
                }
                Snapshot loaded = new Snapshot(catalog, version, seed);
                if (seed) {
                    return save(loaded, catalog);
                }
                return Tasks.forResult(publish(loaded));
            } catch (ExecutionException e) {
                if (e.getCause() instanceof FirebaseFirestoreException) {
                    throw (FirebaseFirestoreException) e.getCause();
                }
                throw e;
            }
        });
    }

    public Task<LearningCatalog> preview(Uri file, Snapshot base) {
        return Tasks.forResult(null).continueWith(IO, ignored -> {
            LearningCatalog next = CatalogImport.read(app.getContentResolver(), file, base.catalog);
            checkSize(base, next);
            return next;
        });
    }

    private static int changes(Map<String, ?> old, Map<String, ?> next) {
        int total = 0;
        for (String id : old.keySet()) {
            if (!next.containsKey(id)) {
                total++;
            }
        }
        for (String id : next.keySet()) {
            if (!java.util.Objects.equals(next.get(id), old.get(id))) {
                total++;
            }
        }
        return total;
    }

    private static void checkSize(Snapshot base, LearningCatalog next) {
        int count = base.seed ? next.words.size() + next.topics.size()
                : changes(base.catalog.topics, next.topics) + changes(base.catalog.words, next.words);
        if (count > 490) {
            throw new IllegalArgumentException("Quá nhiều thay đổi cho một lần lưu. Hãy chia nhỏ thao tác."
                    + (base.seed ? " Lần lưu đầu bao gồm cả kho từ có sẵn." : ""));
        }
    }

    public Task<Snapshot> save(Snapshot base, LearningCatalog next) {
        String uid = firebase.getCurrentUid();
        if (uid == null) {
            return Tasks.forException(new SecurityException());
        }
        try {
            checkSize(base, next);
        } catch (IllegalArgumentException e) {
            return Tasks.forException(e);
        }
        return firebase.getFirestore().runTransaction(transaction -> {
            requireAdmin(transaction.get(firebase.getUsersRef().document(uid)));
            if (revision(transaction.get(meta)) != base.revision) {
                throw new FirebaseFirestoreException("Kho từ đã thay đổi.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }
            writeChanges(transaction, base.seed ? new LearningCatalog() : base.catalog, next);
            Map<String, Object> state = new HashMap<>();
            state.put("revision", base.revision + 1);
            state.put("topicCount", next.topics.size());
            state.put("wordCount", next.words.size());
            transaction.set(meta, state);
            return new Snapshot(next, base.revision + 1, false);
        }).onSuccessTask(snapshot -> Tasks.forResult(publish(snapshot)));
    }

    private void writeChanges(Transaction transaction, LearningCatalog old, LearningCatalog next) {
        for (String id : old.words.keySet()) {
            if (!next.words.containsKey(id)) {
                transaction.delete(firebase.getWordsRef().document(id));
            }
        }
        for (String id : old.topics.keySet()) {
            if (!next.topics.containsKey(id)) {
                transaction.delete(firebase.getTopicsRef().document(id));
            }
        }
        next.topics.forEach((id, name) -> {
            if (!name.equals(old.topics.get(id))) {
                transaction.set(firebase.getTopicsRef().document(id), Collections.singletonMap("name", name));
            }
        });
        next.words.forEach((id, entry) -> {
            if (old.words.get(id) == entry) {
                return;
            }
            Map<String, String> fields = new HashMap<>();
            fields.put("topicId", entry.topicId);
            fields.put("word", entry.word);
            fields.put("meaning", entry.meaning);
            fields.put("ipa", entry.ipa);
            fields.put("partOfSpeech", entry.partOfSpeech);
            fields.put("exampleEn", entry.exampleEn);
            fields.put("exampleVi", entry.exampleVi);
            transaction.set(firebase.getWordsRef().document(id), fields);
        });
    }
}
