package com.akshaya.mindclash.debate;

import com.akshaya.mindclash.agents.*;
import com.akshaya.mindclash.scoring.DebateVerdict;
import com.akshaya.mindclash.scoring.ScoringService;
import com.akshaya.mindclash.streaming.SseEvent;
import com.akshaya.mindclash.streaming.SsePayload;
import com.akshaya.mindclash.provider.LLMClient;
import com.akshaya.mindclash.transcript.TranscriptEntry;
import com.akshaya.mindclash.transcript.TranscriptStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

@Component
public class DebateOrchestrator {
    private final LLMClient llmClient;
    private final ScoringService scoringService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DebateOrchestrator(LLMClient llmClient, ScoringService scoringService) {
        this.llmClient = llmClient;
        this.scoringService = scoringService;
    }

    public void runDebate(DebateRequest req, SseEmitter emitter, HumanTurnInput humanInputQueue) {
        try {
            TranscriptStore transcriptStore = new TranscriptStore();

            ModeratorAgent moderator = new ModeratorAgent(llmClient, req.moderator().model(), req.moderator().personality());

            DebaterAgent proDebater = req.proDebater().type() == ParticipantType.DEBATER_HUMAN ? null
                    : new DebaterAgent(llmClient, req.proDebater().model(), req.proDebater().name(),
                        req.topic(), req.proDebater().position(), req.proDebater().personality());
            DebaterAgent conDebater = req.conDebater().type() == ParticipantType.DEBATER_HUMAN ? null
                    : new DebaterAgent(llmClient, req.conDebater().model(), req.conDebater().name(),
                        req.topic(), req.conDebater().position(), req.conDebater().personality());

            JudgeAgent judge1 = new JudgeAgent(llmClient, req.judge1().model(), req.proDebater().name(), req.conDebater().name());
            JudgeAgent judge2 = new JudgeAgent(llmClient, req.judge2().model(), req.proDebater().name(), req.conDebater().name());
            JudgeAgent judge3 = new JudgeAgent(llmClient, req.judge3().model(), req.proDebater().name(), req.conDebater().name());

            String intro = moderator.introduceTopic(req.topic());
            send(emitter, SseEvent.MODERATOR, req.moderator().id(), intro);
            transcriptStore.add(new TranscriptEntry("Moderator", intro));

            for (int round = 1; round <= req.numberOfRounds(); round++) {
                String proTurn = getTurn(proDebater, req.proDebater(), transcriptStore, emitter, humanInputQueue);
                if (req.proDebater().type() != ParticipantType.DEBATER_HUMAN)
                    send(emitter, SseEvent.DEBATER_AI, req.proDebater().id(), proTurn);
                transcriptStore.add(new TranscriptEntry("PRO (" + req.proDebater().name() + ")", proTurn));

                String conTurn = getTurn(conDebater, req.conDebater(), transcriptStore, emitter, humanInputQueue);
                if (req.conDebater().type() != ParticipantType.DEBATER_HUMAN)
                    send(emitter, SseEvent.DEBATER_AI, req.conDebater().id(), conTurn);
                transcriptStore.add(new TranscriptEntry("CON (" + req.conDebater().name() + ")", conTurn));
            }

            checkCancelled();
            String wrapUp = moderator.wrapUp(transcriptStore.buildConversationContext(), req.topic());
            send(emitter, SseEvent.MODERATOR, req.moderator().id(), wrapUp);
            transcriptStore.add(new TranscriptEntry("Moderator", wrapUp));

            List<String> judgeReplies = new ArrayList<>();
            for (JudgeAgent judge : List.of(judge1, judge2, judge3)) {
                checkCancelled();
                try {
                    judgeReplies.add(judge.evaluateAndScore(transcriptStore.buildConversationContext()));
                } catch (RuntimeException failure) {
                    checkCancelled();
                    judgeReplies.add(""); // A failed provider call also excludes this judge.
                }
            }
            DebateVerdict verdict = scoringService.findTheWinner(judgeReplies);
            checkCancelled();
            emitter.send(SseEmitter.event()
                    .name(SseEvent.VERDICT.name())
                    .data(objectMapper.writeValueAsString(verdict)));
            emitter.complete();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            emitter.complete();
        } catch (Exception e) {
            String message = e instanceof DebateFailureException ? e.getMessage()
                    : e instanceof TimeoutException ? "Your turn timed out. Please start a new debate."
                    : "The debate could not finish. Please try again.";
            try {
                send(emitter, SseEvent.ERROR, "", message);
                emitter.complete();
            } catch (Exception deliveryError) {
                emitter.completeWithError(deliveryError);
            }
        }
    }

    private void send(SseEmitter emitter, SseEvent event, String participantId, String text) throws Exception {
        checkCancelled();
        emitter.send(SseEmitter.event()
                .name(event.name())
                .data(objectMapper.writeValueAsString(new SsePayload(participantId, text))));
    }

    private void checkCancelled() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Debate cancelled.");
    }

    private String getTurn(DebaterAgent agent, ParticipantInfo info,
                           TranscriptStore transcriptStore, SseEmitter emitter,
                           HumanTurnInput humanInputQueue) throws Exception {
        checkCancelled();
        if (info.type() == ParticipantType.DEBATER_HUMAN) {
            String turnId = humanInputQueue.beginTurn();
            try {
                send(emitter, SseEvent.DEBATER_HUMAN, info.id(), turnId);
                return humanInputQueue.awaitInput();
            } finally {
                humanInputQueue.endTurn();
            }
        }
        return agent.debateRound(transcriptStore.buildConversationContext());
    }
}
