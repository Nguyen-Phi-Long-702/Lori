package com.example.lori.view;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.lori.AuthActivity;
import com.example.lori.R;
import com.example.lori.utils.FormErrorClearer;
import com.example.lori.viewmodel.AuthViewModel;
import com.example.lori.viewmodel.ChangePasswordViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

//Màn Đổi mật khẩu: chỉ hiển thị và bắt sự kiện, nghiệp vụ nằm ở ChangePasswordViewModel
//Đổi thành công thì đăng xuất (Backend đã thu hồi mọi refresh token) và về màn Đăng nhập
public class ChangePasswordFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_change_password, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ChangePasswordViewModel viewModel = new ViewModelProvider(this).get(ChangePasswordViewModel.class);
        AuthViewModel authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        TextInputLayout layoutCurrent = view.findViewById(R.id.layoutCurrentPassword);
        TextInputEditText etCurrent = view.findViewById(R.id.etCurrentPassword);
        TextInputLayout layoutNew = view.findViewById(R.id.layoutNewPassword);
        TextInputEditText etNew = view.findViewById(R.id.etNewPassword);
        TextInputLayout layoutConfirm = view.findViewById(R.id.layoutConfirmNewPassword);
        TextInputEditText etConfirm = view.findViewById(R.id.etConfirmNewPassword);
        TextView tvError = view.findViewById(R.id.tvChangePasswordError);
        LinearProgressIndicator progress = view.findViewById(R.id.progressChangePassword);
        MaterialButton btnChange = view.findViewById(R.id.btnChangePassword);

        FormErrorClearer.attach(layoutCurrent);
        FormErrorClearer.attach(layoutNew);
        FormErrorClearer.attach(layoutConfirm);
        view.findViewById(R.id.btnBackChangePassword)
                .setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        Runnable submit = () -> {
            hideKeyboard(view);
            viewModel.changePassword(textOf(etCurrent), textOf(etNew), textOf(etConfirm));
        };
        btnChange.setOnClickListener(v -> submit.run());
        etConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit.run();
                return true;
            }
            return false;
        });

        viewModel.getCurrentError().observe(getViewLifecycleOwner(),
                res -> layoutCurrent.setError(res == null ? null : getString(res)));
        viewModel.getNewError().observe(getViewLifecycleOwner(),
                res -> layoutNew.setError(res == null ? null : getString(res)));
        viewModel.getConfirmError().observe(getViewLifecycleOwner(),
                res -> layoutConfirm.setError(res == null ? null : getString(res)));
        viewModel.getFormError().observe(getViewLifecycleOwner(), res -> {
            tvError.setText(res == null ? null : getString(res));
            tvError.setVisibility(res == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading -> {
            boolean busy = Boolean.TRUE.equals(loading);
            progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            btnChange.setEnabled(!busy);
        });
        viewModel.getChanged().observe(getViewLifecycleOwner(), changed -> {
            if (Boolean.TRUE.equals(changed)) {
                Toast.makeText(requireContext(), R.string.change_password_done, Toast.LENGTH_LONG).show();
                //Cùng luồng với nút Đăng xuất ở Cài đặt: còn tiến độ chưa đồng bộ thì hỏi lại trước khi xóa phiên
                authViewModel.requestLogout();
            }
        });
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
        //Đăng xuất xong: về màn Đăng nhập, xóa hết các màn trước
        authViewModel.getLoggedOut().observe(getViewLifecycleOwner(), done -> {
            if (Boolean.TRUE.equals(done)) {
                Intent intent = new Intent(requireContext(), AuthActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
        });
    }

    private static String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) requireContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
