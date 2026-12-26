package com.example.lori.viewmodel;

import android.app.Application;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

import com.example.lori.R;
import com.example.lori.data.remote.dto.UserResponse;
import com.example.lori.repository.UserRepository;
import com.example.lori.data.reminder.ReminderManager;
import com.example.lori.utils.PremiumManager;
import com.example.lori.utils.SoundPreference;

//Quản lý dữ liệu và thao tác của màn hình cài đặt: tuỳ chọn lưu local, bộ nhớ đệm, thông tin ứng dụng
public class SettingsViewModel extends AndroidViewModel {

    private final java.util.concurrent.ExecutorService cacheExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private final MutableLiveData<Boolean> clearing = new MutableLiveData<>(false);
    private boolean lifetime;

    public boolean hasLifetimePlan() { return lifetime; }

    public LiveData<Boolean> getClearing() { return clearing; }

    private final MutableLiveData<String> cacheSizeLabel = new MutableLiveData<>();

    public SettingsViewModel(@NonNull Application application) {
        super(application);
        cacheExecutor.execute(this::refreshCacheSize);
    }

    public boolean isNotificationEnabled() {
        return ReminderManager.isEnabled(getApplication());
    }

    //Bật/tắt nhắc học hằng ngày (bật = lên lịch, tắt = hủy lịch)
    public void setNotificationEnabled(boolean enabled) {
        ReminderManager.setEnabled(getApplication(), enabled);
    }

    public boolean isSoundEnabled() {
        return SoundPreference.isEnabled(getApplication());
    }

    //Lưu tuỳ chọn âm thanh phát âm
    public void setSoundEnabled(boolean enabled) {
        SoundPreference.setEnabled(getApplication(), enabled);
    }

    public void clearCache() {
        if (Boolean.TRUE.equals(clearing.getValue())) return;
        clearing.setValue(true);
        cacheExecutor.execute(() -> {
            try {
                deleteDirectoryContents(getApplication().getCacheDir());
                refreshCacheSize();
            } finally {
                clearing.postValue(false);
            }
        });
    }

    @Override
    protected void onCleared() {
        cacheExecutor.shutdown();
        super.onCleared();
    }

    private void refreshCacheSize() {
        long sizeBytes = getDirectorySize(getApplication().getCacheDir());
        cacheSizeLabel.postValue(formatFileSize(sizeBytes));
    }

    //Tính tổng dung lượng của một thư mục, bao gồm các thư mục con
    private long getDirectorySize(File directory) {
        long size = 0;
        File[] files = directory != null ? directory.listFiles() : null;
        if (files == null) return 0;
        for (File file : files) {
            size += file.isDirectory() ? getDirectorySize(file) : file.length();
        }
        return size;
    }

    //Xóa toàn bộ nội dung bên trong một thư mục nhưng vẫn giữ lại thư mục gốc
    private void deleteDirectoryContents(File directory) {
        File[] files = directory != null ? directory.listFiles() : null;
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) {
                deleteDirectoryContents(file);
            }
            file.delete();
        }
    }

    //Định dạng dung lượng byte thành chuỗi dễ đọc
    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exponent = (int) (Math.log(bytes) / Math.log(1024));
        String unit = "KMGTPE".charAt(exponent - 1) + "B";
        return String.format(Locale.forLanguageTag("vi-VN"), "%.1f %s", bytes / Math.pow(1024, exponent), unit);
    }

    //Lấy tên phiên bản hiện tại của ứng dụng
    public String getAppVersionName() {
        try {
            PackageManager packageManager = getApplication().getPackageManager();
            PackageInfo packageInfo = packageManager.getPackageInfo(getApplication().getPackageName(), 0);
            return packageInfo.versionName != null ? packageInfo.versionName : "1.0";
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    //Trạng thái Premium đã biết trên máy (được cập nhật khi mua và mỗi lần SyncWorker chạy)
    public boolean isPremium() {
        return PremiumManager.isPremium(getApplication());
    }

    private final MutableLiveData<String> premiumStatus = new MutableLiveData<>();

    public LiveData<String> getPremiumStatus() {
        return premiumStatus;
    }

    public void refreshPremiumStatus() {
        Application app = getApplication();
        if (!isPremium()) {
            lifetime = false;
            premiumStatus.setValue(app.getString(R.string.settings_premium_row_status));
            return;
        }
        if (premiumStatus.getValue() == null
                || app.getString(R.string.settings_premium_row_status).equals(premiumStatus.getValue())) {
            premiumStatus.setValue(app.getString(R.string.settings_premium_row_status_active));
        }
        AccountSupport.observeOnce(new UserRepository(app).me(), result -> {
            UserResponse user = result.getData();
            if (!result.isSuccess() || user == null) return;
            PremiumManager.setPremium(app, user.premium);
            lifetime = user.premium && "LIFETIME".equals(user.premiumPlanType);
            premiumStatus.setValue(formatPremium(user));
        });
    }

    String formatPremium(UserResponse user) {
        Application app = getApplication();
        if (!user.premium) return app.getString(R.string.settings_premium_row_status);
        if ("LIFETIME".equals(user.premiumPlanType)) {
            return app.getString(R.string.premium_plan_lifetime_name);
        }
        if (user.premiumExpiresAt == null) {
            return app.getString(R.string.settings_premium_row_status_active);
        }
        int plan = "MONTHLY".equals(user.premiumPlanType) ? R.string.premium_plan_monthly_name
                : "YEARLY".equals(user.premiumPlanType) ? R.string.premium_plan_yearly_name
                : R.string.settings_premium_row_status_active;
        String label = app.getString(plan);
        // Backend trả Instant UTC, hiển thị ngày theo múi giờ trên thiết bị (kể cả API 24).
        SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            String date = new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(utc.parse(user.premiumExpiresAt));
            return app.getString(R.string.settings_premium_expiry, label, date);
        } catch (ParseException ignored) {
            return label;
        }
    }

    public LiveData<String> getCacheSizeLabel() {
        return cacheSizeLabel;
    }
}