package com.example.lori.utils;

import android.widget.Button;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.color.MaterialColors;

public final class DialogActions {
    private DialogActions() {
    }

    public static void markDestructive(AlertDialog dialog) {
        if (dialog == null) return;
        Button action = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (action != null) {
            action.setTextColor(MaterialColors.getColor(action, androidx.appcompat.R.attr.colorError));
        }
    }
}
