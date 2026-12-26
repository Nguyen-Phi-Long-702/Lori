package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.data.remote.dto.ExamResultResponse;
import com.example.lori.data.remote.dto.ExamSummaryResponse;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.ExamRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;

public class ExamListViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedConstruction<ExamRepository> repositories;
    private ExamRepository repository;
    private ExamListViewModel viewModel;

    @Before
    public void setUp() {
        repositories = Mockito.mockConstruction(ExamRepository.class);
        viewModel = new ExamListViewModel(mock(Application.class));
        repository = repositories.constructed().get(0);
        viewModel.getErrorMessage().observeForever(error -> {});
    }

    @After
    public void tearDown() {
        repositories.close();
    }

    @Test
    public void retryClearsListErrorUntilNewRequestFinishes() {
        when(repository.list()).thenReturn(new MutableLiveData<>(ApiResult.offline()));
        viewModel.refresh();
        assertEquals(Integer.valueOf(R.string.auth_error_offline), viewModel.getErrorMessage().getValue());

        MutableLiveData<ApiResult<List<ExamSummaryResponse>>> retry = new MutableLiveData<>();
        when(repository.list()).thenReturn(retry);
        viewModel.refresh();
        assertEquals(Boolean.TRUE, viewModel.getLoading().getValue());
        assertNull(viewModel.getErrorMessage().getValue());
        viewModel.selectTab(ExamListViewModel.TAB_HISTORY);
        assertNull(viewModel.getErrorMessage().getValue());

        retry.setValue(ApiResult.timeout());
        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
        assertEquals(Integer.valueOf(R.string.auth_error_timeout), viewModel.getErrorMessage().getValue());
    }

    @Test
    public void retryClearsHistoryErrorAndWaitsForResults() {
        viewModel.selectTab(ExamListViewModel.TAB_HISTORY);
        when(repository.list()).thenReturn(new MutableLiveData<>(ApiResult.success(Collections.emptyList(), 200)));
        when(repository.results()).thenReturn(new MutableLiveData<>(ApiResult.offline()));
        viewModel.refresh();
        assertEquals(Integer.valueOf(R.string.auth_error_offline), viewModel.getErrorMessage().getValue());

        MutableLiveData<ApiResult<List<ExamResultResponse>>> retry = new MutableLiveData<>();
        when(repository.results()).thenReturn(retry);
        viewModel.refresh();
        assertNull(viewModel.getErrorMessage().getValue());
        assertEquals(Boolean.TRUE, viewModel.getLoading().getValue());
        viewModel.refresh();
        verify(repository, times(2)).list();

        retry.setValue(ApiResult.success(Collections.emptyList(), 200));
        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
        assertEquals(Collections.emptyList(), viewModel.getResults().getValue());
    }
}
