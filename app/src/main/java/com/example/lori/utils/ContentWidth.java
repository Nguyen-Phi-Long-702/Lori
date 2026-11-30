package com.example.lori.utils;

import android.content.Context;
import android.content.res.Resources;

import com.example.lori.R;

//Trên tablet nội dung chỉ rộng tối đa content_max_width và nằm giữa màn hình; điện thoại giữ nguyên toàn bề ngang
public final class ContentWidth {

    private ContentWidth() { }

    //Lề ngang cần thêm vào mỗi bên để nội dung rộng tối đa maxPx; maxPx <= 0 nghĩa là không giới hạn
    public static int sidePadding(int screenPx, int maxPx) {
        if (maxPx <= 0 || screenPx <= maxPx) {
            return 0;
        }
        return (screenPx - maxPx) / 2;
    }

    public static int sidePadding(Context context) {
        Resources res = context.getResources();
        int screenPx = Math.round(res.getConfiguration().screenWidthDp * res.getDisplayMetrics().density);
        return sidePadding(screenPx, res.getDimensionPixelSize(R.dimen.content_max_width));
    }
}
