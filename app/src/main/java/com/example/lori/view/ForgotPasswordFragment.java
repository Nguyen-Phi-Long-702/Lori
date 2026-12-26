package com.example.lori.view;

import android.content.Context;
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

import com.example.lori.R;
import com.example.lori.utils.FormErrorClearer;
import com.example.lori.viewmodel.ForgotPasswordViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

//Màn Quên mật khẩu: chỉ hiển thị và bắt sự kiện, nghiệp vụ nằm ở ForgotPasswordViewModel
public class ForgotPasswordFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_forgot_password, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ForgotPasswordViewModel viewModel = new ViewModelProvider(this).get(ForgotPasswordViewModel.class);

        TextInputLayout layoutEmail = view.findViewById(R.id.layoutForgotEmail);
        TextInputEditText etEmail = view.findViewById(R.id.etForgotEmail);
        TextView tvError = view.findViewById(R.id.tvForgotError);
        LinearProgressIndicator progress = view.findViewById(R.id.progressForgot);
        MaterialButton btnSend = view.findViewById(R.id.btnForgotSend);
        View layoutReset = view.findViewById(R.id.layoutForgotReset);
        TextInputLayout layoutCode = view.findViewById(R.id.layoutForgotCode);
        TextInputEditText etCode = view.findViewById(R.id.etForgotCode);
        TextInputLayout layoutNew = view.findViewById(R.id.layoutForgotNewPassword);
        TextInputEditText etNew = view.findViewById(R.id.etForgotNewPassword);
        TextInputLayout layoutConfirm = view.findViewById(R.id.layoutForgotConfirmPassword);
        TextInputEditText etConfirm = view.findViewById(R.id.etForgotConfirmPassword);
        MaterialButton btnReset = view.findViewById(R.id.btnForgotReset);

        FormErrorClearer.attach(layoutEmail);
        FormErrorClearer.attach(layoutCode);
        FormErrorClearer.attach(layoutNew);
        FormErrorClearer.attach(layoutConfirm);
        view.findViewById(R.id.btnBackForgotPassword)
                .setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        Runnable send = () -> {
            hideKeyboard(view);
            viewModel.sendCode(textOf(etEmail));
            FormErrorClearer.focusFirstError(layoutEmail);
        };
        btnSend.setOnClickListener(v -> send.run());
        etEmail.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                send.run();
                return true;
            }
            return false;
        });

        Runnable reset = () -> {
            hideKeyboard(view);
            viewModel.resetPassword(textOf(etEmail), textOf(etCode), textOf(etNew), textOf(etConfirm));
            FormErrorClearer.focusFirstError(layoutEmail, layoutCode, layoutNew, layoutConfirm);
        };
        btnReset.setOnClickListener(v -> reset.run());
        etConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                reset.run();
                return true;
            }
            return false;
        });

        viewModel.getEmailError().observe(getViewLifecycleOwner(),
                res -> FormErrorClearer.setError(layoutEmail, res == null ? null : getString(res)));
        viewModel.getCodeError().observe(getViewLifecycleOwner(),
                res -> FormErrorClearer.setError(layoutCode, res == null ? null : getString(res)));
        viewModel.getNewPasswordError().observe(getViewLifecycleOwner(),
                res -> FormErrorClearer.setError(layoutNew, res == null ? null : getString(res)));
        viewModel.getConfirmError().observe(getViewLifecycleOwner(),
                res -> FormErrorClearer.setError(layoutConfirm, res == null ? null : getString(res)));
        viewModel.getFormError().observe(getViewLifecycleOwner(), res -> {
            tvError.setText(res == null ? null : getString(res));
            tvError.setVisibility(res == null ? View.GONE : View.VISIBLE);
        });
        Runnable updateSend = new Runnable() {
            @Override
            public void run() {
                btnSend.removeCallbacks(this);
                int seconds = viewModel.secondsUntilResend(textOf(etEmail));
                btnSend.setEnabled(seconds == 0 && !Boolean.TRUE.equals(viewModel.getLoading().getValue()));
                if (seconds > 0) {
                    btnSend.setText(getString(R.string.forgot_password_wait_seconds, seconds));
                    btnSend.postDelayed(this, 1000L);
                } else {
                    btnSend.setText(Boolean.TRUE.equals(viewModel.getCodeSent().getValue())
                            ? R.string.forgot_password_resend_button : R.string.forgot_password_send_button);
                }
            }
        };
        TextChanges.listen(etEmail, text -> updateSend.run());
        getViewLifecycleOwner().getLifecycle().addObserver(new androidx.lifecycle.DefaultLifecycleObserver() {
            @Override
            public void onDestroy(@NonNull androidx.lifecycle.LifecycleOwner owner) {
                btnSend.removeCallbacks(updateSend);
            }
        });
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading -> {
            boolean busy = Boolean.TRUE.equals(loading);
            progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            updateSend.run();
            btnReset.setEnabled(!busy);
        });
        viewModel.getCodeSent().observe(getViewLifecycleOwner(), sent -> {
            boolean isSent = Boolean.TRUE.equals(sent);
            layoutReset.setVisibility(isSent ? View.VISIBLE : View.GONE);
            updateSend.run();
        });
        viewModel.getDone().observe(getViewLifecycleOwner(), done -> {
            if (Boolean.TRUE.equals(done)) {
                Toast.makeText(requireContext(), R.string.forgot_password_done, Toast.LENGTH_LONG).show();
                Navigation.findNavController(view).navigateUp();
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
