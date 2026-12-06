package com.example.lori.utils;

import androidx.annotation.StringRes;

import com.example.lori.R;

//Luật kiểm tra mật khẩu MỚI (đổi / đặt lại mật khẩu), khớp Backend: tối thiểu 8 ký tự, tối đa 72
//(Backend giới hạn 72 BYTE UTF-8 nên mật khẩu có dấu vượt 72 byte vẫn do Backend trả 400)
//Các hàm trả về mã chuỗi lỗi (R.string); NO_ERROR (0) = hợp lệ
public final class PasswordRules {

    public static final int NO_ERROR = 0;
    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 72;

    private PasswordRules() {
    }

    @StringRes
    public static int validateNew(String password) {
        if (password == null || password.isEmpty()) {
            return R.string.auth_error_password_required;
        }
        if (password.length() < MIN_LENGTH) {
            return R.string.auth_error_password_short;
        }
        if (password.length() > MAX_LENGTH) {
            return R.string.auth_error_password_long;
        }
        return NO_ERROR;
    }

    @StringRes
    public static int validateConfirm(String password, String confirmPassword) {
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            return R.string.auth_error_confirm_required;
        }
        if (!confirmPassword.equals(password)) {
            return R.string.auth_error_confirm_mismatch;
        }
        return NO_ERROR;
    }
}
