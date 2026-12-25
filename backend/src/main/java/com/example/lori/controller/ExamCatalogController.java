package com.example.lori.controller;

import com.example.lori.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ExamCatalogController {

    private final ExamService examService;

    @GetMapping("/api/exam-catalog/counts")
    public Map<String, Long> counts() {
        return examService.countByType();
    }
}
