package com.example.lori.view;

import android.os.Bundle;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.PremiumPurchaseActivity;
import com.example.lori.viewmodel.ProfileViewModel;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

//Fragment hiển thị màn hình hồ sơ người dùng: avatar và lịch streak học tập
public class ProfileFragment extends Fragment {

    private ProfileViewModel viewModel;
    private StreakDayAdapter streakAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);

        TextView tvCurrentStreak = view.findViewById(R.id.tvCurrentStreak);
        TextView tvBestStreak = view.findViewById(R.id.tvBestStreak);
        TextView tvGreeting = view.findViewById(R.id.tvProfileGreeting);
        RecyclerView rvStreakGrid = view.findViewById(R.id.rvStreakGrid);
        view.findViewById(R.id.cardMyWords).setOnClickListener(v ->
                NavigationActions.open(this, R.id.action_profileFragment_to_myWordsFragment));
        MaterialCardView cardPremiumBanner = view.findViewById(R.id.cardPremiumBanner);
        View btnOpenSettings = view.findViewById(R.id.btnOpenSettings);

        rvStreakGrid.setLayoutManager(new GridLayoutManager(requireContext(), 7));
        streakAdapter = new StreakDayAdapter();
        rvStreakGrid.setAdapter(streakAdapter);

        view.findViewById(R.id.swatchStudyOn).setSelected(true);
        TextView period = view.findViewById(R.id.tvStudyPeriod);
        viewModel.getStreakGrid().observe(getViewLifecycleOwner(), days -> {
            streakAdapter.setDays(days);
            if (days == null || days.isEmpty()) return;
            view.findViewById(R.id.tvStudyLoading).setVisibility(View.GONE);
            SimpleDateFormat format = new SimpleDateFormat("dd/MM", Locale.getDefault());
            format.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            period.setText(getString(R.string.profile_study_period,
                    format.format(days.get(0).date), format.format(days.get(days.size() - 1).date)));
        });
        viewModel.getCurrentStreak().observe(getViewLifecycleOwner(), streak -> {
            tvCurrentStreak.setText(String.valueOf(streak));
            tvCurrentStreak.setVisibility(View.VISIBLE);
        });
        viewModel.getBestStreak().observe(getViewLifecycleOwner(), streak -> {
            tvBestStreak.setText(String.valueOf(streak));
            tvBestStreak.setVisibility(View.VISIBLE);
        });
        //Có tên tài khoản thì chào theo tên; chưa có (ngoại tuyến) thì giữ lời chào chung
        AvatarView avatar = view.findViewById(R.id.profileAvatar);
        avatar.setVisibility(View.INVISIBLE);
        viewModel.getDisplayName().observe(getViewLifecycleOwner(), name -> {
            avatar.bind(name, viewModel.getAvatarUrl());
            avatar.setVisibility(View.VISIBLE);
        });
        viewModel.getDisplayName().observe(getViewLifecycleOwner(), name -> tvGreeting.setText(
                name == null || name.trim().isEmpty()
                        ? getString(R.string.profile_greeting)
                        : getString(R.string.profile_greeting_name_format, name.trim())));

        //Banner Premium mở thẳng màn mua
        cardPremiumBanner.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PremiumPurchaseActivity.class)));

        //Mở màn Bảng xếp hạng. Chỉ chuyển khi đang đứng ở màn Hồ sơ: chạm nhanh hai lần sẽ không chuyển lần hai (action không còn hợp lệ từ màn khác sẽ làm app văng)
        view.findViewById(R.id.cardLeaderboard).setOnClickListener(v -> {
            NavController navController = Navigation.findNavController(v);
            NavDestination current = navController.getCurrentDestination();
            if (current != null && current.getId() == R.id.profileFragment) {
                navController.navigate(R.id.action_profileFragment_to_leaderboardFragment);
            }
        });

        btnOpenSettings.setOnClickListener(v ->
                NavigationActions.open(this, R.id.action_profileFragment_to_settingsFragment));
    }

    //Mỗi lần Hồ sơ hiện lên (kể cả quay lại từ Cài đặt) đều lấy lại streak và tên từ Backend, giống Trang chủ
    @Override
    public void onStart() {
        super.onStart();
        viewModel.refresh();
    }

    //Quay lại từ màn mua gói thì ẩn banner mời mua nếu đã Premium
    @Override
    public void onResume() {
        super.onResume();
        boolean premium = viewModel.isPremium();
        requireView().findViewById(R.id.cardPremiumBanner).setVisibility(premium ? View.GONE : View.VISIBLE);
        requireView().findViewById(R.id.profilePremiumBadge).setVisibility(premium ? View.VISIBLE : View.GONE);
    }
}