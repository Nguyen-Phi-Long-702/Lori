package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.data.local.SessionManager;
import com.example.lori.data.sync.SyncManager;
import com.example.lori.utils.PremiumManager;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.UserRepository;
import com.example.lori.utils.PasswordRules;

//Quản lý màn Đổi mật khẩu: kiểm tra dữ liệu nhập rồi gửi (PUT /api/users/me/password)
//Mọi thông báo lỗi là mã chuỗi R.string (null = không lỗi)
public class ChangePasswordViewModel extends AndroidViewModel {

    //Câu "message" Backend trả cho hai trường hợp 400 riêng (UserService.changePassword). Nếu Backend đổi câu chữ thì phải đổi ở đây
    private static final String WRONG_CURRENT_PASSWORD = "Current password is incorrect";
    private static final String NO_PASSWORD_YET = "This account has no password yet";

    private final UserRepository userRepository;

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    //true sau khi đổi thành công → giao diện đăng xuất và về màn Đăng nhập (Backend đã thu hồi mọi refresh token)
    private final MutableLiveData<Boolean> changed = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> currentError = new MutableLiveData<>();
    private final MutableLiveData<Integer> newError = new MutableLiveData<>();
    private final MutableLiveData<Integer> confirmError = new MutableLiveData<>();
    private final MutableLiveData<Integer> formError = new MutableLiveData<>();

    public ChangePasswordViewModel(@NonNull Application application) {
        super(application);
        userRepository = new UserRepository(application);
    }

    public void changePassword(String currentPassword, String newPassword, String confirmPassword) {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        formError.setValue(null);
        currentError.setValue(null);
        newError.setValue(null);
        confirmError.setValue(null);

        boolean currentOk = currentPassword != null && !currentPassword.isEmpty();
        if (!currentOk) {
            currentError.setValue(R.string.auth_error_password_required);
        }
        int newProblem = PasswordRules.validateNew(newPassword);
        if (newProblem != PasswordRules.NO_ERROR) {
            newError.setValue(newProblem);
        }
        int confirmProblem = PasswordRules.validateConfirm(newPassword, confirmPassword);
        if (confirmProblem != PasswordRules.NO_ERROR) {
            confirmError.setValue(confirmProblem);
        }
        if (!currentOk || newProblem != PasswordRules.NO_ERROR || confirmProblem != PasswordRules.NO_ERROR) {
            return;
        }

        loading.setValue(true);
        AccountSupport.observeOnce(userRepository.changePassword(currentPassword, newPassword), result -> {
            loading.setValue(false);
            if (result.isSuccess()) {
                // Token đã bị thu hồi. Giữ tiến độ chờ đồng bộ khi đăng nhập lại cùng tài khoản.
                SessionManager.getInstance(getApplication()).clear();
                SyncManager.cancel(getApplication());
                PremiumManager.setPremium(getApplication(), false);
                changed.setValue(true);
            } else if (isBadRequest(result, WRONG_CURRENT_PASSWORD)) {
                currentError.setValue(R.string.change_password_error_wrong_current);
            } else {
                formError.setValue(errorOf(result));
            }
        });
    }

    private static boolean isBadRequest(ApiResult<?> result, String messagePrefix) {
        String message = result.getErrorMessage();
        return result.getStatus() == ApiResult.Status.HTTP_ERROR && result.getHttpCode() == 400
                && message != null && message.startsWith(messagePrefix);
    }

    @StringRes
    private static int errorOf(ApiResult<?> result) {
        return isBadRequest(result, NO_PASSWORD_YET)
                ? R.string.change_password_error_no_password
                : AccountSupport.errorOf(result);
    }

    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<Boolean> getChanged() { return changed; }
    public LiveData<Integer> getCurrentError() { return currentError; }
    public LiveData<Integer> getNewError() { return newError; }
    public LiveData<Integer> getConfirmError() { return confirmError; }
    public LiveData<Integer> getFormError() { return formError; }
}
