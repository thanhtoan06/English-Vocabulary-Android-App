package com.example.englishvocabularyapp.ui.admin;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogImport;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.CatalogRepository.Snapshot;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.databinding.ActivityAdminHomeBinding;
import com.example.englishvocabularyapp.databinding.ItemCatalogBinding;
import com.example.englishvocabularyapp.ui.auth.LoginActivity;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.FirebaseFirestoreException.Code;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminHomeActivity extends AppCompatActivity {
    public static final String EXTRA_ADMIN_SECTION = "extra_admin_section";

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::preview);
    private final List<String> topicIds = new ArrayList<>();
    private final List<String> wordIds = new ArrayList<>();
    private final Map<String, Integer> counts = new HashMap<>();
    private ActivityAdminHomeBinding binding;
    private CatalogRepository repository;
    private Snapshot snapshot;
    private boolean showWords;
    private boolean busy;
    private int adminSection = R.id.nav_admin_content;
    private String statusMessage;
    private String filterId;
    private Uri pendingFile;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new CatalogRepository(this);
        WindowCompat.getInsetsController(getWindow(), binding.getRoot()).setAppearanceLightStatusBars(false);
        int top = binding.headerBar.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            View header = binding.headerBar;
            header.setPadding(header.getPaddingLeft(), top + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            boolean typing = insets.isVisible(WindowInsetsCompat.Type.ime());
            binding.actions.setVisibility(typing ? View.GONE : View.VISIBLE);
            binding.count.setVisibility(typing ? View.GONE : View.VISIBLE);
            binding.headerBar.setVisibility(typing ? View.GONE : View.VISIBLE);
            v.setPadding(bars.left, typing ? bars.top : 0, bars.right, bars.bottom);
            return insets;
        });
        if (state != null) {
            showWords = state.getBoolean("words");
            adminSection = state.getInt("admin_section", R.id.nav_admin_content);
            filterId = state.getString("topic");
            binding.search.setText(state.getString("search"));
        }
        if (getIntent().hasExtra(EXTRA_ADMIN_SECTION)) {
            adminSection = getIntent().getIntExtra(EXTRA_ADMIN_SECTION, R.id.nav_admin_content);
        }
        binding.adminBottomNav.getRoot().setSelectedItemId(adminSection);
        binding.adminBottomNav.getRoot().setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_admin_users) {
                startActivity(new Intent(this, AdminUsersActivity.class));
                return false;
            }
            adminSection = item.getItemId();
            renderSection();
            return true;
        });
        renderSection();
        binding.tabs.check(showWords ? R.id.tabWords : R.id.tabTopics);
        binding.tabs.addOnButtonCheckedListener((group, button, checked) -> {
            if (checked) {
                showWords = button == R.id.tabWords;
                binding.search.setText("");
                display();
            }
        });
        binding.rows.setEmptyView(binding.empty);
        binding.filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                filterId = position == 0 ? null : topicIds.get(position - 1);
                display();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                display();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) {
                return false;
            }
            hideKeyboard();
            return true;
        });
        binding.btnAdd.setOnClickListener(v -> edit(null));
        binding.btnImport.setOnClickListener(v -> chooseFile());
        binding.btnLogout.setOnClickListener(v -> logout());
        binding.retry.setOnClickListener(v -> load());
        load();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra(EXTRA_ADMIN_SECTION)) {
            adminSection = intent.getIntExtra(EXTRA_ADMIN_SECTION, R.id.nav_admin_content);
            binding.adminBottomNav.getRoot().setSelectedItemId(adminSection);
            renderSection();
        }
    }

    private void hideKeyboard() {
        binding.search.clearFocus();
        WindowCompat.getInsetsController(getWindow(), binding.getRoot()).hide(WindowInsetsCompat.Type.ime());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("words", showWords);
        state.putInt("admin_section", adminSection);
        state.putString("topic", filterId);
        state.putString("search", binding.search.getText().toString());
    }

    private void logout() {
        FirebaseManager.getInstance().getAuth().signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void status(String message, boolean loading) {
        busy = loading;
        statusMessage = message;
        renderSection();
    }

    private void renderSection() {
        boolean content = adminSection == R.id.nav_admin_content;
        int title;
        int icon;
        if (content) {
            title = R.string.catalog_title;
            icon = R.drawable.ic_nav_study;
        } else if (adminSection == R.id.nav_admin_stats) {
            title = R.string.admin_stats_title;
            icon = R.drawable.ic_admin_stats;
        } else {
            title = R.string.admin_profile_title;
            icon = R.drawable.ic_nav_profile;
        }
        binding.headerTitle.setText(title);
        if (!content) {
            binding.placeholderTitle.setText(title);
        }
        binding.placeholderIcon.setImageResource(icon);
        binding.sectionPlaceholder.setVisibility(!content ? View.VISIBLE : View.GONE);
        binding.progressBar.setVisibility(content && busy ? View.VISIBLE : View.INVISIBLE);
        binding.btnLogout.setEnabled(!busy);
        binding.workspace.setVisibility(content && statusMessage == null ? View.VISIBLE : View.GONE);
        binding.status.setVisibility(content && statusMessage != null ? View.VISIBLE : View.GONE);
        binding.statusText.setText(statusMessage);
        binding.retry.setVisibility(busy ? View.GONE : View.VISIBLE);
    }

    private void load() {
        status(getString(R.string.catalog_loading), true);
        repository.load(true).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!task.isSuccessful()) {
                status(error(task.getException()), false);
                return;
            }
            bindCatalog(task.getResult());
            if (pendingFile != null) {
                preview(pendingFile);
            }
        });
    }

    private void bindCatalog(Snapshot result) {
        snapshot = result;
        LearningCatalog data = result.catalog;
        Collator order = Collator.getInstance(new Locale("vi"));
        topicIds.clear();
        topicIds.addAll(data.topics.keySet());
        topicIds.sort((a, b) -> order.compare(data.topics.get(a), data.topics.get(b)));
        wordIds.clear();
        wordIds.addAll(data.words.keySet());
        wordIds.sort((a, b) -> data.words.get(a).word.compareToIgnoreCase(data.words.get(b).word));
        counts.clear();
        for (Entry item : data.words.values()) {
            counts.merge(item.topicId, 1, Integer::sum);
        }
        List<String> options = new ArrayList<>();
        options.add(getString(R.string.catalog_all_topics));
        for (String id : topicIds) {
            options.add(data.topics.get(id));
        }
        if (!data.topics.containsKey(filterId)) {
            filterId = null;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.filter.setAdapter(adapter);
        binding.filter.setSelection(topicIds.indexOf(filterId) + 1);
        status(null, false);
        display();
    }

    private void display() {
        if (snapshot == null || busy) {
            return;
        }
        LearningCatalog data = snapshot.catalog;
        boolean words = showWords;
        binding.filter.setVisibility(words ? View.VISIBLE : View.GONE);
        binding.searchBox.setHint(words ? R.string.catalog_search_word : R.string.catalog_search_topic);
        binding.btnAdd.setText(words ? R.string.catalog_add_word : R.string.catalog_add_topic);
        String query = LearningCatalog.searchKey(binding.search.getText().toString());
        List<String> matches = new ArrayList<>();
        List<String> all = words ? wordIds : topicIds;
        for (String id : all) {
            if (words) {
                Entry item = data.words.get(id);
                if ((filterId == null || filterId.equals(item.topicId)) && item.searchText.contains(query)) {
                    matches.add(id);
                }
            } else if (LearningCatalog.searchKey(data.topics.get(id)).contains(query)) {
                matches.add(id);
            }
        }
        binding.count.setText(getString(R.string.catalog_result_count, matches.size(), all.size(),
                words ? "từ" : "chủ đề"));
        binding.empty.setText(!query.isEmpty() ? R.string.catalog_empty_search
                : words ? R.string.catalog_empty_words : R.string.catalog_empty_topics);
        binding.rows.setAdapter(new ArrayAdapter<String>(this, R.layout.item_catalog, matches) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                ItemCatalogBinding row = recycled == null
                        ? ItemCatalogBinding.inflate(getLayoutInflater(), parent, false)
                        : ItemCatalogBinding.bind(recycled);
                String id = matches.get(position);
                if (words) {
                    Entry item = data.words.get(id);
                    row.icon.setImageResource(R.drawable.ic_nav_study);
                    row.title.setText(item.word + "  ·  " + item.partOfSpeech);
                    row.detail.setText(item.meaning + "\n" + data.topics.get(item.topicId));
                } else {
                    row.icon.setImageResource(R.drawable.ic_folder);
                    row.title.setText(data.topics.get(id));
                    row.detail.setText(getString(R.string.catalog_word_count, counts.getOrDefault(id, 0)));
                }
                row.edit.setContentDescription(getString(R.string.catalog_edit) + " " + row.title.getText());
                row.edit.setOnClickListener(v -> edit(id));
                return row.getRoot();
            }
        });
        binding.rows.setOnItemClickListener((parent, view, position, id) -> {
            String key = matches.get(position);
            if (words) {
                edit(key);
            } else {
                hideKeyboard();
                filterId = key;
                binding.filter.setSelection(topicIds.indexOf(key) + 1);
                binding.tabs.check(R.id.tabWords);
            }
        });
    }

    private void edit(String id) {
        hideKeyboard();
        if (showWords && topicIds.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage("Cần tạo một chủ đề trước khi thêm từ.")
                    .setPositiveButton(R.string.catalog_add_topic, (dialog, which) -> {
                        binding.tabs.check(R.id.tabTopics);
                        edit(null);
                    })
                    .setNegativeButton(R.string.catalog_cancel, null)
                    .show();
            return;
        }
        new CatalogEditor(this, snapshot.catalog, topicIds, showWords, id).show(filterId);
    }

    private void chooseFile() {
        hideKeyboard();
        new MaterialAlertDialogBuilder(this)
                .setTitle("Nhập CSV hoặc JSON")
                .setMessage("Chọn tệp UTF-8 tối đa 2 MB. CSV cần dòng đầu theo thứ tự dưới đây. "
                        + "JSON cần một mảng đối tượng có cùng tên trường, mỗi giá trị là một chuỗi.\n\n"
                        + CatalogImport.HEADER + "\n\nChủ đề chưa có sẽ được tạo khi lưu.")
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton("Chọn tệp", (dialog, which) -> picker.launch(new String[]{
                        "text/*", "application/json", "application/vnd.ms-excel",
                        "application/csv", "application/octet-stream"
                }))
                .show();
    }

    private void preview(Uri file) {
        if (file == null) {
            return;
        }
        if (snapshot == null) {
            pendingFile = file;
            return;
        }
        pendingFile = null;
        status("Đang kiểm tra tệp…", true);
        repository.preview(file, snapshot).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            status(null, false);
            if (!task.isSuccessful()) {
                Exception failure = task.getException();
                String message = failure instanceof IOException || failure instanceof IllegalArgumentException
                        ? failure.getMessage() : "Không đọc được tệp. Vui lòng chọn lại.";
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Chưa nhập dữ liệu")
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                return;
            }
            LearningCatalog next = task.getResult();
            int words = next.words.size() - snapshot.catalog.words.size();
            int topics = next.topics.size() - snapshot.catalog.topics.size();
            Map<String, Integer> added = new java.util.LinkedHashMap<>();
            next.words.forEach((id, item) -> {
                if (!snapshot.catalog.words.containsKey(id)) {
                    added.merge(item.topicId, 1, Integer::sum);
                }
            });
            StringBuilder summary = new StringBuilder("Thêm " + words + " từ vào " + added.size()
                    + " chủ đề, trong đó có " + topics + " chủ đề mới.\n");
            added.forEach((id, count) -> summary.append("\n").append(next.topics.get(id))
                    .append("  ·  ").append(count).append(" từ"));
            AlertDialog confirm = new MaterialAlertDialogBuilder(this)
                    .setTitle("Xác nhận nhập")
                    .setMessage(summary)
                    .setNegativeButton(R.string.catalog_cancel, null)
                    .setPositiveButton(R.string.catalog_save, null)
                    .show();
            confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save(next, confirm, null));
        });
    }

    void save(LearningCatalog next, AlertDialog dialog, String topic) {
        if (busy) {
            return;
        }
        dialog.dismiss();
        status("Đang lưu kho từ…", true);
        repository.save(snapshot, next).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (task.isSuccessful()) {
                if (next.words.size() > snapshot.catalog.words.size() && topic == null) {
                    filterId = null;
                    binding.tabs.check(R.id.tabWords);
                } else if (topic != null && filterId != null) {
                    filterId = topic;
                }
                binding.search.setText("");
                bindCatalog(task.getResult());
                Toast.makeText(this, "Đã lưu kho từ", Toast.LENGTH_SHORT).show();
                return;
            }
            Exception failure = task.getException();
            Code code = code(failure);
            if (code == Code.FAILED_PRECONDITION || code == Code.PERMISSION_DENIED
                    || code == Code.UNAUTHENTICATED || code == Code.ABORTED) {
                status(error(failure), false);
            } else {
                status(null, false);
                dialog.show();
                Toast.makeText(this, error(failure), Toast.LENGTH_LONG).show();
            }
        });
    }

    private static Code code(Exception failure) {
        return failure instanceof FirebaseFirestoreException
                ? ((FirebaseFirestoreException) failure).getCode() : Code.UNKNOWN;
    }

    private static String error(Exception failure) {
        if (failure instanceof IOException || failure instanceof IllegalArgumentException) {
            return failure.getMessage();
        }
        switch (code(failure)) {
            case PERMISSION_DENIED:
            case UNAUTHENTICATED:
                return "Không có quyền quản lý kho từ. Kiểm tra tài khoản Admin và quyền Firestore.";
            case FAILED_PRECONDITION:
            case ABORTED:
                return "Kho từ đã thay đổi. Vui lòng tải lại trước khi tiếp tục.";
            case UNAVAILABLE:
            case DEADLINE_EXCEEDED:
                return "Không kết nối được Firestore. Kiểm tra mạng rồi thử lại.";
            default:
                return "Không thể truy cập kho từ. Vui lòng thử lại.";
        }
    }
}
