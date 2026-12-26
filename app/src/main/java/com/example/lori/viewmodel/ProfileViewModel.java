package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.lori.data.local.AppDatabase;
import com.example.lori.data.local.entity.UserProgressLocal;
import com.example.lori.data.remote.dto.UserStatsResponse;
import com.example.lori.repository.UserRepository;
import com.example.lori.utils.PremiumManager;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

//Quản lý dữ liệu lịch streak học tập hiển thị trên profilefragment
public class ProfileViewModel extends AndroidViewModel {

    //Đại diện một ô trong lưới 30 ngày: ngày thật và đã học hay chưa
    public static class StreakDay {
        public final Date date;
        public final boolean studied;

        public StreakDay(Date date, boolean studied) {
            this.date = date;
            this.studied = studied;
        }
    }

    private final UserRepository userRepository;
    private final MediatorLiveData<List<StreakDay>> streakGrid = new MediatorLiveData<>();
    private static final java.util.TimeZone STUDY_ZONE = java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private final MediatorLiveData<Integer> currentStreak = new MediatorLiveData<>();
    private final MediatorLiveData<Integer> bestStreak = new MediatorLiveData<>();
    //Streak do Backend tính (cùng nguồn với Trang chủ); null = chưa tải được (chưa gọi hoặc ngoại tuyến)
    private final MutableLiveData<UserStatsResponse> stats = new MutableLiveData<>();
    //Tên hiển thị của tài khoản; null = chưa biết (giao diện giữ lời chào chung)
    private String avatarUrl;

    public String getAvatarUrl() { return avatarUrl; }

    private final MutableLiveData<String> displayName = new MutableLiveData<>();

    public ProfileViewModel(@NonNull Application application) {
        super(application);
        AppDatabase db = AppDatabase.getInstance(application);
        userRepository = new UserRepository(application);
        LiveData<List<UserProgressLocal>> studyRecords = db.progressDao().getAllStudyDates();

        streakGrid.addSource(studyRecords, records -> {
            if (stats.getValue() == null || stats.getValue().recentStudyDates == null) {
                streakGrid.setValue(buildStreakGrid(toStudiedDaySet(records)));
            }
        });
        streakGrid.addSource(stats, remote -> {
            if (remote.recentStudyDates != null) {
                streakGrid.setValue(buildStreakGrid(new HashSet<>(remote.recentStudyDates)));
            }
        });
        LiveData<Integer> localCurrent = Transformations.map(studyRecords, this::calculateCurrentStreak);
        LiveData<Integer> localBest = Transformations.map(studyRecords, this::calculateBestStreak);

        //Có số của Backend thì dùng (tính cả ngày nộp đề, giống Trang chủ); chưa có thì dùng số tính trên máy
        currentStreak.addSource(localCurrent, local -> {
            if (stats.getValue() == null) currentStreak.setValue(local);
        });
        currentStreak.addSource(stats, remote -> currentStreak.setValue(remote.currentStreak));
        bestStreak.addSource(localBest, local -> {
            if (stats.getValue() == null) bestStreak.setValue(local);
        });
        bestStreak.addSource(stats, remote -> bestStreak.setValue(remote.longestStreak));
    }

    //Gọi mỗi khi màn Hồ sơ hiện lên. Lỗi (ngoại tuyến, hết thời gian chờ...) thì giữ số tính trên máy và lời chào chung
    public void refresh() {
        AccountSupport.observeOnce(userRepository.stats(), result -> {
            if (result.isSuccess() && result.getData() != null) {
                stats.setValue(result.getData());
            }
        });
        AccountSupport.observeOnce(userRepository.me(), result -> {
            if (result.isSuccess() && result.getData() != null) {
                avatarUrl = result.getData().avatarUrl;
                displayName.setValue(result.getData().displayName);
            } else if (displayName.getValue() == null) {
                displayName.setValue(null);
            }
        });
    }

    //Trạng thái Premium đã biết trên máy (cập nhật khi mua và mỗi lần SyncWorker chạy)
    public boolean isPremium() {
        return PremiumManager.isPremium(getApplication());
    }

    //Gom các bản ghi tiến độ về tập hợp những ngày (định dạng yyyy-mm-dd) có hoạt động học
    private Set<String> toStudiedDaySet(List<UserProgressLocal> records) {
        Set<String> days = new HashSet<>();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(STUDY_ZONE);
        if (records != null) {
            for (UserProgressLocal record : records) {
                if (record.lastStudiedAt != null) {
                    days.add(format.format(record.lastStudiedAt));
                }
            }
        }
        return days;
    }

    //Dựng lưới 30 ngày gần nhất (kể cả hôm nay) để hiển thị trên màn hình hồ sơ
    private List<StreakDay> buildStreakGrid(Set<String> studiedDays) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(STUDY_ZONE);
        List<StreakDay> grid = new ArrayList<>();
        Calendar calendar = Calendar.getInstance(STUDY_ZONE);
        calendar.add(Calendar.DAY_OF_YEAR, -29);
        for (int i = 0; i < 30; i++) {
            boolean studied = studiedDays.contains(format.format(calendar.getTime()));
            grid.add(new StreakDay(calendar.getTime(), studied));
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }
        return grid;
    }

    //Tính số ngày học liên tiếp tính đến hôm nay, dừng lại khi gặp ngày trống đầu tiên
    private int calculateCurrentStreak(List<UserProgressLocal> records) {
        Set<String> studiedDays = toStudiedDaySet(records);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(STUDY_ZONE);
        Calendar calendar = Calendar.getInstance(STUDY_ZONE);
        if (!studiedDays.contains(format.format(calendar.getTime()))) {
            calendar.add(Calendar.DAY_OF_YEAR, -1);
        }
        int streak = 0;
        while (studiedDays.contains(format.format(calendar.getTime()))) {
            streak++;
            calendar.add(Calendar.DAY_OF_YEAR, -1);
        }
        return streak;
    }

    //Tính chuỗi ngày học liên tiếp dài nhất từng đạt được, không giới hạn trong 30 ngày
    private int calculateBestStreak(List<UserProgressLocal> records) {
        Set<String> studiedDays = toStudiedDaySet(records);
        List<String> sortedDays = new ArrayList<>(studiedDays);
        Collections.sort(sortedDays);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(STUDY_ZONE);

        int best = 0;
        int current = 0;
        Calendar previous = null;
        for (String day : sortedDays) {
            try {
                Calendar calendarDay = Calendar.getInstance(STUDY_ZONE);
                calendarDay.setTime(format.parse(day));
                if (previous != null) {
                    Calendar expected = (Calendar) previous.clone();
                    expected.add(Calendar.DAY_OF_YEAR, 1);
                    current = isSameDay(expected, calendarDay) ? current + 1 : 1;
                } else {
                    current = 1;
                }
                best = Math.max(best, current);
                previous = calendarDay;
            } catch (ParseException e) {
                //Bỏ qua bản ghi ngày không hợp lệ, không nên xảy ra vì ngày được tự sinh bởi định dạng cố định
            }
        }
        return best;
    }

    private boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    public LiveData<List<StreakDay>> getStreakGrid() { return streakGrid; }
    public LiveData<Integer> getCurrentStreak() { return currentStreak; }
    public LiveData<Integer> getBestStreak() { return bestStreak; }
    public LiveData<String> getDisplayName() { return displayName; }
}
