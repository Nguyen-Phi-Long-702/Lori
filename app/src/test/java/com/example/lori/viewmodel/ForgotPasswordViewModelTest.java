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
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.AuthRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

public class ForgotPasswordViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedConstruction<AuthRepository> authRepositoryConstruction;
    private ForgotPasswordViewModel viewModel;
    private AuthRepository authRepository;

    private static LiveData<ApiResult<Void>> live(ApiResult<Void> result) {
        return new MutableLiveData<>(result);
    }

    @Before
    public void setUp() {
        authRepositoryConstruction = Mockito.mockConstruction(AuthRepository.class);
        viewModel = new ForgotPasswordViewModel(mock(Application.class));
        authRepository = authRepositoryConstruction.constructed().get(0);
    }

    @After
    public void tearDown() {
        authRepositoryConstruction.close();
    }

    @Test
    public void sendCode_invalidEmail_showsErrorAndDoesNotCallApi() {
        viewModel.sendCode("khong-phai-email");

        assertEquals(Integer.valueOf(R.string.auth_error_email_invalid), viewModel.getEmailError().getValue());
        verify(authRepository, never()).forgotPassword(anyString());
    }

    @Test
    public void sendCode_success_revealsTheCodeFields() {
        when(authRepository.forgotPassword("lan@example.com")).thenReturn(live(ApiResult.success(null, 204)));

        viewModel.sendCode("  lan@example.com ");

        assertTrue(viewModel.getCodeSent().getValue());
        assertTrue(viewModel.secondsUntilResend("LAN@example.com") > 0);
        assertEquals(0, viewModel.secondsUntilResend("another@example.com"));
        viewModel.sendCode("lan@example.com");
        verify(authRepository).forgotPassword("lan@example.com");
        assertFalse(viewModel.getLoading().getValue());
    }

    @Test
    public void sendCode_resendTooSoon_asksToWait() {
        when(authRepository.forgotPassword("lan@example.com")).thenReturn(
                live(ApiResult.httpError(429, "Please wait before requesting another code")));

        viewModel.sendCode("lan@example.com");

        assertFalse(viewModel.getCodeSent().getValue());
        assertEquals(Integer.valueOf(R.string.forgot_password_error_wait), viewModel.getFormError().getValue());
    }

    @Test
    public void resetPassword_badCodeFormat_isRejectedBeforeCallingApi() {
        viewModel.resetPassword("lan@example.com", "12345", "matkhau123", "matkhau123");

        assertEquals(Integer.valueOf(R.string.forgot_password_error_code_format), viewModel.getCodeError().getValue());
        verify(authRepository, never()).resetPassword(anyString(), anyString(), anyString());
    }

    @Test
    public void resetPassword_success_marksDone() {
        when(authRepository.resetPassword("lan@example.com", "123456", "matkhau123"))
                .thenReturn(live(ApiResult.success(null, 204)));

        viewModel.resetPassword("lan@example.com", " 123456 ", "matkhau123", "matkhau123");

        assertTrue(viewModel.getDone().getValue());
    }

    @Test
    public void resetPassword_wrongOrExpiredCode_showsSpecificMessage() {
        when(authRepository.resetPassword("lan@example.com", "123456", "matkhau123"))
                .thenReturn(live(ApiResult.httpError(400, "Invalid or expired code")));

        viewModel.resetPassword("lan@example.com", "123456", "matkhau123", "matkhau123");

        assertFalse(viewModel.getDone().getValue());
        assertEquals(Integer.valueOf(R.string.forgot_password_error_code_wrong), viewModel.getFormError().getValue());
    }
}
