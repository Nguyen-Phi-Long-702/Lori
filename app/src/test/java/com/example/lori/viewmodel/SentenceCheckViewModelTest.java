package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.remote.dto.AiGrammarResponse;
import com.example.lori.repository.AiRepository;
import com.example.lori.repository.ApiResult;
import com.example.lori.utils.NetworkStateManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

public class SentenceCheckViewModelTest {

    private static final String SENTENCE = "She go to school every day.";

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedStatic<AppDatabase> appDatabaseStatic;
    private MockedStatic<NetworkStateManager> networkStatic;
    private MockedConstruction<AiRepository> repositoryConstruction;
    private AiRepository repository;
    private SentenceCheckViewModel viewModel;

    @Before
    public void setUp() {
        Application application = mock(Application.class);
        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(mock(AppDatabase.class));
        NetworkStateManager network = mock(NetworkStateManager.class);
        when(network.getOnlineState()).thenReturn(new MutableLiveData<>(true));
        networkStatic = Mockito.mockStatic(NetworkStateManager.class);
        networkStatic.when(() -> NetworkStateManager.getInstance(application)).thenReturn(network);
        repositoryConstruction = Mockito.mockConstruction(AiRepository.class);

        viewModel = new SentenceCheckViewModel(application);
        repository = repositoryConstruction.constructed().get(0);
    }

    @After
    public void tearDown() {
        viewModel.onCleared();
        repositoryConstruction.close();
        networkStatic.close();
        appDatabaseStatic.close();
    }

    @Test
    public void editingTheInputAfterChecking_hidesTheOldResult() {
        when(repository.analyzeGrammar(SENTENCE)).thenReturn(reply(wrongSentence(null)));
        viewModel.check(SENTENCE);
        assertNotNull(viewModel.getResult().getValue());

        viewModel.onInputChanged(SENTENCE + " Test");

        assertNull(viewModel.getResult().getValue());
        assertNull(viewModel.getOriginalSentence().getValue());
    }

    @Test
    public void sameInputAgain_keepsTheResult() {
        when(repository.analyzeGrammar(SENTENCE)).thenReturn(reply(wrongSentence(null)));
        viewModel.check(SENTENCE);

        //Ô nhập tự khôi phục chữ sau khi xoay màn hình (có thể kèm khoảng trắng thừa)
        viewModel.onInputChanged("  " + SENTENCE);

        assertNotNull(viewModel.getResult().getValue());
        assertEquals(SENTENCE, viewModel.getOriginalSentence().getValue());
    }

    @Test
    public void resultArrivingAfterTheViewModelIsCleared_isIgnored() {
        MutableLiveData<ApiResult<AiGrammarResponse>> source = new MutableLiveData<>();
        when(repository.analyzeGrammar(SENTENCE)).thenReturn(source);
        viewModel.check(SENTENCE);
        viewModel.onCleared();

        //Câu sai kèm bài ngữ pháp liên quan: trước khi sửa, bước tìm bài chạy trên luồng nền đã đóng và ném RejectedExecutionException
        source.setValue(ApiResult.success(wrongSentence(5), 200));

        assertNull(viewModel.getResult().getValue());
    }

    private static LiveData<ApiResult<AiGrammarResponse>> reply(AiGrammarResponse body) {
        return new MutableLiveData<>(ApiResult.success(body, 200));
    }

    private static AiGrammarResponse wrongSentence(Integer lessonId) {
        AiGrammarResponse body = new AiGrammarResponse();
        body.correct = false;
        body.correctedSentence = "She goes to school every day.";
        body.lessonId = lessonId;
        return body;
    }
}
