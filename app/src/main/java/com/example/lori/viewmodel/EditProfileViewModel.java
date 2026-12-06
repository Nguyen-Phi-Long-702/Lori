package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.data.remote.dto.UserResponse;
import com.example.lori.repository.UserRepository;

//Quản lý màn Chỉnh sửa hồ sơ: tải hồ sơ hiện tại (GET /api/users/me), kiểm tra tên mới rồi gửi (PUT /api/users/me)
//Mọi thông báo lỗi là mã chuỗi R.string (null = không lỗi)
public class EditProfileViewModel extends AndroidViewModel {

    //Giới hạn theo Backend (UpdateProfileRequest: displayName không rỗng, tối đa 100 ký tự)
    private static final int MAX_DISPLAY_NAME_LENGTH = 100;

    private final UserRepository userRepository;

    private final MutableLiveData<String> email = new MutableLiveData<>();
    private final MutableLiveData<String> displayName = new MutableLiveData<>();
    //true khi đã tải xong hồ sơ (chưa tải được thì chưa cho lưu)
    private final MutableLiveData<Boolean> loaded = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> nameError = new MutableLiveData<>();
    private final MutableLiveData<Integer> formError = new MutableLiveData<>();
    //true sau khi lưu thành công → giao diện báo và quay lại
    private final MutableLiveData<Boolean> saved = new MutableLiveData<>(false);

    public EditProfileViewModel(@NonNull Application application) {
        super(application);
        userRepository = new UserRepository(application);
        loadProfile();
    }

    private void loadProfile() {
        loading.setValue(true);
        AccountSupport.observeOnce(userRepository.me(), result -> {
            loading.setValue(false);
            UserResponse profile = result.getData();
            if (result.isSuccess() && profile != null) {
                email.setValue(profile.email);
                displayName.setValue(profile.displayName);
                loaded.setValue(true);
            } else {
                formError.setValue(AccountSupport.errorOf(result));
            }
        });
    }

    public void save(String name) {
        if (Boolean.TRUE.equals(loading.getValue()) || !Boolean.TRUE.equals(loaded.getValue())) {
            return;
        }
        formError.setValue(null);
        nameError.setValue(null);
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty()) {
            nameError.setValue(R.string.auth_error_name_required);
            return;
        }
        if (cleanName.length() > MAX_DISPLAY_NAME_LENGTH) {
            nameError.setValue(R.string.auth_error_name_too_long);
            return;
        }
        loading.setValue(true);
        AccountSupport.observeOnce(userRepository.updateDisplayName(cleanName), result -> {
            loading.setValue(false);
            if (result.isSuccess()) {
                saved.setValue(true);
            } else {
                formError.setValue(AccountSupport.errorOf(result));
            }
        });
    }

    public LiveData<String> getEmail() { return email; }
    public LiveData<String> getDisplayName() { return displayName; }
    public LiveData<Boolean> getLoaded() { return loaded; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<Integer> getNameError() { return nameError; }
    public LiveData<Integer> getFormError() { return formError; }
    public LiveData<Boolean> getSaved() { return saved; }
}
