package com.akshaya.mindclash.provider;

import com.openai.client.OpenAIClient;
import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.openai.models.ReasoningEffort;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;

import java.util.List;

public class OpenAiCompatibleLlmClient implements LLMClient {

    private final OpenAIClient openAiClient;

    public OpenAiCompatibleLlmClient(OpenAIClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    @Override
    public String chat(ModelOption model, List<ChatMessage> messages) {
        ChatCompletionCreateParams.Builder builder = ChatCompletionCreateParams.builder().model(model.id());

        // Omit settings the model does not configure.
        if (model.maxCompletionTokens() != null) builder.maxCompletionTokens(model.maxCompletionTokens());
        if (model.reasoningEffort() != null) builder.reasoningEffort(ReasoningEffort.of(model.reasoningEffort()));

        for (ChatMessage message : messages) {
            if (message.role().equalsIgnoreCase("system")) builder.addSystemMessage(message.content());
            else if (message.role().equalsIgnoreCase("user")) builder.addUserMessage(message.content());
            else if (message.role().equalsIgnoreCase("assistant")) builder.addAssistantMessage(message.content());
            else throw new IllegalArgumentException("Unknown role: " + message.role());
        }

        ChatCompletion completion = openAiClient.chat().completions().create(builder.build());
        String content = completion.choices().get(0).message().content().orElse("I have nothing more to say");
        System.out.println("Raw LLM response [" + model.id() + "]: " + content);
        String response = content.replaceAll("(?s)<think>.*?</think>", "").strip();
        System.out.println("After removing <think> [" + model.id() + "]: " + response);
        return response;
    }
}
