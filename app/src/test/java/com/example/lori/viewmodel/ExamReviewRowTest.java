package com.example.lori.viewmodel;

import com.example.lori.data.remote.dto.ExamResultDetailResponse.Item;
import com.example.lori.viewmodel.ExamReviewRow.Filter;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ExamReviewRowTest {
    private Item item(String answer, boolean correct, String audio) {
        Item item = new Item();
        item.questionType = "FILL_BLANK";
        item.questionText = "Complete the form.\n\nName: ___";
        item.audioUrl = audio;
        item.yourAnswer = answer;
        item.correct = correct;
        return item;
    }

    @Test
    public void firstVisibleQuestionKeepsInstructionAndOriginalNumber() {
        List<Item> items = Arrays.asList(item("A", true, "one"), item("B", false, "one"),
                item(" ", false, "one"), item("C", false, "one"), item("D", false, "two"));
        List<ExamReviewRow> wrong = ExamReviewRow.filter(items, Filter.WRONG);
        assertEquals(3, wrong.size());
        assertEquals(2, wrong.get(0).number);
        assertEquals("Complete the form.", wrong.get(0).instruction);
        assertEquals("Name: ___", wrong.get(0).question);
        assertNull(wrong.get(1).instruction);
        assertEquals("Complete the form.", wrong.get(2).instruction);
        assertEquals(3, ExamReviewRow.filter(items, Filter.SKIPPED).get(0).number);
        assertEquals(1, ExamReviewRow.filter(items, Filter.CORRECT).size());
        assertEquals(5, ExamReviewRow.filter(items, Filter.ALL).size());
    }
}
