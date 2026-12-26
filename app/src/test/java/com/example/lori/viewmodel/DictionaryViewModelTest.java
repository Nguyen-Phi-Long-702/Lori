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
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class DictionaryViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedStatic<AppDatabase> appDatabaseStatic;
    private DictionaryDao dictionaryDao;
    private DictionaryViewModel viewModel;
    private final BlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<>();

    @Before
    public void setUp() {
        Application application = mock(Application.class);
        AppDatabase db = mock(AppDatabase.class);
        dictionaryDao = mock(DictionaryDao.class);
        when(db.dictionaryDao()).thenReturn(dictionaryDao);
        when(dictionaryDao.searchByPrefix(anyString())).thenReturn(Collections.emptyList());
        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(db);
        viewModel = new DictionaryViewModel(application, callbacks::add);
    }

    @Test
    public void clearAfterQueryFinishes_ignoresQueuedResult() throws InterruptedException {
        when(dictionaryDao.searchByPrefix("cat")).thenReturn(Collections.singletonList(
                new com.example.lori.data.local.entity.DictionarySuggestion()));
        viewModel.search("cat");
        Runnable result = callbacks.poll(3, TimeUnit.SECONDS);
        viewModel.search("");
        result.run();
        org.junit.Assert.assertTrue(viewModel.getSearchResults().getValue().isEmpty());
    }

    @Test
    public void restoredQueryClearsRecentWordsAndIgnoresOlderResults() throws InterruptedException {
        viewModel.search("cat");
        Runnable previous = callbacks.poll(3, TimeUnit.SECONDS);
        viewModel.clearPendingResults();
        previous.run();
        org.junit.Assert.assertNull(viewModel.getSearchResults().getValue());
        viewModel.search("");
        when(dictionaryDao.searchByPrefix("acid")).thenReturn(Collections.singletonList(
                new com.example.lori.data.local.entity.DictionarySuggestion()));
        viewModel.search("acid");
        org.junit.Assert.assertNull(viewModel.getSearchResults().getValue());
        callbacks.poll(3, TimeUnit.SECONDS).run();
        org.junit.Assert.assertEquals(1, viewModel.getSearchResults().getValue().size());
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
