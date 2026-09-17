package com.akshaya.mindclash.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "mindclash")
public record ModelProperties(List<ModelOption> models) {

    public record ModelOption(String id, String label, Long maxCompletionTokens, String reasoningEffort) {
        public ModelOption {
            if (maxCompletionTokens != null && maxCompletionTokens <= 0) {
                throw new IllegalArgumentException("Model token limit must be positive.");
            }
            if (reasoningEffort != null && reasoningEffort.isBlank()) reasoningEffort = null;
        }
    }
}
