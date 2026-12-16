package com.example.lori.viewmodel;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.SessionManager;
import com.example.lori.data.local.dao.MyWordDao;
import com.example.lori.data.local.entity.MyWord;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.Executor;

public class MyWordsViewModelTest {

    private Application application;
    private MyWordDao dao;
    private SessionManager session;
    private MockedStatic<AppDatabase> appDatabaseStatic;
    private MockedStatic<SessionManager> sessionStatic;

    @Before
    public void setUp() {
        application = mock(Application.class);
        AppDatabase db = mock(AppDatabase.class);
        dao = mock(MyWordDao.class);
        session = mock(SessionManager.class);
        when(db.myWordDao()).thenReturn(dao);
        //Tác vụ nền của Room chạy ngay trên luồng test
        Executor directExecutor = Runnable::run;
        when(db.getQueryExecutor()).thenReturn(directExecutor);

        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(db);
        sessionStatic = Mockito.mockStatic(SessionManager.class);
        sessionStatic.when(() -> SessionManager.getInstance(application)).thenReturn(session);
    }

    @After
    public void tearDown() {
        sessionStatic.close();
        appDatabaseStatic.close();
    }

    @Test
    public void signedInUser_listsOwnWords_andAdoptsLegacyWords() {
        LiveData<List<MyWord>> ownWords = new MutableLiveData<>();
        when(session.getUserId()).thenReturn("user-a");
        when(dao.observeByOwner("user-a")).thenReturn(ownWords);

        MyWordsViewModel viewModel = new MyWordsViewModel(application);

        assertSame(ownWords, viewModel.getWords());
        verify(dao).adoptLegacy("user-a");
    }

    @Test
    public void delete_removesTheWordOfTheSignedInAccount() {
        LiveData<List<MyWord>> ownWords = new MutableLiveData<>();
        when(session.getUserId()).thenReturn("user-a");
        when(dao.observeByOwner("user-a")).thenReturn(ownWords);
        MyWordsViewModel viewModel = new MyWordsViewModel(application);
        MyWord word = new MyWord();
        word.id = 7;

        viewModel.delete(word);

        verify(dao).deleteByIdAndOwner(7, "user-a");
    }

    @Test
    public void delete_withoutAnAccount_doesNothing() {
        when(session.getUserId()).thenReturn(null);
        MyWordsViewModel viewModel = new MyWordsViewModel(application);
        MyWord word = new MyWord();
        word.id = 7;

        viewModel.delete(word);

        verify(dao, never()).deleteByIdAndOwner(anyInt(), anyString());
    }

    @Test
    public void noUser_showsEmptyList_andNeverTouchesTheTable() {
        when(session.getUserId()).thenReturn(null);

        MyWordsViewModel viewModel = new MyWordsViewModel(application);

        assertTrue(viewModel.getWords().getValue().isEmpty());
        verify(dao, never()).observeByOwner(anyString());
        verify(dao, never()).adoptLegacy(anyString());
    }
}
