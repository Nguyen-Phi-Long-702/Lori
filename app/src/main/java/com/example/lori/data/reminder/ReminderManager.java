package com.example.lori.data.reminder;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

//Nhắc học mỗi ngày lúc 20:00: Cài đặt bật/tắt, ReminderWorker gửi thông báo
public final class ReminderManager {

    private static final String PREFS_NAME = "lori_prefs";
    private static final String KEY_ENABLED = "notification_enabled";
    private static final String WORK_NAME = "lori_study_reminder";
    private static final int REMINDER_HOUR = 20;

    private ReminderManager() {
    }

    //Mặc định tắt: bật phải đi qua bước xin quyền thông báo ở Cài đặt
    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (enabled) {
            schedule(context);
        } else {
            WorkManager.getInstance(context.getApplicationContext()).cancelUniqueWork(WORK_NAME);
        }
    }

    //Gọi mỗi lần mở app: đang bật thì bảo đảm lịch còn (KEEP nên không đẩy lại giờ chạy đã đặt)
    public static void scheduleIfEnabled(Context context) {
        if (isEnabled(context)) {
            schedule(context);
        }
    }

    private static void schedule(Context context) {
        //shortcut: lặp 24 giờ tính từ lần chạy đầu nên có thể lệch vài phút (Doze), nếu cần đúng giờ tuyệt đối thì chuyển sang AlarmManager
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(ReminderWorker.class, 24, TimeUnit.HOURS)
                .setInitialDelay(millisUntilNext(REMINDER_HOUR, System.currentTimeMillis()), TimeUnit.MILLISECONDS)
                .build();
        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    //Số mili giây từ nowMillis tới lần kế tiếp đồng hồ chỉ hour:00 (đúng hour:00 thì tính sang ngày mai)
    static long millisUntilNext(int hour, long nowMillis) {
        Calendar next = Calendar.getInstance();
        next.setTimeInMillis(nowMillis);
        next.set(Calendar.HOUR_OF_DAY, hour);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= nowMillis) {
            next.add(Calendar.DAY_OF_MONTH, 1);
        }
        return next.getTimeInMillis() - nowMillis;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
