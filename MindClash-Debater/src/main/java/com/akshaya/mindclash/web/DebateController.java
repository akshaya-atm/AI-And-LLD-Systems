package com.akshaya.mindclash.web;

import com.akshaya.mindclash.debate.DebateOrchestrator;
import com.akshaya.mindclash.debate.HumanTurnInput;
import com.akshaya.mindclash.debate.DebateRequest;
import com.akshaya.mindclash.debate.StartDebateRequest;
import com.akshaya.mindclash.debate.ParticipantInfo;
import com.akshaya.mindclash.agents.ArgumentType;
import com.akshaya.mindclash.agents.ParticipantType;
import com.akshaya.mindclash.debate.DebateCatalog;
import com.akshaya.mindclash.debate.DebateOptions;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.annotation.PreDestroy;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.concurrent.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;

@RestController
public class DebateController {

    private final DebateOrchestrator debateOrchestrator;
    private final DebateCatalog debateCatalog;
    private final ConcurrentHashMap<String, DebateSession> activeSessions = new ConcurrentHashMap<>();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(
            0, 4, 30, TimeUnit.SECONDS, new SynchronousQueue<>());

    private static final class DebateSession {
        final HumanTurnInput queue = new HumanTurnInput();
        final SseEmitter emitter = new SseEmitter(TimeUnit.MINUTES.toMillis(15));
        volatile Thread worker;
        volatile boolean cancelled;

        synchronized void cancel() {
            cancelled = true;
            queue.endTurn();
            Thread running = worker;
            if (running != null) running.interrupt();
            emitter.complete();
        }
    }

    @PreDestroy
    public void shutdown() {
        activeSessions.values().forEach(DebateSession::cancel);
        workers.shutdownNow();
    }

    public DebateController(DebateOrchestrator debateOrchestrator, DebateCatalog debateCatalog) {
        this.debateOrchestrator = debateOrchestrator;
        this.debateCatalog = debateCatalog;
    }

    @PostMapping("/start")
    public SseEmitter start(@RequestBody StartDebateRequest startRequest,
                            @RequestHeader("X-Debate-Id") String debateId) {
        DebateRequest request = createDebateRequest(startRequest);
        DebateSession session = new DebateSession();
        if (activeSessions.putIfAbsent(debateId, session) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This debate is already active.");
        }
        session.emitter.onCompletion(session::cancel);
        session.emitter.onTimeout(session::cancel);
        session.emitter.onError(error -> session.cancel());
        try {
            workers.execute(() -> {
                session.worker = Thread.currentThread();
                try {
                    if (!session.cancelled) {
                        debateOrchestrator.runDebate(request, session.emitter, session.queue);
                    }
                } finally {
                    synchronized (session) { session.worker = null; }
                    activeSessions.remove(debateId, session);
                }
            });
        } catch (RejectedExecutionException exception) {
            activeSessions.remove(debateId, session);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "The demo is busy. Please try again shortly.");
        }
        return session.emitter;
    }

    // Return input errors as JSON.
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public java.util.Map<String, String> invalidRequest(IllegalArgumentException error) {
        return java.util.Map.of("message", error.getMessage());
    }

    private DebateRequest createDebateRequest(StartDebateRequest request) {
        DebateOptions debateOptions = debateCatalog.options();
        if (request.topic() == null || request.topic().isBlank()) throw new IllegalArgumentException("Enter a debate topic.");
        if (request.judgeIds() == null || request.judgeIds().size() != 3) throw new IllegalArgumentException("Choose three judges.");
        validatePersonality(debateOptions, request.proPersonality());
        validatePersonality(debateOptions, request.conPersonality());
        validatePersonality(debateOptions, request.moderatorPersonality());

        return new DebateRequest(
                request.topic().trim(),
                resolveParticipant(debateOptions, request.moderatorId(), ParticipantType.MODERATOR, null, request.moderatorPersonality()),
                resolveDebater(debateOptions, request.proDebaterId(), request.proDebaterName(), ArgumentType.PRO, request.proPersonality()),
                resolveDebater(debateOptions, request.conDebaterId(), request.conDebaterName(), ArgumentType.CON, request.conPersonality()),
                resolveJudge(debateOptions, request.judgeIds().get(0)), resolveJudge(debateOptions, request.judgeIds().get(1)), resolveJudge(debateOptions, request.judgeIds().get(2)),
                validateRounds(debateOptions, request.numberOfRounds())
        );
    }

    private ParticipantInfo resolveDebater(DebateOptions options, String id, String enteredName, ArgumentType position, String personality) {
        DebateOptions.ParticipantOption option = findParticipant(options, id, ParticipantType.DEBATER_AI, ParticipantType.DEBATER_HUMAN);
        if (option.type() == ParticipantType.DEBATER_HUMAN && !position.name().equals(option.side())) {
            throw new IllegalArgumentException("The selected human debater is assigned to the other side.");
        }
        String name;
        if (option.type() == ParticipantType.DEBATER_HUMAN) {
            if (enteredName == null || enteredName.isBlank()) {
                throw new IllegalArgumentException("Enter the human debater's name.");
            }
            name = enteredName.trim();
        } else {
            name = option.name();
        }
        return new ParticipantInfo(option.id(), option.type(), name, option.model(), personality, position);
    }

    private ParticipantInfo resolveParticipant(DebateOptions options, String id, ParticipantType type, ArgumentType position, String personality) {
        DebateOptions.ParticipantOption option = findParticipant(options, id, type);
        return new ParticipantInfo(option.id(), option.type(), option.name(), option.model(), personality, position);
    }

    private ParticipantInfo resolveJudge(DebateOptions options, String id) {
        return resolveParticipant(options, id, ParticipantType.JUDGE, null, null);
    }

    private DebateOptions.ParticipantOption findParticipant(DebateOptions options, String id, ParticipantType... types) {
        return options.participants().stream()
                .filter(option -> option.id().equals(id))
                .filter(option -> List.of(types).contains(option.type()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The selected participant is unavailable."));
    }

    private void validatePersonality(DebateOptions options, String personality) {
        boolean configured = options.personalities().stream().anyMatch(option -> option.value().equals(personality));
        if (!configured) throw new IllegalArgumentException("The selected personality is unavailable.");
    }

    private int validateRounds(DebateOptions options, int rounds) {
        DebateOptions.RoundSettings settings = options.roundSettings();
        if (rounds < settings.min() || rounds > settings.max()) throw new IllegalArgumentException("The selected round count is unavailable.");
        return rounds;
    }

    // Acknowledge the visible input panel.
    @PostMapping("/human-ready")
    public void humanReady(@RequestHeader("X-Debate-Id") String debateId,
                           @RequestHeader("X-Turn-Id") String turnId) {
        DebateSession session = activeSessions.get(debateId);
        if (session == null || session.cancelled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This debate has ended.");
        }
        if (!session.queue.markReady(turnId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This human turn is no longer waiting.");
        }
    }

    @PostMapping("/human-input")
    public void humanInput(@RequestBody String text,
                           @RequestHeader("X-Debate-Id") String debateId) {
        DebateSession session = activeSessions.get(debateId);
        if (session == null || session.cancelled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This debate has ended.");
        }
        if (!session.queue.submit(text)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No human turn is waiting, or an argument was already submitted.");
        }
    }

    @PostMapping("/cancel-debate")
    public void cancelDebate(@RequestHeader("X-Debate-Id") String debateId) {
        DebateSession session = activeSessions.get(debateId);
        if (session != null) session.cancel();
    }
}
