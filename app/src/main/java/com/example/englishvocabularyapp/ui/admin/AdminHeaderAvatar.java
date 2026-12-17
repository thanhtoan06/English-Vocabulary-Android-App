package com.example.englishvocabularyapp.ui.admin;

import android.app.Activity;
import android.graphics.Bitmap;
import android.util.Log;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.ImageUtils;
import com.google.android.material.imageview.ShapeableImageView;

final class AdminHeaderAvatar {
    private static final String TAG = "AdminHeaderAvatar";

    private AdminHeaderAvatar() {
    }

    static void load(Activity activity, ShapeableImageView avatar) {
        avatar.setImageResource(R.drawable.ic_default_avatar);
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) {
            return;
        }
        FirebaseManager.getInstance().getUsersRef().document(uid).get()
                .addOnSuccessListener(document -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !document.exists()) {
                        return;
                    }
                    Bitmap bitmap = ImageUtils.base64ToBitmap(
                            document.getString(Constants.FIELD_AVATAR_BASE64));
                    if (bitmap != null) {
                        avatar.setImageBitmap(bitmap);
                    }
                })
                .addOnFailureListener(error -> Log.w(TAG, "Could not load admin avatar", error));
    }
}
