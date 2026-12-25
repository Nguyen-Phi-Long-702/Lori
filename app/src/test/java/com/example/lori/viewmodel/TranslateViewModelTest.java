package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.data.remote.dto.TranslateResponse;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.TranslateRepository;
import com.example.lori.utils.NetworkStateManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

public class TranslateViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedStatic<NetworkStateManager> networkStatic;
    private MockedConstruction<TranslateRepository> repositoryConstruction;
    private TranslateRepository repository;
    private TranslateViewModel viewModel;

    @Before
    public void setUp() {
        Application application = mock(Application.class);
        NetworkStateManager network = mock(NetworkStateManager.class);
        when(network.getOnlineState()).thenReturn(new MutableLiveData<>(true));
        networkStatic = Mockito.mockStatic(NetworkStateManager.class);
        networkStatic.when(() -> NetworkStateManager.getInstance(application)).thenReturn(network);
        repositoryConstruction = Mockito.mockConstruction(TranslateRepository.class);

        viewModel = new TranslateViewModel(application);
        repository = repositoryConstruction.constructed().get(0);
    }

    @After
    public void tearDown() {
        repositoryConstruction.close();
        networkStatic.close();
    }

    @Test
    public void editingTheInputAfterTranslating_hidesTheOldResult() {
        translated("Good morning", "Chào buổi sáng");

        viewModel.onInputChanged("Good morning, how are you");

        assertNull(viewModel.getTranslation().getValue());
    }

    @Test
    public void clearingWhileTranslating_ignoresLateResponse() {
        MutableLiveData<ApiResult<TranslateResponse>> pending = new MutableLiveData<>();
        when(repository.translate("Hello", "en", "vi")).thenReturn(pending);
        viewModel.translate("Hello");
        viewModel.onInputChanged("");

        TranslateResponse body = new TranslateResponse();
        body.translatedText = "Hi";
        pending.setValue(ApiResult.success(body, 200));

        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
        assertNull(viewModel.getTranslation().getValue());
        assertNull(viewModel.getErrorMessage().getValue());
    }

    @Test
    public void sameInputAgain_keepsTheResult() {
        translated("Good morning", "Chào buổi sáng");

        //Ô nhập tự khôi phục chữ sau khi xoay màn hình (có thể kèm khoảng trắng thừa)
        viewModel.onInputChanged("  Good morning ");

        assertEquals("Chào buổi sáng", viewModel.getTranslation().getValue());
    }

    @Test
    public void editingWithoutAResult_changesNothing() {
        viewModel.translate("   ");

        viewModel.onInputChanged("abc");

        assertNull(viewModel.getTranslation().getValue());
        assertEquals(Integer.valueOf(R.string.translate_error_empty), viewModel.getErrorMessage().getValue());
    }

    private void translated(String input, String output) {
        TranslateResponse body = new TranslateResponse();
        body.translatedText = output;
        LiveData<ApiResult<TranslateResponse>> reply = new MutableLiveData<>(ApiResult.success(body, 200));
        when(repository.translate(input.trim(), "en", "vi")).thenReturn(reply);
        viewModel.translate(input);
    }
}
