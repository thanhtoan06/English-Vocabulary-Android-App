package com.example.englishvocabularyapp.ui.user;

import android.graphics.Bitmap;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Objects;

final class UserHeaderAvatar implements DefaultLifecycleObserver {
    private final ShapeableImageView avatar;
    private ListenerRegistration registration;
    private String uid;
    private String displayedImage;
    private int observation;

    private UserHeaderAvatar(ShapeableImageView avatar) {
        this.avatar = avatar;
    }

    static void bind(AppCompatActivity activity) {
        ShapeableImageView avatar = activity.findViewById(R.id.headerProfileAvatar);
        avatar.setVisibility(View.VISIBLE);
        avatar.setOnClickListener(view -> TabNavigation.open(activity, ProfileActivity.class));
        activity.getLifecycle().addObserver(new UserHeaderAvatar(avatar));
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        FirebaseManager firebase = FirebaseManager.getInstance();
        String currentUid = firebase.getCurrentUid();
        if (!Objects.equals(uid, currentUid)) {
            uid = currentUid;
            show(null);
        }
        if (currentUid == null) return;

        int currentObservation = ++observation;
        registration = firebase.getUsersRef().document(currentUid)
                .addSnapshotListener((snapshot, error) -> {
                    if (currentObservation != observation || error != null || snapshot == null
                            || !currentUid.equals(firebase.getCurrentUid())) return;
                    show(snapshot.getString(Constants.FIELD_AVATAR_BASE64));
                });
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        observation++;
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    private void show(String image) {
        if (Objects.equals(displayedImage, image)) return;
        displayedImage = image;
        Bitmap bitmap = image == null ? null : ImageUtils.base64ToBitmap(image);
        if (bitmap == null) {
            avatar.setImageResource(R.drawable.ic_default_avatar);
        } else {
            avatar.setImageBitmap(bitmap);
        }
    }
}
