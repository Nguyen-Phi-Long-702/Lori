package com.example.lori.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.lori.MainActivity;
import com.example.lori.R;
import com.example.lori.utils.ExpFormatter;
import com.example.lori.viewmodel.HomeViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

//Fragment hiển thị tổng quan tiến độ, EXP, cấp độ, streak và dữ liệu học tập
public class HomeFragment extends Fragment {

    private static final int MIN_BAR_PERCENT = 3;

    //Hiệu ứng "+XX EXP": bật lên → giữ → bay lên và mờ dần
    private static final long EXP_POP_DURATION_MS = 350;
    private static final long EXP_HOLD_DURATION_MS = 900;
    private static final long EXP_LEAVE_DURATION_MS = 500;
    private static final float EXP_FLOAT_DISTANCE_DP = 20;

    //Nhấn Back lần thứ hai trong khoảng này thì thoát app
    private static final long BACK_EXIT_WINDOW_MS = 2000;
    private long lastBackPressedAt;

    private HomeViewModel viewModel;
    private TextView tvExpGain;
    @Nullable
    private AnimatorSet expGainAnimator;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        long now = SystemClock.elapsedRealtime();
                        if (now - lastBackPressedAt <= BACK_EXIT_WINDOW_MS) {
                            requireActivity().finish();
                        } else {
                            lastBackPressedAt = now;
                            Toast.makeText(requireContext(), R.string.home_back_exit_hint, Toast.LENGTH_SHORT).show();
                        }
                    }
                });

        TextView tvTopicCount = view.findViewById(R.id.tvTopicCount);
        TextView tvWordCount = view.findViewById(R.id.tvWordCount);
        TextView tvLessonCount = view.findViewById(R.id.tvLessonCount);
        TextView tvTotalExp = view.findViewById(R.id.tvTotalExp);
        TextView tvLevelBadge = view.findViewById(R.id.tvLevelBadge);
        TextView tvStreak = view.findViewById(R.id.tvStreak);
        tvExpGain = view.findViewById(R.id.tvExpGain);
        LinearProgressIndicator progressStudy = view.findViewById(R.id.progressStudy);
        TextView tvProgressTitle = view.findViewById(R.id.tvProgressTitle);
        TextView tvProgressSubtitle = view.findViewById(R.id.tvProgressSubtitle);
        MaterialButton btnStartLearning = view.findViewById(R.id.btnStartLearning);
        view.findViewById(R.id.btnHomeLookup).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openTab(R.id.dictionaryFragment));
        View cardAiTutor = view.findViewById(R.id.cardAiTutor);
        View layoutProgress = view.findViewById(R.id.layoutProgress);

        //Quan sát số lượng chủ đề và cập nhật giao diện khi dữ liệu thay đổi
        viewModel.getTopicCount().observe(getViewLifecycleOwner(),
                count -> tvTopicCount.setText(ExpFormatter.format(count)));
        //Quan sát số lượng từ vựng và cập nhật giao diện khi dữ liệu thay đổi
        viewModel.getWordCount().observe(getViewLifecycleOwner(),
                count -> tvWordCount.setText(ExpFormatter.format(count)));
        //Quan sát số lượng bài học ngữ pháp và cập nhật giao diện khi dữ liệu thay đổi
        viewModel.getLessonCount().observe(getViewLifecycleOwner(),
                count -> tvLessonCount.setText(ExpFormatter.format(count)));
        //Quan sát tổng EXP, cấp độ và streak lấy từ Backend
        viewModel.getStats().observe(getViewLifecycleOwner(), stats -> {
            tvTotalExp.setText(getString(R.string.home_exp_format, ExpFormatter.format(stats.totalExp)));
            tvLevelBadge.setText(getString(R.string.home_level_format, stats.level));
            tvStreak.setText(getString(R.string.home_streak_format, stats.currentStreak));
        });
        //EXP vừa tăng: chạy animation một lần rồi báo ViewModel đã xử lý
        View syncing = view.findViewById(R.id.tvHomeSyncing);
        viewModel.getSyncing().observe(getViewLifecycleOwner(), busy ->
                syncing.setVisibility(Boolean.TRUE.equals(busy) ? View.VISIBLE : View.GONE));
        viewModel.getExpGain().observe(getViewLifecycleOwner(), gain -> {
            if (gain != null) {
                playExpGain(gain);
                viewModel.consumeExpGain();
            }
        });
        //Đã có mục hoàn thành thì thẻ chuyển sang "Tiếp tục học" kèm % tiến độ
        viewModel.getStudyPercent().observe(getViewLifecycleOwner(), percent -> {
            view.findViewById(R.id.homeLoading).setVisibility(View.GONE);
            view.findViewById(R.id.homeCounts).setVisibility(View.VISIBLE);
            layoutProgress.setVisibility(View.VISIBLE);
            boolean started = percent != null && percent > 0;
            tvProgressTitle.setText(started ? R.string.home_progress_title_started : R.string.home_progress_title);
            tvProgressSubtitle.setText(started
                    ? getString(R.string.home_progress_subtitle_format, percent)
                    : getString(R.string.home_progress_subtitle));
            //Khi phần tô ngắn hơn hai đầu bo tròn, chỉ hiện phần trăm trong phụ đề.
            progressStudy.setVisibility(started && percent >= MIN_BAR_PERCENT ? View.VISIBLE : View.GONE);
            progressStudy.setProgressCompat(started ? percent : 0, true);
            //Nút mở danh sách chủ đề/bài học để chọn bài tiếp, không tự nhảy vào bài đang học dở nên không ghi "Bắt đầu" khi đã có tiến độ
            btnStartLearning.setText(started ? R.string.home_cta_button_started : R.string.home_cta_button);
        });

        //Chuyển đến danh sách chủ đề để bắt đầu học
        btnStartLearning.setOnClickListener(v ->
                ((MainActivity) requireActivity()).openTab(R.id.topicListFragment));

        //Premium: mở AI Tutor Home; Free: mở dialog nâng cấp (giống cách QuizFragment gác tính năng Premium)
        cardAiTutor.setOnClickListener(v -> {
            if (viewModel.isPremium()) {
                Navigation.findNavController(v).navigate(R.id.action_homeFragment_to_aiTutorHomeFragment);
            } else {
                PremiumPromptDialog.newInstance(getString(R.string.ai_tutor_feature_name))
                        .show(getChildFragmentManager(), "premium_prompt");
            }
        });
    }

    //Mỗi lần Home hiện lên (kể cả quay lại sau khi học) đều làm mới EXP và streak
    @Override
    public void onStart() {
        super.onStart();
        boolean premium = viewModel.isPremium();
        requireView().findViewById(R.id.badgeAiTutor).setVisibility(premium ? View.GONE : View.VISIBLE);
        requireView().findViewById(R.id.arrowAiTutor).setVisibility(premium ? View.VISIBLE : View.GONE);
        viewModel.refresh();
    }

    @Override
    public void onDestroyView() {
        if (expGainAnimator != null) {
            expGainAnimator.cancel();
            expGainAnimator = null;
        }
        super.onDestroyView();
    }

    //Animation "+XX EXP": phóng to có nảy → giữ một lát → bay lên và mờ dần
    private void playExpGain(long gain) {
        //Hủy lượt đang chạy trước (hàm kết thúc của nó sẽ ẩn nhãn), rồi mới đặt nhãn cho lượt mới
        if (expGainAnimator != null) {
            expGainAnimator.cancel();
        }
        tvExpGain.setText(getString(R.string.home_exp_gain_format, ExpFormatter.format(gain)));
        tvExpGain.setVisibility(View.VISIBLE);

        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(tvExpGain, View.ALPHA, 0f, 1f);
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(tvExpGain, View.SCALE_X, 0.5f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(tvExpGain, View.SCALE_Y, 0.5f, 1f);
        scaleX.setInterpolator(new OvershootInterpolator());
        scaleY.setInterpolator(new OvershootInterpolator());
        AnimatorSet pop = new AnimatorSet();
        pop.playTogether(fadeIn, scaleX, scaleY);
        pop.setDuration(EXP_POP_DURATION_MS);

        float distance = EXP_FLOAT_DISTANCE_DP * getResources().getDisplayMetrics().density;
        ObjectAnimator rise = ObjectAnimator.ofFloat(tvExpGain, View.TRANSLATION_Y, 0f, -distance);
        ObjectAnimator fadeOut = ObjectAnimator.ofFloat(tvExpGain, View.ALPHA, 1f, 0f);
        AnimatorSet leave = new AnimatorSet();
        leave.playTogether(rise, fadeOut);
        leave.setStartDelay(EXP_HOLD_DURATION_MS);
        leave.setDuration(EXP_LEAVE_DURATION_MS);

        AnimatorSet all = new AnimatorSet();
        all.playSequentially(pop, leave);
        all.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                //Chạy hết hoặc bị hủy đều trả nhãn về trạng thái ẩn ban đầu
                tvExpGain.setVisibility(View.GONE);
                tvExpGain.setTranslationY(0f);
            }
        });
        expGainAnimator = all;
        all.start();
    }
}