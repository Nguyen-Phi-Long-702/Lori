package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.os.Handler;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.SessionManager;
import com.example.lori.data.local.dao.ProgressDao;
import com.example.lori.data.local.entity.UserProgressLocal;
import com.example.lori.data.remote.RetrofitClient;
import com.example.lori.data.remote.api.AuthApi;
import com.example.lori.data.remote.dto.AuthResponse;
import com.example.lori.data.remote.dto.UserResponse;
import com.example.lori.data.sync.SyncManager;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.UserRepository;
import com.example.lori.utils.ExpManager;
import com.example.lori.utils.NetworkStateManager;
import com.example.lori.utils.PremiumManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.concurrent.Executor;

import okio.ByteString;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private Application application;
    private SessionManager sessionManager;
    private AuthApi authApi;
    private ProgressDao progressDao;
    private MockedStatic<SessionManager> sessionManagerStatic;
    private MockedStatic<RetrofitClient> retrofitClientStatic;
    private MockedStatic<NetworkStateManager> networkStateStatic;
    private MockedStatic<AppDatabase> appDatabaseStatic;
    private MockedStatic<SyncManager> syncManagerStatic;
    private MockedStatic<PremiumManager> premiumManagerStatic;
    private MockedStatic<ExpManager> expManagerStatic;
    private MockedConstruction<Handler> handlerConstruction;
    private MockedConstruction<UserRepository> userRepositoryConstruction;
    private final MutableLiveData<ApiResult<UserResponse>> meResult = new MutableLiveData<>();
    private AuthViewModel viewModel;

    @Before
    public void setUp() {
        application = mock(Application.class);
        sessionManager = mock(SessionManager.class);
        sessionManagerStatic = Mockito.mockStatic(SessionManager.class);
        sessionManagerStatic.when(() -> SessionManager.getInstance(application)).thenReturn(sessionManager);
        //AuthViewModel lấy AuthApi qua RetrofitClient.getInstance(...).create(AuthApi.class)
        RetrofitClient retrofitClient = mock(RetrofitClient.class);
        authApi = mock(AuthApi.class);
        when(retrofitClient.create(AuthApi.class)).thenReturn(authApi);
        retrofitClientStatic = Mockito.mockStatic(RetrofitClient.class);
        retrofitClientStatic.when(() -> RetrofitClient.getInstance(application, sessionManager))
                .thenReturn(retrofitClient);
        networkStateStatic = Mockito.mockStatic(NetworkStateManager.class);
        NetworkStateManager networkState = mock(NetworkStateManager.class);
        when(networkState.isOnline()).thenReturn(true);
        networkStateStatic.when(() -> NetworkStateManager.getInstance(application))
                .thenReturn(networkState);

        AppDatabase db = mock(AppDatabase.class);
        progressDao = mock(ProgressDao.class);
        when(db.progressDao()).thenReturn(progressDao);
        //Tác vụ nền của Room chạy ngay trên luồng test
        Executor directExecutor = Runnable::run;
        when(db.getQueryExecutor()).thenReturn(directExecutor);
        when(db.getTransactionExecutor()).thenReturn(directExecutor);
        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(db);
        syncManagerStatic = Mockito.mockStatic(SyncManager.class);
        premiumManagerStatic = Mockito.mockStatic(PremiumManager.class);
        expManagerStatic = Mockito.mockStatic(ExpManager.class);
        handlerConstruction = Mockito.mockConstruction(Handler.class);
        //Mặc định không tải được hồ sơ (ngoại tuyến): đăng nhập vẫn phải vào được app
        meResult.setValue(ApiResult.offline());
        userRepositoryConstruction = Mockito.mockConstruction(UserRepository.class,
                (repository, context) -> when(repository.me()).thenReturn(meResult));

        viewModel = new AuthViewModel(application);
        when(handlerConstruction.constructed().get(0).post(Mockito.any(Runnable.class))).thenAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return true;
        });
    }

    @After
    public void tearDown() {
        userRepositoryConstruction.close();
        handlerConstruction.close();
        expManagerStatic.close();
        premiumManagerStatic.close();
        syncManagerStatic.close();
        appDatabaseStatic.close();
        networkStateStatic.close();
        retrofitClientStatic.close();
        sessionManagerStatic.close();
    }

    @Test
    public void googleSignIn_noResponse_timesOutAndUnlocksTheForm() {
        viewModel.startGoogleSignIn();
        assertTrue(viewModel.getLoading().getValue());
        Handler handler = handlerConstruction.constructed().get(0);
        ArgumentCaptor<Runnable> timeout = ArgumentCaptor.forClass(Runnable.class);
        verify(handler).postDelayed(timeout.capture(), eq(60_000L));

        timeout.getValue().run();

        assertFalse(viewModel.getLoading().getValue());
        assertEquals(Integer.valueOf(R.string.auth_error_google_failed), viewModel.getFormError().getValue());
    }

    @Test
    public void googleSignIn_cancelled_removesTheTimeout() {
        viewModel.startGoogleSignIn();
        viewModel.cancelGoogleSignIn();

        verify(handlerConstruction.constructed().get(0)).removeCallbacks(Mockito.any(Runnable.class));
        assertFalse(viewModel.getLoading().getValue());
    }

    @Test
    public void requestLogout_withUnsyncedProgress_asksFirstAndKeepsTheSession() {
        when(progressDao.getUnsyncedProgress()).thenReturn(Collections.singletonList(new UserProgressLocal()));

        viewModel.requestLogout();

        assertTrue(viewModel.getLogoutWarning().getValue());
        assertEquals(null, viewModel.getLoggedOut().getValue());
        verify(progressDao, never()).deleteAll();
    }

    @Test
    public void requestLogout_nothingUnsynced_logsOutAtOnce() {
        when(progressDao.getUnsyncedProgress()).thenReturn(Collections.emptyList());

        viewModel.requestLogout();

        assertTrue(viewModel.getLoggedOut().getValue());
        verify(progressDao).deleteAll();
    }

    @Test
    public void login_asAnotherAccountThanTheLastOne_clearsTheLeftoverDataFirst() {
        when(sessionManager.getLastUserId()).thenReturn("user-a");

        loginWithGoogleAs("user-b");

        org.mockito.InOrder order = Mockito.inOrder(progressDao, sessionManager);
        order.verify(progressDao).deleteAll();
        order.verify(sessionManager).saveTokens(Mockito.anyString(), Mockito.anyString());
        premiumManagerStatic.verify(() -> PremiumManager.setPremium(application, false));
        assertTrue(viewModel.getAuthenticated().getValue());
    }

    @Test
    public void login_asTheSameAccount_keepsTheLocalProgress() {
        when(sessionManager.getLastUserId()).thenReturn("user-a");

        loginWithGoogleAs("user-a");

        verify(progressDao, never()).deleteAll();
        assertTrue(viewModel.getAuthenticated().getValue());
    }

    @Test
    public void login_whenNoAccountEverLoggedInOnThisDevice_keepsTheLocalProgress() {
        when(sessionManager.getLastUserId()).thenReturn(null);

        loginWithGoogleAs("user-a");

        verify(progressDao, never()).deleteAll();
    }

    @Test
    public void login_asPremiumAccount_savesThePremiumFlagBeforeEnteringTheApp() {
        UserResponse me = new UserResponse();
        me.premium = true;
        meResult.setValue(ApiResult.success(me, 200));

        loginWithGoogleAs("user-a");

        premiumManagerStatic.verify(() -> PremiumManager.setPremium(application, true));
        assertTrue(viewModel.getAuthenticated().getValue());
    }

    @Test
    public void login_whenProfileCannotBeLoaded_stillEntersTheAppWithoutSettingPremium() {
        loginWithGoogleAs("user-a");

        premiumManagerStatic.verify(() -> PremiumManager.setPremium(application, true), never());
        assertTrue(viewModel.getAuthenticated().getValue());
    }

    //Backend trả đăng nhập Google thành công với access token có sub = userId
    @SuppressWarnings("unchecked")
    private void loginWithGoogleAs(String userId) {
        Call<AuthResponse> call = mock(Call.class);
        when(authApi.google(Mockito.any())).thenReturn(call);
        viewModel.loginWithGoogle("id-token");

        ArgumentCaptor<Callback<AuthResponse>> callback = ArgumentCaptor.forClass(Callback.class);
        verify(call).enqueue(callback.capture());
        AuthResponse body = new AuthResponse();
        body.accessToken = "eyJhbGciOiJIUzI1NiJ9."
                + ByteString.encodeUtf8("{\"sub\":\"" + userId + "\"}").base64Url() + ".signature";
        body.refreshToken = "refresh-token";
        callback.getValue().onResponse(call, Response.success(body));
    }
}
