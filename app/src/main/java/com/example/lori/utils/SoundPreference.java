package com.example.lori.utils;

import android.content.Context;
import android.content.SharedPreferences;

//Tuỳ chọn bật/tắt giọng đọc phát âm: Cài đặt ghi, SpeechHelper đọc
public final class SoundPreference {

    private static final String PREFS_NAME = "lori_prefs";
    private static final String KEY_SOUND_ENABLED = "sound_enabled";

    private SoundPreference() {
    }

    public static boolean isEnabled(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_SOUND_ENABLED, true);
    }

    public static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SOUND_ENABLED, enabled)
                .apply();
    }
}
