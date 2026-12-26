package com.example.lori.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.lori.R;

//Đọc và lưu tuỳ chọn giao diện tối, dùng ở các activity khởi động để không mất lựa chọn sau khi thoát hẳn app
public final class ThemeHelper {

    private static final String PREFS_NAME = "lori_prefs";
    private static final String KEY_DARK_MODE_ENABLED = "dark_mode_enabled";

    private ThemeHelper() {
    }

    //Đọc tuỳ chọn giao diện tối đã lưu và áp dụng ngay; bắt buộc gọi trước super.onCreate() của activity
    public static void applySavedNightMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int mode = prefs.getInt("night_mode", prefs.getBoolean(KEY_DARK_MODE_ENABLED, false)
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public static void saveNightMode(Context context, int mode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putInt("night_mode", mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public static void enableEdgeToEdge(AppCompatActivity activity) {
        // Trên API 29, System UI có thể vẫn vẽ biểu tượng trắng dù đã nhận LIGHT_STATUS_BAR.
        boolean android10 = Build.VERSION.SDK_INT == Build.VERSION_CODES.Q;
        boolean lightStatusBar = !android10 && activity.getResources().getBoolean(R.bool.lori_light_status_bar);
        if (android10) {
            SystemBarStyle bars = SystemBarStyle.dark(activity.getColor(
                    activity.getResources().getBoolean(R.bool.lori_light_status_bar)
                            ? R.color.lori_navy : R.color.lori_surface));
            EdgeToEdge.enable(activity, bars, bars);
        } else {
            EdgeToEdge.enable(activity, lightStatusBar
                    ? SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    : SystemBarStyle.dark(Color.TRANSPARENT));
        }
        // Áp dụng lại sau khi AppCompat gắn nội dung vào cửa sổ.
        View decor = activity.getWindow().getDecorView();
        decor.post(() -> new WindowInsetsControllerCompat(activity.getWindow(), decor)
                .setAppearanceLightStatusBars(lightStatusBar));
    }
}