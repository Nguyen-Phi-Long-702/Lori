package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class QuizQuestionTest {

    @Test
    public void shuffled_overManySeeds_movesTheCorrectAnswerToEveryLetterAndKeepsItsText() {
        QuizQuestion original = new QuizQuestion("Q", "a", "b", "c", "d", "A", "e");
        Set<String> letters = new HashSet<>();
        Random random = new Random(0);

        for (int i = 0; i < 100; i++) {
            QuizQuestion shuffled = original.shuffled(random);
            List<String> options = Arrays.asList(shuffled.optionA, shuffled.optionB, shuffled.optionC, shuffled.optionD);
            assertEquals("a", options.get("ABCD".indexOf(shuffled.correctAnswer)));
            assertEquals(new HashSet<>(Arrays.asList("a", "b", "c", "d")), new HashSet<>(options));
            assertEquals("Q", shuffled.question);
            assertEquals("e", shuffled.explanation);
            letters.add(shuffled.correctAnswer);
        }

        assertEquals(new HashSet<>(Arrays.asList("A", "B", "C", "D")), letters);
    }

    @Test
    public void shuffled_withUnknownCorrectLetter_returnsTheSameQuestion() {
        QuizQuestion original = new QuizQuestion("Q", "a", "b", "c", "d", "Z", "e");

        assertSame(original, original.shuffled(new Random(1)));
    }
}
