package com.example.lori.view;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

final class SearchText {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private SearchText() {
    }

    private static String normalize(String text) {
        if (text == null) return "";
        String lower = text.trim().toLowerCase(Locale.ROOT).replace('\u0111', 'd');
        return MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }

    static <T> List<T> filter(List<T> items, String input, Function<T, String> label) {
        List<T> matches = new ArrayList<>();
        String query = normalize(input);
        if (items != null) {
            for (T item : items) {
                if (query.isEmpty() || normalize(label.apply(item)).contains(query)) matches.add(item);
            }
        }
        return matches;
    }
}
