package com.example.lori.viewmodel;

final class ExamPrompt {
    final String instruction;
    final String question;

    private ExamPrompt(String instruction, String question) {
        this.instruction = instruction;
        this.question = question;
    }

    static ExamPrompt parse(String type, String text) {
        if (text != null && (ExamTakingViewModel.TYPE_FILL_BLANK.equals(type)
                || ExamTakingViewModel.TYPE_MATCHING.equals(type))) {
            int separator = text.indexOf("\n\n");
            if (separator > 0) {
                String instruction = text.substring(0, separator).trim();
                String question = text.substring(separator + 2).trim();
                return new ExamPrompt(instruction.isEmpty() ? null : instruction,
                        question.isEmpty() ? null : question);
            }
        }
        return new ExamPrompt(null, text);
    }
}
