package com.example.lori.utils;

import android.view.View;

//Hiệu ứng nhỏ dùng chung cho giao diện
public final class ViewAnimations {

    private static final long FADE_IN_DURATION_MS = 200;

    private ViewAnimations() { }

    //Hiện view với hiệu ứng mờ dần; ẩn thì ẩn ngay. Đã hiện sẵn thì giữ nguyên để LiveData phát lại không chạy lại hiệu ứng
    public static void setVisibleWithFade(View view, boolean visible) {
        if (!visible) {
            view.animate().cancel();
            view.setVisibility(View.GONE);
            return;
        }
        if (view.getVisibility() == View.VISIBLE) {
            return;
        }
        view.setAlpha(0f);
        view.setVisibility(View.VISIBLE);
        view.animate().alpha(1f).setDuration(FADE_IN_DURATION_MS).start();
    }
}
