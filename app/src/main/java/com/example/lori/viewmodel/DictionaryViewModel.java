package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.entity.DictionarySuggestion;
import com.example.lori.data.local.entity.DictionaryWord;
import com.example.lori.data.local.entity.WordPronunciation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

//Quản lý dữ liệu tìm kiếm và tra chi tiết từ điển offline
public class DictionaryViewModel extends AndroidViewModel {
    private final AppDatabase db;
    private final Executor mainExecutor;
    private int queryVersion;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final List<DictionarySuggestion> recent = new ArrayList<>();
    private final MutableLiveData<List<DictionarySuggestion>> searchResults = new MutableLiveData<>();
    private final MutableLiveData<DictionaryWordDetail> wordDetail = new MutableLiveData<>();

    public DictionaryViewModel(@NonNull Application application) {
        this(application, ContextCompat.getMainExecutor(application));
    }

    DictionaryViewModel(Application application, Executor mainExecutor) {
        super(application);
        this.mainExecutor = mainExecutor;
        db = AppDatabase.getInstance(application);
    }

    public void clearPendingResults() {
        queryVersion++;
        searchResults.setValue(null);
    }

    // Tìm kiếm theo tiền tố người dùng nhập
    public void search(String query) {
        //ViewModel đã bị hủy thì luồng nền đã đóng: lệnh tìm trễ (debounce 300 ms của màn hình) không được chạy nữa
        if (executor.isShutdown()) return;
        int version = ++queryVersion;
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ENGLISH);
        if (normalized.isEmpty()) {
            searchResults.setValue(new ArrayList<>(recent));
            return;
        }
        //Escape % _ \ để ký tự người dùng gõ chỉ khớp đúng ký tự đó, không thành ký tự đại diện
        searchResults.setValue(null);
        String escaped = normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        executor.execute(() -> {
            List<DictionarySuggestion> result = db.dictionaryDao().searchByPrefix(escaped);
            mainExecutor.execute(() -> {
                if (version == queryVersion) {
                    searchResults.setValue(result);
                }
            });
        });
    }

    //Tải toàn bộ chi tiết của 1 từ (định nghĩa, phát âm, đồng nghĩa, trái nghĩa) trước khi điều hướng sang WordDetailFragment.
    public void loadWordDetail(DictionaryWord word) {
        List<DictionarySuggestion> results = searchResults.getValue();
        if (results != null) {
            for (DictionarySuggestion item : results) {
                if (item.word.id != word.id) continue;
                recent.removeIf(previous -> previous.word.id == word.id);
                recent.add(0, item);
                if (recent.size() > 5) recent.remove(recent.size() - 1);
                break;
            }
        }
        executor.execute(() -> {
            List<WordPronunciation> pronunciations = db.dictionaryDao().getPronunciations(word.id);
            String ipa = pronunciations.isEmpty() ? null : pronunciations.get(0).ipa;
            DictionaryWordDetail detail = new DictionaryWordDetail(
                    word.word,
                    ipa,
                    db.dictionaryDao().getDefinitions(word.id),
                    db.dictionaryDao().getSynonyms(word.id),
                    db.dictionaryDao().getAntonyms(word.id));
            wordDetail.postValue(detail);
        });
    }

    //Đánh dấu đã xử lý xong dữ liệu chi tiết vừa tải. Gọi ngay sau khi điều hướng sang WordDetailFragment, để tránh mở lại màn chi tiết một lần nữa khi livedata phát lại giá trị cũ (ví dụ sau khi xoay màn hình).
    public void consumeWordDetail() {
        wordDetail.setValue(null);
    }

    public LiveData<Integer> getWordCount() { return db.dictionaryDao().countEnglishWords(); }
    public LiveData<List<DictionarySuggestion>> getSearchResults() { return searchResults; }
    public LiveData<DictionaryWordDetail> getWordDetail() { return wordDetail; }

    @Override
    protected void onCleared() {
        super.onCleared();
        queryVersion++;
        executor.shutdown();
    }
}