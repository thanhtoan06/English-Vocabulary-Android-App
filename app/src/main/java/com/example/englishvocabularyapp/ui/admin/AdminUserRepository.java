package com.example.englishvocabularyapp.ui.admin;

import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.functions.FirebaseFunctions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class AdminUserRepository {
    private final FirebaseManager firebase = FirebaseManager.getInstance();
    private final FirebaseFunctions functions = FirebaseFunctions.getInstance();

    Task<QuerySnapshot> loadUsers() {
        return firebase.getUsersRef().get(Source.SERVER);
    }

    Task<DocumentSnapshot> loadUser(String uid) {
        return firebase.getUsersRef().document(uid).get(Source.SERVER);
    }

    Task<Void> setLocked(String uid, boolean locked) {
        Map<String, Object> request = new HashMap<>();
        request.put("action", "setLocked");
        request.put("uid", uid);
        request.put("locked", locked);
        return functions.getHttpsCallable("manageUserAccount").call(request)
                .continueWithTask(task -> task.isSuccessful()
                        ? Tasks.<Void>forResult(null) : Tasks.<Void>forException(task.getException()));
    }

    Task<Void> delete(String uid) {
        Map<String, Object> request = new HashMap<>();
        request.put("action", "delete");
        request.put("uid", uid);
        return functions.getHttpsCallable("manageUserAccount").call(request)
                .continueWithTask(task -> task.isSuccessful()
                        ? Tasks.<Void>forResult(null) : Tasks.<Void>forException(task.getException()));
    }

    static List<Account> learners(QuerySnapshot snapshot) {
        List<Account> accounts = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            if (!Constants.ROLE_USER.equals(document.getString(Constants.FIELD_ROLE))) {
                continue;
            }
            accounts.add(Account.fromDocument(document));
        }
        return accounts;
    }

    static final class Account {
        final String uid;
        final String fullName;
        final String username;
        final String email;
        final String avatarBase64;
        final boolean locked;
        final long createdAt;

        static Account fromDocument(DocumentSnapshot document) {
            return new Account(document);
        }

        private Account(DocumentSnapshot document) {
            uid = document.getId();
            fullName = value(document.getString(Constants.FIELD_FULL_NAME));
            username = value(document.getString(Constants.FIELD_USERNAME));
            email = value(document.getString(Constants.FIELD_EMAIL));
            avatarBase64 = document.getString(Constants.FIELD_AVATAR_BASE64);
            locked = Boolean.TRUE.equals(document.get(Constants.FIELD_LOCKED));
            Object created = document.get("createdAt");
            if (created instanceof Number) {
                createdAt = ((Number) created).longValue();
            } else if (created instanceof com.google.firebase.Timestamp) {
                createdAt = ((com.google.firebase.Timestamp) created).toDate().getTime();
            } else {
                createdAt = 0;
            }
        }

        static String value(String text) {
            return text == null || text.trim().isEmpty() ? "—" : text.trim();
        }
    }
}
