package com.example.lori.viewmodel;

import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.example.lori.R;
import com.example.lori.repository.ApiResult;

//Phần dùng chung của các ViewModel tài khoản (Chỉnh sửa hồ sơ, Đổi mật khẩu, Quên mật khẩu)
final class AccountSupport {

    private AccountSupport() {
    }

    //Nghe kết quả của một lần gọi API rồi gỡ ngay (giống ImageLearningViewModel)
    static <T> void observeOnce(LiveData<ApiResult<T>> source, Observer<ApiResult<T>> callback) {
        source.observeForever(new Observer<ApiResult<T>>() {
            @Override
            public void onChanged(ApiResult<T> result) {
                source.removeObserver(this);
                callback.onChanged(result);
            }
        });
    }

    //Câu thông báo chung cho một kết quả lỗi; lỗi riêng của từng chức năng (vd sai mật khẩu hiện tại) do ViewModel đó xử lý trước
    @StringRes
    static int errorOf(ApiResult<?> result) {
        switch (result.getStatus()) {
            case OFFLINE:
                return R.string.auth_error_offline;
            case TIMEOUT:
                return R.string.auth_error_timeout;
            case NETWORK_ERROR:
                return R.string.auth_error_network;
            default:
                return errorOfHttp(result.getHttpCode());
        }
    }

    @StringRes
    private static int errorOfHttp(int httpCode) {
        switch (httpCode) {
            case 400:
                return R.string.auth_error_invalid_request;
            case 401:
                return R.string.premium_error_session_expired;
            case 403:
                return R.string.auth_error_forbidden;
            case 429:
                return R.string.auth_error_too_many_requests;
            default:
                return R.string.auth_error_server;
        }
    }
}
