package com.akshaya.mindclash.web;

import com.akshaya.mindclash.config.ModelProperties;
import com.akshaya.mindclash.debate.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.concurrent.BlockingQueue;

class DebateControllerResourceTests {
    private StartDebateRequest request() {
        return new StartDebateRequest("Demo", "ai-debater-1", null, "calm and analytical",
                "ai-debater-2", null, "calm and analytical", "moderator-1", "calm and analytical",
                List.of("judge-1", "judge-2", "judge-3"), 1);
    }

    private DebateController controller(DebateOrchestrator orchestrator) {
        return new DebateController(orchestrator, new DebateCatalog(
                new ModelProperties(List.of(new ModelProperties.ModelOption("demo", "Demo", 900L, "low")))));
    }

    @Test
    void readinessEndpointTargetsTheWaitingTurn() throws Exception {
        var turn = new java.util.concurrent.CompletableFuture<String>();
        var answer = new java.util.concurrent.CompletableFuture<String>();
        DebateController controller = controller(new DebateOrchestrator(null, null) {
            @Override public void runDebate(DebateRequest request, SseEmitter emitter, HumanTurnInput queue) {
                turn.complete(queue.beginTurn());
                try { answer.complete(queue.awaitInput()); }
                catch (Exception error) { answer.completeExceptionally(error); }
            }
        });
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
        try {
            controller.start(request(), "ready-debate");
            String id = turn.get(2, TimeUnit.SECONDS);
            assertThrows(ResponseStatusException.class, () -> controller.humanInput("early", "ready-debate"));
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/human-ready")
                    .header("X-Debate-Id", "ready-debate").header("X-Turn-Id", "stale"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isConflict());
            for (int i = 0; i < 2; i++) {
                mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/human-ready")
                        .header("X-Debate-Id", "ready-debate").header("X-Turn-Id", id))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
            }
            controller.humanInput("answer", "ready-debate");
            assertEquals("answer", answer.get(2, TimeUnit.SECONDS));
        } finally { controller.shutdown(); }
    }

    @Test
    void invalidSelectionsReturnBadRequestJson() throws Exception {
        DebateController controller = controller(null);
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders
                .standaloneSetup(controller).build();
        String body = """
                {"topic":"Demo","proDebaterId":"ai-debater-1","proPersonality":"calm and analytical",
                 "conDebaterId":"ai-debater-2","conPersonality":"calm and analytical",
                 "moderatorId":"moderator-1","moderatorPersonality":"calm and analytical",
                 "judgeIds":["judge-1","judge-2","judge-3"],"numberOfRounds":1}
                """;
        try {
            String[][] cases = {
                {body.replace("Demo", "   "), "Enter a debate topic."},
                {body.replace("ai-debater-1", "missing"), "The selected participant is unavailable."},
                {body.replace("judge-1", "moderator-1"), "The selected participant is unavailable."},
                {body.replace("ai-debater-1", "human-debater-pro"), "Enter the human debater's name."}
            };
            for (String[] invalid : cases) {
                mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/start")
                        .header("X-Debate-Id", "invalid")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(invalid[0]))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.message").value(invalid[1]));
            }
        } finally { controller.shutdown(); }
    }

    @Test
    void selectedPersonalitiesReachTheDebate() throws Exception {
        var received = new java.util.concurrent.CompletableFuture<DebateRequest>();
        DebateOrchestrator orchestrator = new DebateOrchestrator(null, null) {
            @Override public void runDebate(DebateRequest request, SseEmitter emitter, HumanTurnInput queue) {
                received.complete(request);
            }
        };
        DebateController controller = controller(orchestrator);
        try {
            controller.start(request(), "personalities");
            DebateRequest actual = received.get(2, TimeUnit.SECONDS);
            assertEquals(900L, actual.proDebater().model().maxCompletionTokens());
            assertEquals("low", actual.proDebater().model().reasoningEffort());
            assertEquals("calm and analytical", actual.proDebater().personality());
            assertEquals("calm and analytical", actual.conDebater().personality());
        } finally { controller.shutdown(); }
    }

    @Test
    void aiUsesCatalogNameAndHumanRequiresEnteredName() throws Exception {
        var received = new java.util.concurrent.CompletableFuture<DebateRequest>();
        DebateOrchestrator orchestrator = new DebateOrchestrator(null, null) {
            @Override public void runDebate(DebateRequest request, SseEmitter emitter, HumanTurnInput queue) {
                received.complete(request);
            }
        };
        DebateController controller = controller(orchestrator);
        try {
            controller.start(request(), "ai-name");
            DebateRequest aiRequest = received.get(2, TimeUnit.SECONDS);
            assertEquals("Alice", aiRequest.proDebater().name());

            StartDebateRequest missingHumanName = new StartDebateRequest(
                    "Demo", "human-debater-pro", "   ", "calm and analytical",
                    "ai-debater-2", null, "calm and analytical", "moderator-1",
                    "calm and analytical", List.of("judge-1", "judge-2", "judge-3"), 1);
            var error = assertThrows(IllegalArgumentException.class,
                    () -> controller.start(missingHumanName, "missing-name"));
            assertEquals("Enter the human debater's name.", error.getMessage());
        } finally {
            controller.shutdown();
        }
    }

    @Test
    void fullQueueRejectsImmediatelyAndCancellationInterruptsWorker() throws Exception {
        CountDownLatch started = new CountDownLatch(1), stopped = new CountDownLatch(1);
        DebateOrchestrator orchestrator = new DebateOrchestrator(null, null) {
            @Override public void runDebate(DebateRequest request, SseEmitter emitter, HumanTurnInput queue) {
            queue.markReady(queue.beginTurn());
            started.countDown();
            try { new CountDownLatch(1).await(); }
            catch (InterruptedException expected) { stopped.countDown(); }
            }
        };
        DebateController controller = controller(orchestrator);
        try {
            controller.start(request(), "one");
            assertTrue(started.await(2, TimeUnit.SECONDS));
            controller.humanInput("first", "one");
            assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
                var error = assertThrows(ResponseStatusException.class,
                        () -> controller.humanInput("second", "one"));
                assertEquals(409, error.getStatusCode().value());
                controller.cancelDebate("one");
            });
            assertTrue(stopped.await(2, TimeUnit.SECONDS));
        } finally { controller.shutdown(); }
    }

    @Test
    void fifthConcurrentDebateIsRejectedAndDuplicateDoesNotReplaceSession() throws Exception {
        CountDownLatch started = new CountDownLatch(4);
        DebateOrchestrator orchestrator = new DebateOrchestrator(null, null) {
            @Override public void runDebate(DebateRequest request, SseEmitter emitter, HumanTurnInput queue) {
            queue.markReady(queue.beginTurn());
            started.countDown();
            try { new CountDownLatch(1).await(); }
            catch (InterruptedException expected) { }
            }
        };
        DebateController controller = controller(orchestrator);
        try {
            for (int i = 0; i < 4; i++) controller.start(request(), "debate-" + i);
            assertTrue(started.await(2, TimeUnit.SECONDS));
            var busy = assertThrows(ResponseStatusException.class,
                    () -> controller.start(request(), "fifth"));
            assertEquals(429, busy.getStatusCode().value());
            var duplicate = assertThrows(ResponseStatusException.class,
                    () -> controller.start(request(), "debate-0"));
            assertEquals(409, duplicate.getStatusCode().value());
        } finally { controller.shutdown(); }
    }
}
