package com.example.lori.viewmodel;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.dao.DictionaryDao;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Collections;

public class DictionaryViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedStatic<AppDatabase> appDatabaseStatic;
    private DictionaryDao dictionaryDao;
    private DictionaryViewModel viewModel;

    @Before
    public void setUp() {
        Application application = mock(Application.class);
        AppDatabase db = mock(AppDatabase.class);
        dictionaryDao = mock(DictionaryDao.class);
        when(db.dictionaryDao()).thenReturn(dictionaryDao);
        when(dictionaryDao.searchByPrefix(anyString())).thenReturn(Collections.emptyList());
        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(db);
        viewModel = new DictionaryViewModel(application);
    }

    @After
    public void tearDown() {
        viewModel.onCleared();
        appDatabaseStatic.close();
    }

    @Test
    public void search_runsTheQueryInTheBackground() {
        viewModel.search(" Cat ");

        verify(dictionaryDao, timeout(2000)).searchByPrefix("cat");
    }

    @Test
    public void search_afterTheViewModelIsCleared_doesNothingInsteadOfCrashing() {
        viewModel.onCleared();

        //Trước khi sửa: executor đã đóng nên dòng này ném RejectedExecutionException
        viewModel.search("cat");

        verify(dictionaryDao, after(300).never()).searchByPrefix(anyString());
    }
}
