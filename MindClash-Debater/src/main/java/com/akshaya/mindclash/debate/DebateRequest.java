package com.akshaya.mindclash.debate;

public record DebateRequest(
        String topic,
        ParticipantInfo moderator,
        ParticipantInfo proDebater,
        ParticipantInfo conDebater,
        ParticipantInfo judge1,
        ParticipantInfo judge2,
        ParticipantInfo judge3,
        int numberOfRounds
) {}
