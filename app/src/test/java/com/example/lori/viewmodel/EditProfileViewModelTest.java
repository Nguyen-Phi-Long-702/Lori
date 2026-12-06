package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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
import com.example.lori.data.remote.dto.UserResponse;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.UserRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

public class EditProfileViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private Application application;
    private ApiResult<UserResponse> meResult;
    private MockedConstruction<UserRepository> userRepositoryConstruction;

    private static ApiResult<UserResponse> profile(String name) {
        UserResponse user = new UserResponse();
        user.email = "lan@example.com";
        user.displayName = name;
        return ApiResult.success(user, 200);
    }

    private static <T> LiveData<ApiResult<T>> live(ApiResult<T> result) {
        return new MutableLiveData<>(result);
    }

    @Before
    public void setUp() {
        application = mock(Application.class);
        meResult = profile("Lan");
        //ViewModel gọi me() ngay trong hàm khởi tạo nên phải gán kết quả ngay lúc dựng UserRepository giả
        userRepositoryConstruction = Mockito.mockConstruction(UserRepository.class,
                (repository, context) -> when(repository.me()).thenReturn(live(meResult)));
    }

    @After
    public void tearDown() {
        userRepositoryConstruction.close();
    }

    private UserRepository repository() {
        return userRepositoryConstruction.constructed().get(0);
    }

    @Test
    public void init_loadsCurrentProfile() {
        EditProfileViewModel viewModel = new EditProfileViewModel(application);

        assertEquals("Lan", viewModel.getDisplayName().getValue());
        assertEquals("lan@example.com", viewModel.getEmail().getValue());
        assertTrue(viewModel.getLoaded().getValue());
        assertFalse(viewModel.getLoading().getValue());
    }

    @Test
    public void init_loadFails_showsErrorAndBlocksSaving() {
        meResult = ApiResult.offline();

        EditProfileViewModel viewModel = new EditProfileViewModel(application);
        viewModel.save("Tên mới");

        assertFalse(viewModel.getLoaded().getValue());
        assertEquals(Integer.valueOf(R.string.auth_error_offline), viewModel.getFormError().getValue());
        verify(repository(), never()).updateDisplayName(anyString());
    }

    @Test
    public void save_blankName_showsNameErrorAndDoesNotCallApi() {
        EditProfileViewModel viewModel = new EditProfileViewModel(application);

        viewModel.save("   ");

        assertEquals(Integer.valueOf(R.string.auth_error_name_required), viewModel.getNameError().getValue());
        verify(repository(), never()).updateDisplayName(anyString());
    }

    @Test
    public void save_validName_sendsTrimmedNameAndMarksSaved() {
        EditProfileViewModel viewModel = new EditProfileViewModel(application);
        when(repository().updateDisplayName("Lan Anh")).thenReturn(live(profile("Lan Anh")));

        viewModel.save("  Lan Anh ");

        assertTrue(viewModel.getSaved().getValue());
        assertNull(viewModel.getFormError().getValue());
    }

    @Test
    public void save_serverError_showsMessageAndStaysOnScreen() {
        EditProfileViewModel viewModel = new EditProfileViewModel(application);
        when(repository().updateDisplayName("Lan Anh")).thenReturn(live(ApiResult.<UserResponse>timeout()));

        viewModel.save("Lan Anh");

        assertFalse(viewModel.getSaved().getValue());
        assertEquals(Integer.valueOf(R.string.auth_error_timeout), viewModel.getFormError().getValue());
    }
}
