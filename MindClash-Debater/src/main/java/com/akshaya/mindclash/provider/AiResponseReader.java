package com.akshaya.mindclash.provider;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.akshaya.mindclash.debate.DebateFailureException;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class AiResponseReader {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private AiResponseReader() {
    }

    // Request JSON, retry invalid output, and extract text.
    public static String requestText(LLMClient client, ModelOption model, List<ChatMessage> messages, String property) {
        List<ChatMessage> attempt = new ArrayList<>(messages);
        for (int retry = 0; retry < 2; retry++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new DebateFailureException("Debate cancelled.");
            }
            String text = extractText(client.chat(model, attempt), property);
            if (!text.isBlank()) return text;
            attempt.add(new ChatMessage("user", "Return only a valid JSON object with a non-empty string field named "
                    + property + ". Do not include Markdown or any other text."));
        }
        throw new DebateFailureException("The AI couldn't respond. Please try again.");
    }

    // Extract a non-empty text field.
    public static String extractText(String response, String property) {
        try {
            JsonNode root = OBJECT_MAPPER.readTree(response);
            JsonNode value = root == null ? null : root.get(property);
            return value != null && value.isTextual() ? value.asText().strip() : "";
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            return "";
        }
    }
}
