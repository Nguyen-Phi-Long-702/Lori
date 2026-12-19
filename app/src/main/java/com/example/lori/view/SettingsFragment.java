package com.example.lori.view;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Intent;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.lori.R;
import com.example.lori.viewmodel.SettingsViewModel;
import com.example.lori.AuthActivity;
import com.example.lori.viewmodel.AuthViewModel;
import com.example.lori.PremiumPurchaseActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

//Fragment hiển thị màn hình cài đặt ứng dụng
public class SettingsFragment extends Fragment {
    private SettingsViewModel viewModel;
    private final ActivityResultLauncher<String> notificationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                viewModel.setNotificationEnabled(granted);
                if (!granted) {
                    ((MaterialSwitch) requireView().findViewById(R.id.switchNotification)).setChecked(false);
                    Toast.makeText(requireContext(), R.string.settings_notification_permission_denied, Toast.LENGTH_SHORT).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);

        view.findViewById(R.id.btnBackSettings).setOnClickListener(v ->
                Navigation.findNavController(v).navigateUp());

        //Theo prototype v7: dòng Gói Premium mở thẳng màn mua
        view.findViewById(R.id.rowPremium).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PremiumPurchaseActivity.class)));

        view.findViewById(R.id.rowEditProfile).setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_settingsFragment_to_editProfileFragment));
        view.findViewById(R.id.rowChangePassword).setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_settingsFragment_to_changePasswordFragment));

        //Đăng xuất: còn tiến trình chưa đồng bộ thì hỏi lại; đăng xuất xong về màn Đăng nhập, xóa hết các màn trước
        AuthViewModel authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        view.findViewById(R.id.rowLogout).setOnClickListener(v -> authViewModel.requestLogout());
        authViewModel.getLogoutWarning().observe(getViewLifecycleOwner(), warning -> {
            if (Boolean.TRUE.equals(warning)) {
                authViewModel.consumeLogoutWarning();
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.settings_logout_unsynced_title)
                        .setMessage(R.string.settings_logout_unsynced_message)
                        .setPositiveButton(R.string.settings_logout_unsynced_confirm,
                                (dialog, which) -> authViewModel.confirmLogout())
                        .setNegativeButton(R.string.settings_logout_unsynced_cancel, null)
                        .show();
            }
        });
        authViewModel.getLoggedOut().observe(getViewLifecycleOwner(), done -> {
            if (Boolean.TRUE.equals(done)) {
                Intent intent = new Intent(requireContext(), AuthActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
        });

        //Chỉ gắn sự kiện đổi công tắc ở đây, trạng thái hiển thị ban đầu và đồng bộ lại xử lý trong onResume()
        MaterialSwitch switchNotification = view.findViewById(R.id.switchNotification);
        switchNotification.setOnCheckedChangeListener((buttonView, isChecked) -> {
            boolean needPermission = isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED;
            if (needPermission) {
                //Chờ kết quả xin quyền rồi mới lưu trạng thái
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                viewModel.setNotificationEnabled(isChecked);
            }
        });

        MaterialSwitch switchSound = view.findViewById(R.id.switchSound);
        switchSound.setOnCheckedChangeListener((buttonView, isChecked) ->
                viewModel.setSoundEnabled(isChecked));

        MaterialSwitch switchDarkMode = view.findViewById(R.id.switchDarkMode);
        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) ->
                viewModel.setDarkModeEnabled(isChecked));

        setupCacheRow(view);
        setupAboutRow(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        //Đồng bộ lại đúng trạng thái 3 công tắc mỗi khi màn hình được hiển thị lại
        MaterialSwitch switchNotification = requireView().findViewById(R.id.switchNotification);
        switchNotification.setChecked(viewModel.isNotificationEnabled());

        MaterialSwitch switchSound = requireView().findViewById(R.id.switchSound);
        switchSound.setChecked(viewModel.isSoundEnabled());

        MaterialSwitch switchDarkMode = requireView().findViewById(R.id.switchDarkMode);
        switchDarkMode.setChecked(viewModel.isDarkModeEnabled());

        //Cập nhật trạng thái gói mỗi khi quay lại màn này (vd vừa mua xong ở PremiumPurchaseActivity)
        //Đã Premium thì dòng chỉ để xem trạng thái: không mở lại màn chọn gói
        boolean premium = viewModel.isPremium();
        TextView tvPremiumStatus = requireView().findViewById(R.id.tvPremiumStatus);
        tvPremiumStatus.setText(premium
                ? R.string.settings_premium_row_status_active
                : R.string.settings_premium_row_status);
        requireView().findViewById(R.id.rowPremium).setClickable(!premium);
        requireView().findViewById(R.id.tvPremiumChevron).setVisibility(premium ? View.INVISIBLE : View.VISIBLE);
    }

    //Hiển thị dung lượng bộ nhớ đệm hiện tại và cho phép xóa
    private void setupCacheRow(View view) {
        TextView tvCacheSize = view.findViewById(R.id.tvCacheSize);
        viewModel.getCacheSizeLabel().observe(getViewLifecycleOwner(), size ->
                tvCacheSize.setText(getString(R.string.settings_clear_cache_desc_format, size)));

        view.findViewById(R.id.rowClearCache).setOnClickListener(v -> {
            viewModel.clearCache();
            Toast.makeText(requireContext(), R.string.settings_clear_cache_done, Toast.LENGTH_SHORT).show();
        });
    }

    //Hiển thị hộp thoại thông tin phiên bản ứng dụng và hiện luôn số phiên bản trên dòng cài đặt
    private void setupAboutRow(View view) {
        String versionName = viewModel.getAppVersionName();

        TextView tvAppVersion = view.findViewById(R.id.tvAppVersion);
        tvAppVersion.setText(getString(R.string.settings_about_version_format, versionName));

        view.findViewById(R.id.rowAbout).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(getString(R.string.settings_about_title))
                        .setMessage(getString(R.string.settings_about_version_format, versionName)
                                + "\n\n" + getString(R.string.settings_about_dialog_message))
                        .setPositiveButton(R.string.settings_dialog_close, null)
                        .show());
    }
}