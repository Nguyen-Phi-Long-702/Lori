package com.example.lori.viewmodel;

import com.example.lori.data.local.entity.GrammarQuiz;
import com.example.lori.data.local.entity.VocabQuiz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class QuizQuestion {
    public final String question;
    public final String optionA;
    public final String optionB;
    public final String optionC;
    public final String optionD;
    public final String correctAnswer;
    public final String explanation;

    public QuizQuestion(String question, String optionA, String optionB, String optionC,
                        String optionD, String correctAnswer, String explanation) {
        this.question = question;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.correctAnswer = correctAnswer;
        this.explanation = explanation;
    }

    //Xáo 4 lựa chọn; đáp án đúng đi theo nội dung nên chữ cái đúng đổi theo vị trí mới (dữ liệu quiz gốc xếp đáp án theo chu kỳ A-B-C-D)
    public String correctText() {
        return optionText(correctAnswer);
    }

    public String optionText(String letter) {
        if (letter == null || letter.trim().length() != 1) return "";
        int index = "ABCD".indexOf(letter.trim().toUpperCase(Locale.ROOT));
        return index < 0 ? "" : Arrays.asList(optionA, optionB, optionC, optionD).get(index);
    }

    public QuizQuestion shuffled(Random random) {
        int correctIndex = correctAnswer == null ? -1 : "ABCD".indexOf(correctAnswer.trim().toUpperCase(Locale.ROOT));
        if (correctIndex < 0) {
            return this;
        }
        List<String> options = new ArrayList<>(Arrays.asList(optionA, optionB, optionC, optionD));
        String correctText = options.get(correctIndex);
        Collections.shuffle(options, random);
        String newLetter = String.valueOf("ABCD".charAt(options.indexOf(correctText)));
        return new QuizQuestion(question, options.get(0), options.get(1), options.get(2), options.get(3),
                newLetter, explanation);
    }

    public static QuizQuestion fromVocabQuiz(VocabQuiz quiz) {
        return new QuizQuestion(quiz.question, quiz.optionA, quiz.optionB, quiz.optionC,
                quiz.optionD, quiz.correctAnswer, quiz.explanation);
    }

    public static QuizQuestion fromGrammarQuiz(GrammarQuiz quiz) {
        return new QuizQuestion(quiz.question, quiz.optionA, quiz.optionB, quiz.optionC,
                quiz.optionD, quiz.correctAnswer, quiz.explanation);
    }
}