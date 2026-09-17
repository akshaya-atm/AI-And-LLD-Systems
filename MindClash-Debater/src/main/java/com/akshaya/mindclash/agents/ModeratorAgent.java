package com.akshaya.mindclash.agents;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.provider.ChatMessage;
import com.akshaya.mindclash.provider.AiResponseReader;
import com.akshaya.mindclash.provider.LLMClient;

import java.util.ArrayList;
import java.util.List;

public class ModeratorAgent {
    private final LLMClient llmClient;
    private final ModelOption model;
    private final String personality;

    public ModeratorAgent(LLMClient llmClient, ModelOption model, String personality) {
        this.llmClient = llmClient;
        this.model = model;
        this.personality = personality;
    }

    public String introduceTopic(String topic) {
        String systemPrompt = "You are the moderator of a formal debate. "
                + "Your personality is: " + personality + ". "
                + "Introduce the topic to the audience in a brief, engaging way. "
                + "Do not take a side. Use one short sentence for this temporary test. "
                + "For every response, return only {\"message\":\"your spoken message\"}.";
        String userPrompt = "The topic is " + topic;

        List<ChatMessage> messageList = List.of(new ChatMessage("system", systemPrompt),
                new ChatMessage("user", userPrompt));

        return AiResponseReader.requestText(llmClient, model, messageList, "message");

    }
    public String wrapUp(List<ChatMessage>conversationMessages, String topic){
        String systemPrompt = "You are the moderator of a formal debate. "
                + "Your personality is: " + personality + ". "
                + "Provide a brief, neutral closing statement. "
                + "Do not declare a winner or take a side. Use one short sentence for this temporary test. "
                + "For every response, return only {\"message\":\"your spoken message\"}.";
        String userPrompt = "The debate topic was: " + topic;

        List<ChatMessage> messageList = new ArrayList<>(List.of(new ChatMessage("system",systemPrompt),
                new ChatMessage("user",userPrompt)));
        messageList.addAll(conversationMessages);
        return AiResponseReader.requestText(llmClient, model, messageList, "message");
    }
}
