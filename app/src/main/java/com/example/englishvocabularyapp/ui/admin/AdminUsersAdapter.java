package com.example.englishvocabularyapp.ui.admin;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ItemAdminUserBinding;
import com.example.englishvocabularyapp.utils.ImageUtils;

import java.util.List;
import java.util.function.Consumer;

final class AdminUsersAdapter extends ArrayAdapter<AdminUserRepository.Account> {
    private final Context context;
    private final LayoutInflater inflater;
    private final Consumer<AdminUserRepository.Account> onDetails;

    AdminUsersAdapter(Context context, List<AdminUserRepository.Account> accounts,
            Consumer<AdminUserRepository.Account> onDetails) {
        super(context, R.layout.item_admin_user, accounts);
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.onDetails = onDetails;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemAdminUserBinding row = recycled == null
                ? ItemAdminUserBinding.inflate(inflater, parent, false)
                : ItemAdminUserBinding.bind(recycled);
        AdminUserRepository.Account account = getItem(position);
        row.userName.setText(account.fullName);
        row.userEmail.setText(account.email);
        Bitmap avatar = ImageUtils.base64ToBitmap(account.avatarBase64);
        row.userAvatar.setImageTintList(null);
        if (avatar == null) {
            row.userAvatar.setImageResource(R.drawable.ic_nav_profile);
            row.userAvatar.setImageTintList(ColorStateList.valueOf(context.getColor(R.color.primary)));
        } else {
            row.userAvatar.setImageBitmap(avatar);
        }
        row.userDetails.setOnClickListener(view -> onDetails.accept(account));
        return row.getRoot();
    }
}
