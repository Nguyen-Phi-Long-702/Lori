package com.example.lori.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.R;
import com.example.lori.repository.ApiResult;
import com.example.lori.repository.AuthRepository;
import com.example.lori.utils.PasswordRules;

import java.util.regex.Pattern;

//Quản lý màn Quên mật khẩu: gửi mã qua email, rồi đặt mật khẩu mới bằng mã đó
//Mọi thông báo lỗi là mã chuỗi R.string (null = không lỗi)
public class ForgotPasswordViewModel extends AndroidViewModel {

    //Kiểm tra sơ bộ (không dùng android.util.Patterns để chạy được trong unit test); Backend kiểm tra lại bằng @Email
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    //Mã đặt lại mật khẩu của Backend: đúng 6 chữ số (ResetPasswordRequest)
    private static final Pattern CODE = Pattern.compile("\\d{6}");
    //Câu "message" Backend trả khi mã sai hoặc hết hạn (PasswordResetService). Nếu Backend đổi câu chữ thì phải đổi ở đây
    private static final String INVALID_OR_EXPIRED_CODE = "Invalid or expired code";

    private final AuthRepository authRepository;

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    //true sau khi gửi mã thành công → giao diện hiện thêm các ô mã và mật khẩu mới
    private final MutableLiveData<Boolean> codeSent = new MutableLiveData<>(false);
    //true sau khi đặt lại mật khẩu thành công → giao diện báo và quay về Đăng nhập
    private final MutableLiveData<Boolean> done = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> emailError = new MutableLiveData<>();
    private final MutableLiveData<Integer> codeError = new MutableLiveData<>();
    private final MutableLiveData<Integer> newPasswordError = new MutableLiveData<>();
    private final MutableLiveData<Integer> confirmError = new MutableLiveData<>();
    private final MutableLiveData<Integer> formError = new MutableLiveData<>();

    public ForgotPasswordViewModel(@NonNull Application application) {
        super(application);
        authRepository = new AuthRepository(application);
    }

    //Bước 1 (cũng dùng để gửi lại mã)
    private long resendAfter;
    private String lastEmail;

    public int secondsUntilResend(String email) {
        if (lastEmail == null || email == null || !lastEmail.equalsIgnoreCase(email.trim())) return 0;
        long remaining = resendAfter - java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
        return (int) Math.max(0L, (remaining + 999) / 1000);
    }

    public void sendCode(String email) {
        if (secondsUntilResend(email) > 0) return;
        if (isBusy()) {
            return;
        }
        clearErrors();
        String cleanEmail = email == null ? "" : email.trim();
        if (!validateEmail(cleanEmail)) {
            return;
        }
        loading.setValue(true);
        AccountSupport.observeOnce(authRepository.forgotPassword(cleanEmail), result -> {
            if (result.isSuccess() || result.getHttpCode() == 429) {
                lastEmail = cleanEmail;
                resendAfter = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) + 60_000L;
            }
            loading.setValue(false);
            if (result.isSuccess()) {
                codeSent.setValue(true);
            } else if (result.getStatus() == ApiResult.Status.HTTP_ERROR && result.getHttpCode() == 429) {
                //Backend chỉ cho gửi lại sau 60 giây
                formError.setValue(R.string.forgot_password_error_wait);
            } else {
                formError.setValue(AccountSupport.errorOf(result));
            }
        });
    }

    //Bước 2
    public void resetPassword(String email, String code, String newPassword, String confirmPassword) {
        if (isBusy()) {
            return;
        }
        clearErrors();
        String cleanEmail = email == null ? "" : email.trim();
        String cleanCode = code == null ? "" : code.trim();

        boolean emailOk = validateEmail(cleanEmail);
        boolean codeOk = CODE.matcher(cleanCode).matches();
        if (!codeOk) {
            codeError.setValue(R.string.forgot_password_error_code_format);
        }
        int newProblem = PasswordRules.validateNew(newPassword);
        if (newProblem != PasswordRules.NO_ERROR) {
            newPasswordError.setValue(newProblem);
        }
        int confirmProblem = PasswordRules.validateConfirm(newPassword, confirmPassword);
        if (confirmProblem != PasswordRules.NO_ERROR) {
            confirmError.setValue(confirmProblem);
        }
        if (!emailOk || !codeOk || newProblem != PasswordRules.NO_ERROR || confirmProblem != PasswordRules.NO_ERROR) {
            return;
        }

        loading.setValue(true);
        AccountSupport.observeOnce(authRepository.resetPassword(cleanEmail, cleanCode, newPassword), result -> {
            loading.setValue(false);
            if (result.isSuccess()) {
                done.setValue(true);
            } else {
                formError.setValue(resetErrorOf(result));
            }
        });
    }

    @StringRes
    private static int resetErrorOf(ApiResult<?> result) {
        String message = result.getErrorMessage();
        if (result.getStatus() == ApiResult.Status.HTTP_ERROR && result.getHttpCode() == 400
                && message != null && message.startsWith(INVALID_OR_EXPIRED_CODE)) {
            return R.string.forgot_password_error_code_wrong;
        }
        return AccountSupport.errorOf(result);
    }

    private boolean validateEmail(String email) {
        if (email.isEmpty()) {
            emailError.setValue(R.string.auth_error_email_required);
            return false;
        }
        if (!EMAIL.matcher(email).matches()) {
            emailError.setValue(R.string.auth_error_email_invalid);
            return false;
        }
        return true;
    }

    private boolean isBusy() {
        return Boolean.TRUE.equals(loading.getValue());
    }

    private void clearErrors() {
        formError.setValue(null);
        emailError.setValue(null);
        codeError.setValue(null);
        newPasswordError.setValue(null);
        confirmError.setValue(null);
    }

    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<Boolean> getCodeSent() { return codeSent; }
    public LiveData<Boolean> getDone() { return done; }
    public LiveData<Integer> getEmailError() { return emailError; }
    public LiveData<Integer> getCodeError() { return codeError; }
    public LiveData<Integer> getNewPasswordError() { return newPasswordError; }
    public LiveData<Integer> getConfirmError() { return confirmError; }
    public LiveData<Integer> getFormError() { return formError; }
}
