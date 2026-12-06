package com.example.lori.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.example.lori.data.remote.api.AuthApi;
import com.example.lori.data.remote.dto.ForgotPasswordRequest;
import com.example.lori.data.remote.dto.ResetPasswordRequest;

//Các lời gọi /api/auth/* không cần đăng nhập (đăng nhập/đăng ký vẫn do AuthViewModel gọi trực tiếp)
public class AuthRepository extends BaseRepository {

    private final AuthApi authApi;

    public AuthRepository(Context context) {
        super(context);
        authApi = createApi(AuthApi.class);
    }

    //Gửi mã đặt lại mật khẩu qua email (POST /api/auth/forgot-password); Backend luôn trả 204 nếu hợp lệ, 429 nếu gửi lại trong 60 giây
    public LiveData<ApiResult<Void>> forgotPassword(String email) {
        return execute(authApi.forgotPassword(new ForgotPasswordRequest(email)));
    }

    //Đặt mật khẩu mới bằng mã 6 chữ số (POST /api/auth/reset-password); 400 nếu mã sai hoặc hết hạn
    public LiveData<ApiResult<Void>> resetPassword(String email, String code, String newPassword) {
        return execute(authApi.resetPassword(new ResetPasswordRequest(email, code, newPassword)));
    }
}
