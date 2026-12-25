package com.example.lori.viewmodel;

import com.example.lori.data.remote.dto.ExamResultDetailResponse.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ExamReviewRow {
    public enum Filter { ALL, CORRECT, WRONG, SKIPPED }

    public final Item item;
    public final int number;
    public final String question;
    public final String instruction;

    private ExamReviewRow(Item item, int number, ExamPrompt prompt, boolean showInstruction) {
        this.item = item;
        this.number = number;
        question = prompt.question;
        instruction = showInstruction ? prompt.instruction : null;
    }

    public static List<ExamReviewRow> filter(List<Item> items, Filter filter) {
        List<ExamReviewRow> rows = new ArrayList<>();
        if (items == null) return rows;
        Item previous = null;
        String instruction = null;
        boolean first = true;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            ExamPrompt prompt = ExamPrompt.parse(item.questionType, item.questionText);
            if (previous == null || !Objects.equals(instruction, prompt.instruction)
                    || !Objects.equals(previous.audioUrl, item.audioUrl)
                    || !Objects.equals(previous.passageText, item.passageText)) {
                first = true;
            }
            previous = item;
            instruction = prompt.instruction;
            boolean skipped = item.yourAnswer == null || item.yourAnswer.trim().isEmpty();
            Filter status = skipped ? Filter.SKIPPED : item.correct ? Filter.CORRECT : Filter.WRONG;
            if (filter == Filter.ALL || filter == status) {
                rows.add(new ExamReviewRow(item, i + 1, prompt, first));
                first = false;
            }
        }
        return rows;
    }
}
