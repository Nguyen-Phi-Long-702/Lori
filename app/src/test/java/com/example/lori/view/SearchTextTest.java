package com.example.lori.view;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class SearchTextTest {
    @Test
    public void ignoresCaseAccentsAndOuterSpacesWithoutChangingSource() {
        List<String> items = Arrays.asList("\u0110i\u1ec3m", "other");
        assertEquals(Collections.singletonList(items.get(0)), SearchText.filter(items, " dIEm ", s -> s));
        assertEquals(items, SearchText.filter(items, " ", s -> s));
        assertEquals(2, items.size());
    }
}
