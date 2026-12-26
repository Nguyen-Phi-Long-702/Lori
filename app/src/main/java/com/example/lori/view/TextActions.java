package com.example.lori.view;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.example.lori.R;
import com.example.lori.utils.SpeechHelper;

import java.util.Locale;
import java.util.function.Supplier;

final class TextActions {

    private TextActions() {
    }

    static void bind(View parent, TextView output, Supplier<Locale> language) {
        Context context = parent.getContext();
        SpeechHelper speech = SpeechHelper.getInstance(context);
        parent.findViewById(R.id.btnCopyText).setOnClickListener(v -> {
            ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name),
                    output.getText().toString()));
            if (Build.VERSION.SDK_INT < 33) {
                com.google.android.material.snackbar.Snackbar message =
                        com.google.android.material.snackbar.Snackbar.make(v, R.string.copy_done,
                                com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                View bar = v.getRootView().findViewById(R.id.bottom_nav);
                if (bar != null && bar.isShown()) message.setAnchorView(bar);
                message.show();
            }
        });
        parent.findViewById(R.id.btnSpeakText).setOnClickListener(v -> {
            if (!speech.speak(output.getText().toString(), "result", language.get())) {
                Toast.makeText(context, R.string.tts_language_unavailable, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
