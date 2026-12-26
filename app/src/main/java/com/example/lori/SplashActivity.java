package com.example.lori;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.lori.utils.ThemeHelper;
import com.example.lori.data.local.SessionManager;

//Màn hình khởi động, hiển thị logo trước khi chuyển sang màn hình tiếp theo
public class SplashActivity extends AppCompatActivity {

    public static final String PREFS_NAME = "lori_prefs";
    public static final String KEY_IS_FIRST_LAUNCH = "is_first_launch";

    private static final long ANIM_DURATION_MS = 600L;
    private static final long HOLD_AFTER_ANIM_MS = 500L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable navigate = this::navigateNext;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applySavedNightMode(this);
        super.onCreate(savedInstanceState);
        ThemeHelper.enableEdgeToEdge(this);
        setContentView(R.layout.activity_splash);

        View root = findViewById(R.id.splashRoot);
        //Đảm bảo nội dung splash không bị che bởi các thanh hệ thống
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

    }

    @Override
    protected void onResume() {
        super.onResume();
        playLogoAnimation();
    }

    //Chạy hiệu ứng phóng to và hiện dần logo khi mở ứng dụng
    private void playLogoAnimation() {
        ImageView logo = findViewById(R.id.imgLogo);
        logo.setScaleX(0.7f);
        logo.setScaleY(0.7f);
        logo.setAlpha(0f);

        logo.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(ANIM_DURATION_MS)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> handler.postDelayed(navigate, HOLD_AFTER_ANIM_MS))
                .start();
    }

    @Override
    protected void onPause() {
        findViewById(R.id.imgLogo).animate().cancel();
        handler.removeCallbacks(navigate);
        super.onPause();
    }

    //Chọn màn hình tiếp theo: lần đầu -> giới thiệu; đã có phiên đăng nhập -> vào thẳng app; còn lại -> Đăng nhập
    private void navigateNext() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean isFirstLaunch = prefs.getBoolean(KEY_IS_FIRST_LAUNCH, true);

        Intent intent;
        if (isFirstLaunch) {
            intent = new Intent(this, OnboardingActivity.class);
        } else if (SessionManager.getInstance(this).isLoggedIn()) {
            //Chỉ kiểm tra cục bộ (có refresh token hay không) nên mở app nhanh và dùng được khi offline;
            //token hết hạn sẽ được TokenAuthenticator tự làm mới khi gọi API
            intent = new Intent(this, MainActivity.class);
        } else {
            intent = new Intent(this, AuthActivity.class);
        }
        startActivity(intent);
        finish();
    }
}