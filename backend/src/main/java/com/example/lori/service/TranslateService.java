package com.example.lori.service;

import com.example.lori.dto.TranslateRequest;
import com.example.lori.dto.TranslateResponse;
import com.example.lori.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Dich cau/doan EN <-> VI qua AI Service (Cloudflare Workers AI m2m100). Khong log noi dung nguoi dung nhap.
 * AI Service loi/khong toi duoc -> AiServiceClient nem 503 de app bao "thu lai sau".
 */
@Service
@RequiredArgsConstructor
public class TranslateService {

    private final AiServiceClient aiServiceClient;

    public TranslateResponse translate(TranslateRequest request) {
        if (request.sourceLang().equals(request.targetLang())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Source and target language must be different");
        }
        return aiServiceClient.translate(new AiServiceClient.TranslatePayload(
                request.text().trim(), request.sourceLang(), request.targetLang()));
    }
}
