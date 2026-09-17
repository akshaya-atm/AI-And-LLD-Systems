package com.akshaya.mindclash.agents;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.provider.ChatMessage;
import com.akshaya.mindclash.provider.AiResponseReader;
import com.akshaya.mindclash.provider.LLMClient;

import java.util.ArrayList;
import java.util.List;

public class DebaterAgent {

    private final LLMClient llmClient;
    private final ModelOption model;
    private final String name;
    private final String topic;
    private final ArgumentType argumentType;
    private final String personality;

    public DebaterAgent(LLMClient llmClient, ModelOption model, String name, String topic,
                        ArgumentType argumentType, String personality) {
        this.llmClient = llmClient;
        this.model = model;
        this.name = name;
        this.topic = topic;
        this.argumentType = argumentType;
        this.personality = personality;
    }

    public String getName() { return name; }

    public String debateRound(List<ChatMessage> conversationContext) {
        String systemPrompt = "You are " + name + ", a debater in a formal debate. "
                + "You must argue the " + argumentType + " side. "
                + "Transcript entries labeled " + argumentType + " are your previous arguments. "
                + "Entries labeled " + (argumentType == ArgumentType.PRO ? ArgumentType.CON : ArgumentType.PRO)
                + " are your opponent's arguments. Use these side labels even when names are identical. "
                + "The debate motion is: " + topic + ". "
                + "Your personality is: " + personality + ". "
                + "For every turn, return only one valid JSON object in this form: {\"argument\":\"your spoken argument\"}. "
                + "Do NOT prefix your name (no 'Alice:', no 'James:'), "
                + "do NOT write stage directions or action descriptions (no parentheses, no 'Alice counters:', no 'Alice responded:'), "
                + "do NOT refer to yourself in third person. "
                + "Use one short sentence for this temporary test.";

        List<ChatMessage> messageList = new ArrayList<>();
        messageList.add(new ChatMessage("system", systemPrompt));
        messageList.addAll(conversationContext);

        return AiResponseReader.requestText(llmClient, model, messageList, "argument");
    }

}
