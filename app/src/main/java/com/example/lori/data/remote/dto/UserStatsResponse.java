package com.example.lori.data.remote.dto;

//Kết quả GET /api/users/me/stats. totalExp, level, currentStreak, longestStreak do Backend tính (streak theo giờ Việt Nam, tính cả ngày nộp đề)
//Gson bỏ qua các trường Backend trả mà ở đây không khai báo
public class UserStatsResponse {
    public long completedGrammarLessons;
    public long completedVocabQuizTopics;
    public long completedGrammarQuizLessons;
    public long totalCorrect;
    public long totalIncorrect;
    public int totalExp;
    public int level;
    public int currentStreak;
    public int longestStreak;
    public java.util.List<String> recentStudyDates;
}
