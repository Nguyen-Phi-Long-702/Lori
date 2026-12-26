package com.example.lori;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.example.lori.utils.ContentWidth;
import com.example.lori.utils.ThemeHelper;
import com.example.lori.data.reminder.ReminderManager;
import com.example.lori.data.sync.SyncManager;
import com.example.lori.view.QuizExamAiInsightFragment;
import com.example.lori.viewmodel.NetworkViewModel;
import com.example.lori.viewmodel.QuizExamAiInsightViewModel;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //Áp dụng lại giao diện tối đã lưu, phòng trường hợp hệ điều hành khôi phục thẳng mainactivity mà không chạy lại splashactivity
        ThemeHelper.applySavedNightMode(this);
        super.onCreate(savedInstanceState);
        ThemeHelper.enableEdgeToEdge(this);
        SessionRedirect.attach(this);
        setContentView(R.layout.activity_main);
        //Đảm bảo nội dung không bị che bởi thanh trạng thái và thanh điều hướng hệ thống
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int side = ContentWidth.sidePadding(this);
            v.setPadding(systemBars.left + side, systemBars.top, systemBars.right + side, systemBars.bottom);
            return insets;
        });

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        NavController navController = navHostFragment.getNavController();

        bottomNav = findViewById(R.id.bottom_nav);
        //main đã đệm thanh hệ thống ở trên; chặn BottomNavigationView tự cộng thêm inset đó lần nữa
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insets) -> insets);
        //Đồng bộ bottomnavigationview với navcontroller
        NavigationUI.setupWithNavController(bottomNav, navController);
        bottomNav.setOnItemReselectedListener(item -> navController.popBackStack(item.getItemId(), false));

        //Bật lịch đồng bộ 30 phút/lần. Vào được MainActivity nghĩa là đã đăng nhập; gọi lại nhiều lần vẫn an toàn (chỉ có 1 lịch)
        SyncManager.schedule(this);
        ReminderManager.scheduleIfEnabled(this);

        //Banner offline: chỉ hiện khi máy mất mạng
        TextView bannerOffline = findViewById(R.id.bannerOffline);
        NetworkViewModel networkViewModel = new ViewModelProvider(this).get(NetworkViewModel.class);
        networkViewModel.getOnline().observe(this, online ->
                bannerOffline.setVisibility(Boolean.FALSE.equals(online) ? View.VISIBLE : View.GONE));

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            androidx.core.view.WindowCompat.getInsetsController(getWindow(), bottomNav)
                    .hide(WindowInsetsCompat.Type.ime());
            int destId = destination.getId();

            //Ẩn thanh điều hướng dưới ở các màn hình cần tập trung toàn màn hình hoặc đã có nút quay lại riêng
            boolean hideBottomNav = destId == R.id.flashcardFragment
                    || destId == R.id.wordDetailFragment
                    || destId == R.id.grammarDetailFragment
                    || destId == R.id.settingsFragment
                    || destId == R.id.editProfileFragment
                    || destId == R.id.changePasswordFragment
                    || destId == R.id.quizFragment
                    || destId == R.id.examResultFragment
                    || destId == R.id.examReviewFragment
                    || destId == R.id.quizExamAiInsightFragment
                    || destId == R.id.aiConversationFeedbackFragment
                    || destId == R.id.sentenceCheckFragment
                    || destId == R.id.aiChatFragment
                    || destId == R.id.aiConversationChatFragment
                    || destId == R.id.imageLearningFragment
                    || destId == R.id.myWordsFragment
                    || destId == R.id.aiExerciseFragment;
            bottomNav.setVisibility(hideBottomNav ? View.GONE : View.VISIBLE);

            //Tô sáng đúng tab cha cho các màn hình con không khớp trực tiếp với menu item nào
            int parentTabId = resolveParentTabId(destId, arguments);
            if (destId == R.id.myWordsFragment && controller.getPreviousBackStackEntry() != null) {
                parentTabId = controller.getPreviousBackStackEntry().getDestination().getId() == R.id.profileFragment
                        ? R.id.profileFragment : R.id.homeFragment;
            }
            if (parentTabId != -1) {
                bottomNav.getMenu().findItem(parentTabId).setChecked(true);
            }
        });
    }

    public void openTab(@IdRes int tabId) {
        if (bottomNav.getSelectedItemId() != tabId) {
            bottomNav.setSelectedItemId(tabId);
        }
    }

    //Ánh xạ một màn hình con về đúng tab cha của nó trên thanh điều hướng dưới
    //Trả về -1 nếu màn hình đã khớp trực tiếp với 1 tab
    private int resolveParentTabId(int destinationId, @Nullable Bundle arguments) {
        if (destinationId == R.id.wordDetailFragment && (arguments == null || arguments.getInt("topicId", -1) < 0)) {
            return R.id.dictionaryFragment;
        }
        if (destinationId == R.id.flashcardFragment
                || destinationId == R.id.wordDetailFragment
                || destinationId == R.id.grammarListFragment
                || destinationId == R.id.grammarDetailFragment
                || destinationId == R.id.quizFragment) {
            return R.id.topicListFragment;
        }
        if (destinationId == R.id.settingsFragment || destinationId == R.id.leaderboardFragment
                || destinationId == R.id.editProfileFragment || destinationId == R.id.changePasswordFragment) {
            return R.id.profileFragment;
        }
        if (destinationId == R.id.examResultFragment || destinationId == R.id.examReviewFragment) {
            return R.id.examListFragment;
        }
        if (destinationId == R.id.translateFragment) {
            return R.id.dictionaryFragment;
        }
        if (destinationId == R.id.aiTutorHomeFragment
                || destinationId == R.id.aiChatFragment
                || destinationId == R.id.aiConversationFragment
                || destinationId == R.id.aiConversationChatFragment
                || destinationId == R.id.aiConversationFeedbackFragment
                || destinationId == R.id.sentenceCheckFragment
                || destinationId == R.id.aiPersonalizedReviewFragment
                || destinationId == R.id.learningInsightFragment
                || destinationId == R.id.imageLearningFragment
                || destinationId == R.id.aiExerciseFragment) {
            return R.id.homeFragment;
        }
        //Màn phân tích AI dùng chung cho quiz (tab Học tập) và bài thi (tab Đề thi): tab cha theo argument source
        if (destinationId == R.id.quizExamAiInsightFragment) {
            boolean fromExam = arguments != null && QuizExamAiInsightViewModel.SOURCE_EXAM
                    .equals(arguments.getString(QuizExamAiInsightFragment.ARG_SOURCE));
            return fromExam ? R.id.examListFragment : R.id.topicListFragment;
        }
        return -1;
    }
}