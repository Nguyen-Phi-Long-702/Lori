package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.data.local.SessionManager;
import com.example.lori.data.sync.SyncManager;
import com.example.lori.utils.PremiumManager;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.UserRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

public class ChangePasswordViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedConstruction<UserRepository> userRepositoryConstruction;
    private ChangePasswordViewModel viewModel;
    private UserRepository userRepository;

    private static LiveData<ApiResult<Void>> live(ApiResult<Void> result) {
        return new MutableLiveData<>(result);
    }

    @Before
    public void setUp() {
        userRepositoryConstruction = Mockito.mockConstruction(UserRepository.class);
        viewModel = new ChangePasswordViewModel(mock(Application.class));
        userRepository = userRepositoryConstruction.constructed().get(0);
    }

    @After
    public void tearDown() {
        userRepositoryConstruction.close();
    }

    @Test
    public void emptyFields_showFieldErrorsAndDoNotCallApi() {
        viewModel.changePassword("", "", "");

        assertEquals(Integer.valueOf(R.string.auth_error_password_required), viewModel.getCurrentError().getValue());
        assertEquals(Integer.valueOf(R.string.auth_error_password_required), viewModel.getNewError().getValue());
        assertEquals(Integer.valueOf(R.string.auth_error_confirm_required), viewModel.getConfirmError().getValue());
        verify(userRepository, never()).changePassword(anyString(), anyString());
    }

    @Test
    public void confirmMismatch_isRejectedBeforeCallingApi() {
        viewModel.changePassword("cu123456", "moi123456", "moi123457");

        assertEquals(Integer.valueOf(R.string.auth_error_confirm_mismatch), viewModel.getConfirmError().getValue());
        verify(userRepository, never()).changePassword(anyString(), anyString());
    }

    @Test
    public void success_marksChanged() {
        when(userRepository.changePassword("cu123456", "moi123456")).thenReturn(live(ApiResult.success(null, 204)));

        Application application = viewModel.getApplication();
        SessionManager session = mock(SessionManager.class);
        try (MockedStatic<SessionManager> sessions = Mockito.mockStatic(SessionManager.class);
             MockedStatic<SyncManager> sync = Mockito.mockStatic(SyncManager.class);
             MockedStatic<PremiumManager> premium = Mockito.mockStatic(PremiumManager.class)) {
            sessions.when(() -> SessionManager.getInstance(application)).thenReturn(session);
            viewModel.changePassword("cu123456", "moi123456", "moi123456");

            verify(session).clear();
            sync.verify(() -> SyncManager.cancel(application));
            premium.verify(() -> PremiumManager.setPremium(application, false));
        }
        assertTrue(viewModel.getChanged().getValue());
        assertFalse(viewModel.getLoading().getValue());
    }

    @Test
    public void wrongCurrentPassword_showsSpecificMessage() {
        when(userRepository.changePassword("sai", "moi123456")).thenReturn(
                live(ApiResult.httpError(400, "Current password is incorrect")));

        viewModel.changePassword("sai", "moi123456", "moi123456");

        assertFalse(viewModel.getChanged().getValue());
        assertEquals(Integer.valueOf(R.string.change_password_error_wrong_current), viewModel.getCurrentError().getValue());
    }

    @Test
    public void accountWithoutPassword_explainsHowToSetOne() {
        when(userRepository.changePassword("x", "moi123456")).thenReturn(live(ApiResult.httpError(400,
                "This account has no password yet, use forgot password to set one")));

        viewModel.changePassword("x", "moi123456", "moi123456");

        assertEquals(Integer.valueOf(R.string.change_password_error_no_password), viewModel.getFormError().getValue());
    }

    @Test
    public void offline_showsConnectionMessage() {
        when(userRepository.changePassword("cu123456", "moi123456")).thenReturn(live(ApiResult.offline()));

        viewModel.changePassword("cu123456", "moi123456", "moi123456");

        assertEquals(Integer.valueOf(R.string.auth_error_offline), viewModel.getFormError().getValue());
    }
}
