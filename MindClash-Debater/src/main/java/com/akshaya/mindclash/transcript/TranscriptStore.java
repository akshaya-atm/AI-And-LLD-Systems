package com.akshaya.mindclash.transcript;

import com.akshaya.mindclash.provider.ChatMessage;

import java.util.ArrayList;
import java.util.List;

public class TranscriptStore {
    private final List<TranscriptEntry> entries = new ArrayList<>();
    public void add(TranscriptEntry entry) {
        entries.add(entry);
    }
    public List<ChatMessage> buildConversationContext() {
        StringBuilder transcript = new StringBuilder("Debate transcript:\n");
        for (TranscriptEntry entry : entries) {
            transcript.append(entry.speaker()).append(": ").append(entry.text()).append("\n");
        }
        return List.of(new ChatMessage("user", transcript.toString()));
    }
}
