package com.example.lori.viewmodel;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ImageLearningViewModelTest {
    @Test
    public void selectAllAndClearKeepPreviousSelectionIntactForPendingSave() {
        Set<Integer> partial = Collections.singleton(1);
        Set<Integer> all = ImageLearningViewModel.selectAllOrNone(3, partial);
        assertEquals(new HashSet<>(Arrays.asList(0, 1, 2)), all);
        assertTrue(ImageLearningViewModel.selectAllOrNone(3, all).isEmpty());
        assertEquals(3, all.size());
        assertTrue(ImageLearningViewModel.selectAllOrNone(0, null).isEmpty());
    }
}
