package com.example.lori.data.remote.dto;

public class AiAnalyzeTextRequest {
    public final String type = "grammar";
    public final String text;

    public AiAnalyzeTextRequest(String text) {
        this.text = text;
    }
}