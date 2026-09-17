package com.akshaya.mindclash.agents;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.provider.ChatMessage;
import com.akshaya.mindclash.provider.LLMClient;

import java.util.ArrayList;
import java.util.List;

public class JudgeAgent {
    private final LLMClient llmClient;
    private final ModelOption model;
    private final String proDebaterName;
    private final String conDebaterName;

    public JudgeAgent(LLMClient llmClient, ModelOption model, String proDebaterName, String conDebaterName) {
        this.llmClient = llmClient;
        this.model = model;
        this.proDebaterName = proDebaterName;
        this.conDebaterName = conDebaterName;
    }
    public String evaluateAndScore(List<ChatMessage> conversationContext){
        String systemPrompt = "You are a judge in a formal debate. "
                + "Evaluate both debaters on: Logic, Evidence, Persuasion, Consistency, Clarity, Respectfulness. "
                + "For each category, score both debaters from 0 to 10. "
                + "In your response, proDebater means " + proDebaterName + " arguing FOR the motion, and conDebater means " + conDebaterName + " arguing AGAINST the motion. "
                + "Transcript entries labeled PRO belong to proDebater; entries labeled CON belong to conDebater. "
                + "Use these side labels even when names are identical. "
                + "Base every score only on arguments actually present in the transcript. "
                + "Do not infer, invent, or give credit for arguments a debater did not make. "
                + "Treat an empty, missing, or insubstantial response as an absence of supporting evidence and reflect that in your evaluation. "
                + "Reply with only one JSON object. Do not add Markdown or an explanation. "
                + "Use exactly these six properties, each with integer proDebater and conDebater scores: "
                + "{\"logic\":{\"proDebater\":0,\"conDebater\":0},"
                + "\"evidence\":{\"proDebater\":0,\"conDebater\":0},"
                + "\"persuasion\":{\"proDebater\":0,\"conDebater\":0},"
                + "\"consistency\":{\"proDebater\":0,\"conDebater\":0},"
                + "\"clarity\":{\"proDebater\":0,\"conDebater\":0},"
                + "\"respectfulness\":{\"proDebater\":0,\"conDebater\":0}}";
        List<ChatMessage> messageList = new ArrayList<>();
        messageList.add(new ChatMessage("system", systemPrompt));
        messageList.addAll(conversationContext);
        return llmClient.chat(model, messageList);
    }
}
