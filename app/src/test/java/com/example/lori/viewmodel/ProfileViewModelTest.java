package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.dao.ProgressDao;
import com.example.lori.data.local.entity.UserProgressLocal;
import com.example.lori.data.remote.dto.UserResponse;
import com.example.lori.data.remote.dto.UserStatsResponse;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.UserRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

public class ProfileViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final MutableLiveData<List<UserProgressLocal>> studyRecords = new MutableLiveData<>();
    private MockedStatic<AppDatabase> appDatabaseStatic;
    private MockedConstruction<UserRepository> userRepositoryConstruction;
    private UserRepository userRepository;
    private ProfileViewModel viewModel;

    @Before
    public void setUp() {
        Application application = mock(Application.class);
        AppDatabase db = mock(AppDatabase.class);
        ProgressDao progressDao = mock(ProgressDao.class);
        when(db.progressDao()).thenReturn(progressDao);
        when(progressDao.getAllStudyDates()).thenReturn(studyRecords);
        appDatabaseStatic = Mockito.mockStatic(AppDatabase.class);
        appDatabaseStatic.when(() -> AppDatabase.getInstance(application)).thenReturn(db);
        userRepositoryConstruction = Mockito.mockConstruction(UserRepository.class);

        viewModel = new ProfileViewModel(application);
        userRepository = userRepositoryConstruction.constructed().get(0);
        //Mặc định ngoại tuyến: Backend không trả được gì
        when(userRepository.stats()).thenReturn(statsLive(ApiResult.offline()));
        when(userRepository.me()).thenReturn(meLive(ApiResult.offline()));
        viewModel.getCurrentStreak().observeForever(streak -> { });
        viewModel.getBestStreak().observeForever(streak -> { });
    }

    @After
    public void tearDown() {
        userRepositoryConstruction.close();
        appDatabaseStatic.close();
    }

    @Test
    public void offline_usesTheStreakCountedOnThePhone() {
        studyRecords.setValue(Arrays.asList(studiedDaysAgo(0), studiedDaysAgo(1)));

        viewModel.refresh();

        assertEquals(Integer.valueOf(2), viewModel.getCurrentStreak().getValue());
        assertEquals(Integer.valueOf(2), viewModel.getBestStreak().getValue());
    }

    @Test
    public void backendNumbers_replaceThePhoneNumbers() {
        studyRecords.setValue(Collections.singletonList(studiedDaysAgo(0)));
        when(userRepository.stats()).thenReturn(statsLive(ApiResult.success(stats(5, 9), 200)));

        viewModel.refresh();

        assertEquals(Integer.valueOf(5), viewModel.getCurrentStreak().getValue());
        assertEquals(Integer.valueOf(9), viewModel.getBestStreak().getValue());
    }

    @Test
    public void afterBackendNumbers_aLocalChangeDoesNotOverwriteThem() {
        studyRecords.setValue(Collections.singletonList(studiedDaysAgo(0)));
        when(userRepository.stats()).thenReturn(statsLive(ApiResult.success(stats(5, 9), 200)));
        viewModel.refresh();

        studyRecords.setValue(Arrays.asList(studiedDaysAgo(0), studiedDaysAgo(1), studiedDaysAgo(2)));

        assertEquals(Integer.valueOf(5), viewModel.getCurrentStreak().getValue());
        assertEquals(Integer.valueOf(9), viewModel.getBestStreak().getValue());
    }

    @Test
    public void backendFailure_keepsThePhoneNumbers() {
        studyRecords.setValue(Collections.singletonList(studiedDaysAgo(0)));
        when(userRepository.stats()).thenReturn(statsLive(ApiResult.httpError(500, "lỗi")));

        viewModel.refresh();

        assertEquals(Integer.valueOf(1), viewModel.getCurrentStreak().getValue());
        assertEquals(Integer.valueOf(1), viewModel.getBestStreak().getValue());
    }

    @Test
    public void displayName_comesFromTheProfile() {
        UserResponse profile = new UserResponse();
        profile.displayName = "Lan";
        when(userRepository.me()).thenReturn(meLive(ApiResult.success(profile, 200)));

        viewModel.refresh();

        assertEquals("Lan", viewModel.getDisplayName().getValue());
    }

    private static LiveData<ApiResult<UserStatsResponse>> statsLive(ApiResult<UserStatsResponse> result) {
        return new MutableLiveData<>(result);
    }

    private static LiveData<ApiResult<UserResponse>> meLive(ApiResult<UserResponse> result) {
        return new MutableLiveData<>(result);
    }

    private static UserStatsResponse stats(int current, int longest) {
        UserStatsResponse stats = new UserStatsResponse();
        stats.currentStreak = current;
        stats.longestStreak = longest;
        return stats;
    }

    private static UserProgressLocal studiedDaysAgo(int daysAgo) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, -daysAgo);
        UserProgressLocal progress = new UserProgressLocal();
        progress.lastStudiedAt = calendar.getTime();
        return progress;
    }
}
