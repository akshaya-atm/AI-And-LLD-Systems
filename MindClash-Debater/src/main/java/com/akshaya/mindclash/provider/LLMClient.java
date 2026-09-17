package com.akshaya.mindclash.provider;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import java.util.List;

public interface LLMClient {
    String chat(ModelOption model, List<ChatMessage> messages);
}
