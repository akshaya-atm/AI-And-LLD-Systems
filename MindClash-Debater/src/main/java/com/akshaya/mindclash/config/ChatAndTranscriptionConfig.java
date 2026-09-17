package com.akshaya.mindclash.config;

import com.akshaya.mindclash.provider.LLMClient;
import com.akshaya.mindclash.provider.OpenAiCompatibleLlmClient;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Duration;

@Configuration
public class ChatAndTranscriptionConfig {

    @Bean("llmOpenAiClient")
    public OpenAIClient llmOpenAiClient(@Value("${llm.base-url}") String baseUrl, @Value("${llm.api-key}") String apiKey) {
        return OpenAIOkHttpClient.builder().baseUrl(baseUrl).apiKey(apiKey).timeout(Duration.ofSeconds(60)).maxRetries(0).build();
    }

    @Bean("transcriptionOpenAiClient")
    public OpenAIClient transcriptionOpenAiClient(@Value("${transcription.base-url}") String baseUrl, @Value("${transcription.api-key}") String apiKey) {
        return OpenAIOkHttpClient.builder().baseUrl(baseUrl).apiKey(apiKey).timeout(Duration.ofSeconds(60)).maxRetries(0).build();
    }

    @Bean
    public LLMClient llmClient(@Qualifier("llmOpenAiClient") OpenAIClient llmOpenAiClient) {
        return new OpenAiCompatibleLlmClient(llmOpenAiClient);
    }
}
