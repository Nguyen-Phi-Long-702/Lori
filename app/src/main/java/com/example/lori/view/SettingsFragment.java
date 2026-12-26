package com.example.lori.view;

import com.example.lori.utils.DialogActions;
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

import androidx.appcompat.app.AppCompatDelegate;
import com.example.lori.utils.ThemeHelper;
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
                    syncSwitches(requireView());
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

        view.findViewById(R.id.rowPremium).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PremiumPurchaseActivity.class)));

        view.findViewById(R.id.rowEditProfile).setOnClickListener(v ->
                NavigationActions.open(this, R.id.action_settingsFragment_to_editProfileFragment));
        view.findViewById(R.id.rowChangePassword).setOnClickListener(v ->
                NavigationActions.open(this, R.id.action_settingsFragment_to_changePasswordFragment));

        //Đăng xuất: còn tiến trình chưa đồng bộ thì hỏi lại; đăng xuất xong về màn Đăng nhập, xóa hết các màn trước
        AuthViewModel authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        view.findViewById(R.id.rowLogout).setOnClickListener(v ->
                DialogActions.markDestructive(new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.settings_logout_prompt)
                        .setNegativeButton(R.string.settings_logout_unsynced_cancel, null)
                        .setPositiveButton(R.string.settings_logout_title, (dialog, which) -> authViewModel.requestLogout())
                        .show()));
        authViewModel.getLogoutWarning().observe(getViewLifecycleOwner(), warning -> {
            if (Boolean.TRUE.equals(warning)) {
                authViewModel.consumeLogoutWarning();
                DialogActions.markDestructive(new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.settings_logout_unsynced_title)
                        .setMessage(R.string.settings_logout_unsynced_message)
                        .setPositiveButton(R.string.settings_logout_unsynced_confirm,
                                (dialog, which) -> authViewModel.confirmLogout())
                        .setNegativeButton(R.string.settings_logout_unsynced_cancel, null)
                        .show());
            }
        });
        authViewModel.getLoggedOut().observe(getViewLifecycleOwner(), done -> {
            if (Boolean.TRUE.equals(done)) {
                Intent intent = new Intent(requireContext(), AuthActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
        });

        viewModel.getPremiumStatus().observe(getViewLifecycleOwner(), status -> {
            TextView label = view.findViewById(R.id.tvPremiumStatus);
            label.setText(status);
            boolean lifetime = viewModel.hasLifetimePlan();
            view.findViewById(R.id.rowPremium).setClickable(!lifetime);
            view.findViewById(R.id.tvPremiumChevron).setVisibility(lifetime ? View.GONE : View.VISIBLE);
        });
        for (int id : new int[]{R.id.switchNotification, R.id.switchSound}) {
            MaterialSwitch toggle = view.findViewById(id);
            View row = (View) toggle.getParent();
            row.setOnClickListener(v -> toggle.performClick());
        }
        setupCacheRow(view);
        setupAboutRow(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.refreshPremiumStatus();
        syncSwitches(requireView());
    }

    private void syncSwitches(View view) {
        MaterialSwitch switchNotification = view.findViewById(R.id.switchNotification);
        switchNotification.setOnCheckedChangeListener(null);
        switchNotification.setChecked(viewModel.isNotificationEnabled());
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
        switchSound.setOnCheckedChangeListener(null);
        switchSound.setChecked(viewModel.isSoundEnabled());
        switchSound.setOnCheckedChangeListener((buttonView, isChecked) ->
                viewModel.setSoundEnabled(isChecked));

        int[] modes = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, AppCompatDelegate.MODE_NIGHT_NO,
                AppCompatDelegate.MODE_NIGHT_YES};
        String[] labels = {getString(R.string.theme_system), getString(R.string.theme_light),
                getString(R.string.theme_dark)};
        int mode = AppCompatDelegate.getDefaultNightMode();
        int selected = mode == modes[1] ? 1 : mode == modes[2] ? 2 : 0;
        TextView theme = view.findViewById(R.id.tvThemeMode);
        theme.setText(labels[selected]);
        view.findViewById(R.id.rowTheme).setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_dark_mode_title)
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    dialog.dismiss();
                    theme.setText(labels[which]);
                    ThemeHelper.saveNightMode(requireContext(), modes[which]);
                }).show());
    }

    //Hiển thị dung lượng bộ nhớ đệm hiện tại và cho phép xóa
    private void setupCacheRow(View view) {
        TextView tvCacheSize = view.findViewById(R.id.tvCacheSize);
        viewModel.getCacheSizeLabel().observe(getViewLifecycleOwner(), size ->
                tvCacheSize.setText(getString(R.string.settings_clear_cache_desc_format, size)));

        View clear = view.findViewById(R.id.rowClearCache);
        clear.setOnClickListener(v -> viewModel.clearCache());
        viewModel.getClearing().observe(getViewLifecycleOwner(), busy -> {
            if (!busy && !clear.isEnabled()) {
                Toast.makeText(requireContext(), R.string.settings_clear_cache_done, Toast.LENGTH_SHORT).show();
            }
            clear.setEnabled(!busy);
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