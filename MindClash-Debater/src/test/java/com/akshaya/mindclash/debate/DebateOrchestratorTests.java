package com.akshaya.mindclash.debate;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.agents.*;
import com.akshaya.mindclash.scoring.ScoringService;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class DebateOrchestratorTests {
    private DebateRequest request(ParticipantType type) {
        var moderator = new ParticipantInfo("m", ParticipantType.MODERATOR,"Moderator",new ModelOption("demo", "Demo", 900L, "low"),"calm",null);
        var a = new ParticipantInfo("a",type,"Alice",new ModelOption("demo", "Demo", 900L, "low"),"analytical",ArgumentType.PRO);
        var b = new ParticipantInfo("b",ParticipantType.DEBATER_AI,"Bob",new ModelOption("demo", "Demo", 900L, "low"),"skeptical",ArgumentType.CON);
        var judge = new ParticipantInfo("j",ParticipantType.JUDGE,"Judge",new ModelOption("demo", "Demo", 900L, "low"),null,null);
        return new DebateRequest("Demo",moderator,a,b,judge,judge,judge,1);
    }

    @Test
    void identicalNamesKeepDistinctSidesAcrossRounds() {
        var original = request(ParticipantType.DEBATER_AI);
        var pro = new ParticipantInfo("pro", ParticipantType.DEBATER_AI, "Alex",
                original.proDebater().model(), "calm", ArgumentType.PRO);
        var con = new ParticipantInfo("con", ParticipantType.DEBATER_AI, "Alex",
                original.conDebater().model(), "calm", ArgumentType.CON);
        var debate = new DebateRequest("Demo", original.moderator(), pro, con,
                original.judge1(), original.judge2(), original.judge3(), 2);
        AtomicInteger proCalls = new AtomicInteger(), conCalls = new AtomicInteger(), judgeCalls = new AtomicInteger();
        var orchestrator = new DebateOrchestrator((model, messages) -> {
            String prompt = messages.getFirst().content();
            String history = messages.getLast().content();
            if (prompt.contains("You must argue the PRO side")) {
                assertTrue(prompt.contains("entries labeled PRO are your previous arguments"));
                assertTrue(prompt.contains("Entries labeled CON are your opponent's arguments"));
                if (proCalls.incrementAndGet() == 2) {
                    assertTrue(history.contains("PRO (Alex): pro argument"));
                    assertTrue(history.contains("CON (Alex): con argument"));
                }
                return "{\"argument\":\"pro argument\"}";
            }
            if (prompt.contains("You must argue the CON side")) {
                assertTrue(prompt.contains("entries labeled CON are your previous arguments"));
                assertTrue(prompt.contains("Entries labeled PRO are your opponent's arguments"));
                assertTrue(history.contains("PRO (Alex): pro argument"));
                conCalls.incrementAndGet();
                return "{\"argument\":\"con argument\"}";
            }
            if (prompt.contains("You are a judge")) {
                judgeCalls.incrementAndGet();
                assertTrue(history.contains("PRO (Alex): pro argument"));
                assertTrue(history.contains("CON (Alex): con argument"));
                assertTrue(prompt.contains("PRO belong to proDebater"));
                return "{" + String.join(",", java.util.List.of("logic", "evidence", "persuasion", "consistency", "clarity", "respectfulness")
                        .stream().map(c -> "\"" + c + "\":{\"proDebater\":8,\"conDebater\":6}").toList()) + "}";
            }
            return "{\"message\":\"Welcome\"}";
        }, new ScoringService());
        var emitter = new SseEmitter() {
            @Override public void send(SseEventBuilder event) { }
            @Override public void completeWithError(Throwable error) { fail(error); }
        };
        orchestrator.runDebate(debate, emitter, new HumanTurnInput());
        assertEquals(2, proCalls.get());
        assertEquals(2, conCalls.get());
        assertEquals(3, judgeCalls.get());
    }

    @Test
    void completeAiDebateRunsAllTurnsAndJudges() {
        AtomicInteger calls = new AtomicInteger(), events = new AtomicInteger();
        boolean[] completed = {false};
        var orchestrator = new DebateOrchestrator((model,messages) -> {
            assertEquals(900L, model.maxCompletionTokens());
            assertEquals("low", model.reasoningEffort());
            calls.incrementAndGet();
            if (messages.get(0).content().contains("You are a judge")) {
                return "{" + String.join(",", java.util.List.of("logic", "evidence", "persuasion", "consistency", "clarity", "respectfulness")
                        .stream().map(c -> "\"" + c + "\":{\"proDebater\":8,\"conDebater\":6}").toList()) + "}";
            }
            return "{\"message\":\"Hello\",\"argument\":\"My argument\"}";
        },new ScoringService());
        var emitter = new SseEmitter() {
            @Override public void send(SseEventBuilder event) {events.incrementAndGet();}
            @Override public void complete() {completed[0]=true;}
            @Override public void completeWithError(Throwable error) {fail(error);}
        };
        orchestrator.runDebate(request(ParticipantType.DEBATER_AI),emitter,new HumanTurnInput());
        assertEquals(7,calls.get());
        assertEquals(5,events.get());
        assertTrue(completed[0]);
    }

    @Test
    void interruptStopsARealHumanWaitWithoutAdditionalProviderCalls() throws Exception {
        AtomicInteger calls=new AtomicInteger();
        CountDownLatch humanTurn=new CountDownLatch(1);
        AtomicInteger events=new AtomicInteger();
        var orchestrator=new DebateOrchestrator((model,messages)->{
            calls.incrementAndGet();return "{\"message\":\"Hello\"}";
        },new ScoringService());
        var emitter=new SseEmitter(){
            @Override public void send(SseEventBuilder event){if(events.incrementAndGet()==2)humanTurn.countDown();}
        };
        Thread worker=new Thread(()->orchestrator.runDebate(request(ParticipantType.DEBATER_HUMAN),emitter,new HumanTurnInput()));
        worker.start();
        try {
            assertTrue(humanTurn.await(2,TimeUnit.SECONDS));
            worker.interrupt();worker.join(2000);
            assertFalse(worker.isAlive());assertEquals(1,calls.get());
        } finally {worker.interrupt();worker.join(2000);}
    }
}
