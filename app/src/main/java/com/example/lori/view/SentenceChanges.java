package com.example.lori.view;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.UnderlineSpan;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SentenceChanges {
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}’']+|[^\\s]");

    private SentenceChanges() {
    }

    static CharSequence highlight(String original, String corrected) {
        if (original == null || corrected == null || original.equals(corrected)) return corrected;
        SpannableString output = new SpannableString(corrected);
        Matcher matcher = TOKEN.matcher(corrected);
        List<String> before = words(original);
        List<String> after = words(corrected);
        //Ghép các từ không đổi theo thứ tự để một từ chèn thêm không làm lệch cả câu.
        int n = before.size();
        int m = after.size();
        if ((long) n * m > 1_000_000L) return corrected;
        int[][] common = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--) {
            for (int k = m - 1; k >= 0; k--) {
                common[i][k] = before.get(i).equals(after.get(k)) ? 1 + common[i + 1][k + 1]
                        : Math.max(common[i + 1][k], common[i][k + 1]);
            }
        }
        int i = 0;
        for (int k = 0; matcher.find(); k++) {
            while (i < n && !before.get(i).equals(after.get(k)) && common[i + 1][k] > common[i][k + 1]) i++;
            if (i < n && before.get(i).equals(after.get(k))) {
                i++;
            } else {
                output.setSpan(new UnderlineSpan(), matcher.start(), matcher.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return output;
    }

    private static List<String> words(String sentence) {
        List<String> words = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(sentence);
        while (matcher.find()) words.add(matcher.group());
        return words;
    }
}
