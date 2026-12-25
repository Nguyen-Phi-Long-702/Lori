package com.example.lori.viewmodel;

import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

public class AuthDraftViewModel extends ViewModel {
    private final SavedStateHandle state;

    public AuthDraftViewModel(SavedStateHandle state) {
        this.state = state;
    }

    public void saveEmail(String value) {
        state.set("email", value);
    }

    public String email() {
        return state.get("email");
    }
}
