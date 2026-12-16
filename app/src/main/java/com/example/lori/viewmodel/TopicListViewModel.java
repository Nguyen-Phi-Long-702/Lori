package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.entity.Topic;
import com.example.lori.data.local.entity.UserProgressLocal;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

//viewmodel quản lý danh sách chủ đề hiển thị trên topiclistfragment
public class TopicListViewModel extends AndroidViewModel {

    private final LiveData<List<Topic>> topics;
    private final LiveData<Set<Integer>> completedTopicIds;

    public TopicListViewModel(@NonNull Application application) {
        super(application);
        AppDatabase db = AppDatabase.getInstance(application);
        topics = db.topicDao().getAllTopics();
        //Tiến độ quiz từ vựng lưu theo id chủ đề; chuyển thành tập hợp id đã hoàn thành để tra cứu nhanh
        completedTopicIds = Transformations.map(
                db.progressDao().getProgressByType(UserProgressLocal.TYPE_VOCAB_QUIZ), this::toCompletedIdSet);
    }

    private Set<Integer> toCompletedIdSet(List<UserProgressLocal> progressList) {
        Set<Integer> ids = new HashSet<>();
        if (progressList != null) {
            for (UserProgressLocal progress : progressList) {
                if (UserProgressLocal.STATUS_COMPLETED.equals(progress.status)) {
                    ids.add(progress.itemId);
                }
            }
        }
        return ids;
    }

    public LiveData<List<Topic>> getTopics() {
        return topics;
    }

    public LiveData<Set<Integer>> getCompletedTopicIds() {
        return completedTopicIds;
    }
}
