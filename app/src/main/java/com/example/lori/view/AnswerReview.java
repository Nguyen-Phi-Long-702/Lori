package com.example.lori.view;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;

import com.example.lori.R;

final class AnswerReview {
    private AnswerReview() {}

    static void append(SpannableStringBuilder text, Context context, int index,
                       String question, String selected, String correct) {
        if (index > 0) text.append("\n\n");
        int start = text.length();
        text.append(context.getString(R.string.quiz_review_question, index + 1, question));
        text.setSpan(new StyleSpan(Typeface.BOLD), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append("\n").append(context.getString(R.string.quiz_review_line, selected, correct));
    }
}
