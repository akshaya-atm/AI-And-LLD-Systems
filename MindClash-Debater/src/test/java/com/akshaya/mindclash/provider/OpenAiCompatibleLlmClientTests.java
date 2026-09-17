package com.akshaya.mindclash.provider;

import com.akshaya.mindclash.config.ModelProperties;
import com.openai.client.OpenAIClient;
import com.openai.models.ReasoningEffort;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OpenAiCompatibleLlmClientTests {
    private ChatCompletionCreateParams request(ModelProperties.ModelOption model) {
        OpenAIClient sdk = mock(OpenAIClient.class, RETURNS_DEEP_STUBS);
        var completions = sdk.chat().completions();
        when(completions.create(any(ChatCompletionCreateParams.class)))
                .thenThrow(new IllegalStateException("Captured request"));
        var client = new OpenAiCompatibleLlmClient(sdk);
        assertThrows(IllegalStateException.class,
                () -> client.chat(model, List.of(new ChatMessage("user", "Hello"))));
        var params = ArgumentCaptor.forClass(ChatCompletionCreateParams.class);
        verify(completions).create(params.capture());
        return params.getValue();
    }

    @Test void arbitraryModelUsesConfiguredSettings() {
        var params = request(new ModelProperties.ModelOption("other/model", "Other", 1200L, "low"));
        assertEquals(1200L, params.maxCompletionTokens().orElseThrow());
        assertEquals(ReasoningEffort.LOW, params.reasoningEffort().orElseThrow());
    }

    @Test void modelNameDoesNotImplySettings() {
        var params = request(new ModelProperties.ModelOption("qwen/example", "Example", null, null));
        assertTrue(params.maxCompletionTokens().isEmpty());
        assertTrue(params.reasoningEffort().isEmpty());
    }

    @Test void explicitNoneIsSentAndInvalidTokenLimitIsRejected() {
        var params = request(new ModelProperties.ModelOption("other/model", "Other", 900L, "none"));
        assertEquals(ReasoningEffort.NONE, params.reasoningEffort().orElseThrow());
        assertThrows(IllegalArgumentException.class,
                () -> new ModelProperties.ModelOption("other/model", "Other", 0L, null));
    }
}
