package com.akshaya.mindclash.web;

import com.openai.client.OpenAIClient;
import com.openai.models.audio.transcriptions.TranscriptionCreateParams;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

@RestController
public class TranscribeController {

    private final OpenAIClient transcriptionOpenAiClient;
    private final String transcriptionModel;

    public TranscribeController(
            @Qualifier("transcriptionOpenAiClient") OpenAIClient transcriptionOpenAiClient,
            @Value("${transcription.model}") String transcriptionModel
    ) {
        this.transcriptionOpenAiClient = transcriptionOpenAiClient;
        this.transcriptionModel = transcriptionModel;
    }

    @PostMapping("/transcribe")
    public String transcribe(@RequestParam("audio") MultipartFile audio) throws Exception {
        Path tempFile = Files.createTempFile("audio-", ".webm");
        try {
            audio.transferTo(tempFile);
            TranscriptionCreateParams params = TranscriptionCreateParams.builder()
                    .model(transcriptionModel)
                    .file(tempFile)
                    .build();
            return transcriptionOpenAiClient.audio().transcriptions().create(params).asTranscription().text();
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
}
