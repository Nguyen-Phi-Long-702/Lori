package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.dao.ProgressDao;
import com.example.lori.data.local.dao.TopicDao;
import com.example.lori.data.local.entity.UserProgressLocal;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class TopicListViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final MutableLiveData<List<UserProgressLocal>> quizProgress = new MutableLiveData<>();
    private MockedStatic<AppDatabase> appDatabaseStatic;
    private TopicListViewModel viewModel;

    @Before
    public void setUp() {
        Application application = mock(Application.class);
        AppDatabase db = mock(AppDatabase.class);
        TopicDao topicDao = mock(TopicDao.class);
        ProgressDao progressDao = mock(ProgressDao.class);
        when(db.topicDao()).thenReturn(topicDao);
        when(db.progressDao()).thenReturn(progressDao);
        when(progressDao.getProgressByType(UserProgressLocal.TYPE_VOCAB_QUIZ)).thenReturn(quizProgress);
        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(db);
        viewModel = new TopicListViewModel(application);
    }

    @After
    public void tearDown() {
        appDatabaseStatic.close();
    }

    @Test
    public void completedTopicIds_onlyTopicsWhoseQuizIsCompleted() {
        //Transformations.map chỉ chạy khi có observer
        viewModel.getCompletedTopicIds().observeForever(ids -> { });

        quizProgress.setValue(Arrays.asList(
                progress(1, UserProgressLocal.STATUS_COMPLETED),
                progress(2, "in_progress")));

        assertEquals(Collections.singleton(1), viewModel.getCompletedTopicIds().getValue());
    }

    private static UserProgressLocal progress(int topicId, String status) {
        UserProgressLocal progress = new UserProgressLocal();
        progress.itemId = topicId;
        progress.status = status;
        return progress;
    }
}
