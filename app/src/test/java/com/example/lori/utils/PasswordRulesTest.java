package com.example.lori.utils;

import static org.junit.Assert.assertEquals;

import com.example.lori.R;

import org.junit.Test;

public class PasswordRulesTest {

    private static String repeat(int length) {
        return new String(new char[length]).replace('\0', 'a');
    }

    @Test
    public void validateNew_checksRequiredAndLengthLimits() {
        assertEquals(R.string.auth_error_password_required, PasswordRules.validateNew(null));
        assertEquals(R.string.auth_error_password_required, PasswordRules.validateNew(""));
        assertEquals(R.string.auth_error_password_short, PasswordRules.validateNew(repeat(7)));
        assertEquals(PasswordRules.NO_ERROR, PasswordRules.validateNew(repeat(8)));
        assertEquals(PasswordRules.NO_ERROR, PasswordRules.validateNew(repeat(72)));
        assertEquals(R.string.auth_error_password_long, PasswordRules.validateNew(repeat(73)));
    }

    @Test
    public void validateConfirm_requiresAnEqualValue() {
        assertEquals(R.string.auth_error_confirm_required, PasswordRules.validateConfirm("matkhau123", null));
        assertEquals(R.string.auth_error_confirm_required, PasswordRules.validateConfirm("matkhau123", ""));
        assertEquals(R.string.auth_error_confirm_mismatch, PasswordRules.validateConfirm("matkhau123", "matkhau124"));
        assertEquals(PasswordRules.NO_ERROR, PasswordRules.validateConfirm("matkhau123", "matkhau123"));
    }
}
