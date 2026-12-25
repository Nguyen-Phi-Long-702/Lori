package com.example.lori.view;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;

import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LiveData;

final class InputAction {

    private InputAction() {
    }

    static void bind(LifecycleOwner owner, EditText input, View action, LiveData<Boolean> available) {
        Runnable update = () -> action.setEnabled(canSubmit(available.getValue(), input.getText()));
        available.observe(owner, value -> update.run());
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                update.run();
            }
        });
        update.run();
    }

    static boolean canSubmit(Boolean available, CharSequence input) {
        return Boolean.TRUE.equals(available) && input != null && !input.toString().trim().isEmpty();
    }
}
