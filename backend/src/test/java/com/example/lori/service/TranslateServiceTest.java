package com.example.lori.service;

import com.example.lori.dto.TranslateRequest;
import com.example.lori.dto.TranslateResponse;
import com.example.lori.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static com.example.lori.support.ApiAssertions.assertApiException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TranslateServiceTest {

    private final AiServiceClient aiServiceClient = mock(AiServiceClient.class);
    private final TranslateService service = new TranslateService(aiServiceClient);

    @Test
    void translatesAndSendsTheTrimmedTextWithBothLanguages() {
        AiServiceClient.TranslatePayload payload = new AiServiceClient.TranslatePayload("Hello", "en", "vi");
        when(aiServiceClient.translate(payload)).thenReturn(new TranslateResponse("Xin chao"));

        TranslateResponse response = service.translate(new TranslateRequest("  Hello  ", "en", "vi"));

        assertThat(response.translatedText()).isEqualTo("Xin chao");
        verify(aiServiceClient).translate(payload);
    }

    @Test
    void sameSourceAndTargetLanguageIs400() {
        assertApiException(() -> service.translate(new TranslateRequest("Hello", "en", "en")),
                HttpStatus.BAD_REQUEST, "Source and target language must be different");

        verifyNoInteractions(aiServiceClient);
    }

    @Test
    void aiServiceFailureIsPassedThroughAs503() {
        when(aiServiceClient.translate(new AiServiceClient.TranslatePayload("Hello", "en", "vi")))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service unavailable"));

        assertApiException(() -> service.translate(new TranslateRequest("Hello", "en", "vi")),
                HttpStatus.SERVICE_UNAVAILABLE, "AI service unavailable");
    }
}
