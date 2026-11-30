package com.example.lori.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ContentWidthTest {

    @Test
    public void sidePadding_noLimit_returnsZero() {
        assertEquals(0, ContentWidth.sidePadding(1080, 0));
    }

    @Test
    public void sidePadding_screenNarrowerThanMax_returnsZero() {
        assertEquals(0, ContentWidth.sidePadding(1000, 1200));
    }

    @Test
    public void sidePadding_wideScreen_splitsRemainderOnBothSides() {
        assertEquals(400, ContentWidth.sidePadding(2000, 1200));
    }

    @Test
    public void sidePadding_oddRemainder_roundsDown() {
        assertEquals(399, ContentWidth.sidePadding(1999, 1200));
    }
}
