package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.SessionManager;
import com.example.lori.data.local.entity.MyWord;

import java.util.Collections;
import java.util.List;

//Quản lý màn "Từ vựng của tôi": danh sách từ đã lưu của tài khoản đang đăng nhập (đọc từ Room, tự cập nhật)
public class MyWordsViewModel extends AndroidViewModel {

    private final AppDatabase db;
    //null = chưa đăng nhập
    private final String ownerId;
    private final LiveData<List<MyWord>> words;

    public MyWordsViewModel(@NonNull Application application) {
        super(application);
        db = AppDatabase.getInstance(application);
        String owner = SessionManager.getInstance(application).getUserId();
        ownerId = owner;
        if (owner == null) {
            //Chưa đăng nhập: không đọc kho chung
            words = new MutableLiveData<>(Collections.emptyList());
        } else {
            //Từ lưu từ bản cũ chưa có chủ được gán cho tài khoản đầu tiên mở màn này (hoặc lưu từ mới); danh sách tự làm mới sau đó
            db.getQueryExecutor().execute(() -> db.myWordDao().adoptLegacy(owner));
            words = db.myWordDao().observeByOwner(owner);
        }
    }

    //Xóa một từ khỏi danh sách (từ nhận nhầm, nghĩa sai...). Lưu lại từ đó ở màn Nhận diện ảnh sẽ nhận câu ví dụ mới
    public void delete(MyWord word) {
        if (ownerId == null) {
            return;
        }
        int id = word.id;
        db.getQueryExecutor().execute(() -> db.myWordDao().deleteByIdAndOwner(id, ownerId));
    }

    public LiveData<List<MyWord>> getWords() { return words; }
}
