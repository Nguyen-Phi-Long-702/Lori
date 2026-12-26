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
import com.example.lori.viewmodel.EditProfileViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

//Màn Chỉnh sửa hồ sơ: chỉ hiển thị và bắt sự kiện, nghiệp vụ nằm ở EditProfileViewModel
public class EditProfileFragment extends Fragment {

    private EditProfileViewModel viewModel;
    private MaterialButton btnSave;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_edit_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(EditProfileViewModel.class);

        TextView tvEmail = view.findViewById(R.id.tvEditProfileEmail);
        TextInputLayout layoutName = view.findViewById(R.id.layoutEditProfileName);
        TextInputEditText etName = view.findViewById(R.id.etEditProfileName);
        TextView tvError = view.findViewById(R.id.tvEditProfileError);
        LinearProgressIndicator progress = view.findViewById(R.id.progressEditProfile);
        btnSave = view.findViewById(R.id.btnEditProfileSave);

        FormErrorClearer.attach(layoutName);
        view.findViewById(R.id.btnBackEditProfile)
                .setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        Runnable submit = () -> {
            hideKeyboard(view);
            viewModel.save(etName.getText() == null ? "" : etName.getText().toString());
        };
        btnSave.setOnClickListener(v -> submit.run());
        etName.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit.run();
                return true;
            }
            return false;
        });

        viewModel.getEmail().observe(getViewLifecycleOwner(), tvEmail::setText);
        //Chỉ điền tên khi ô còn trống, để không ghi đè phần người dùng đang gõ (vd sau khi xoay màn hình)
        viewModel.getDisplayName().observe(getViewLifecycleOwner(), name -> {
            if (savedInstanceState == null && name != null && (etName.getText() == null || etName.getText().length() == 0)) {
                etName.setText(name);
            }
        });
        viewModel.getNameError().observe(getViewLifecycleOwner(),
                res -> layoutName.setError(res == null ? null : getString(res)));
        viewModel.getFormError().observe(getViewLifecycleOwner(), res -> {
            tvError.setText(res == null ? null : getString(res));
            tvError.setVisibility(res == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading -> {
            progress.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.INVISIBLE);
            renderSaveButton();
        });
        viewModel.getLoaded().observe(getViewLifecycleOwner(), loaded -> renderSaveButton());
        viewModel.getSaved().observe(getViewLifecycleOwner(), saved -> {
            if (Boolean.TRUE.equals(saved)) {
                Toast.makeText(requireContext(), R.string.edit_profile_saved, Toast.LENGTH_SHORT).show();
                Navigation.findNavController(view).navigateUp();
            }
        });
    }

    //Chỉ cho lưu khi đã tải xong hồ sơ và không đang gửi
    private void renderSaveButton() {
        boolean busy = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        boolean loaded = Boolean.TRUE.equals(viewModel.getLoaded().getValue());
        btnSave.setEnabled(loaded && !busy);
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) requireContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
