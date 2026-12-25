package com.example.lori.view;

import android.view.View;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import com.google.android.material.textfield.TextInputLayout;

import java.util.function.Consumer;

final class TextChanges {
    private TextChanges() {
    }

    static void suggest(EditText input, android.widget.TextView sample) {
        sample.setOnClickListener(v -> {
            input.setText(sample.getText());
            input.setSelection(input.length());
        });
        listen(input, text -> sample.setVisibility(text.isEmpty() ? View.VISIBLE : View.GONE));
    }

    static void bindClearIcon(EditText input, TextInputLayout layout) {
        layout.setEndIconOnClickListener(v -> input.getText().clear());
        layout.setEndIconVisible(input.length() > 0);
        listen(input, text -> layout.setEndIconVisible(!text.isEmpty()));
    }

    static void listen(EditText input, Consumer<String> listener) {
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                listener.accept(s.toString());
            }
        });
    }
}
