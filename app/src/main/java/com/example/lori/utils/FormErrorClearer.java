package com.example.lori.utils;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.NonNull;

import com.google.android.material.textfield.TextInputLayout;

//Gỡ lỗi đỏ của một ô nhập ngay khi người dùng gõ lại, không phải chờ bấm gửi lần nữa
public final class FormErrorClearer {

    private FormErrorClearer() {
    }

    public static void attach(@NonNull TextInputLayout layout) {
        EditText editText = layout.getEditText();
        if (editText == null) {
            return;
        }
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (layout.getError() != null) {
                    layout.setError(null);
                }
            }
        });
    }
}
