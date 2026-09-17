package com.akshaya.mindclash.debate;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HumanTurnInputTests {
    @Test void onlyOneSubmissionIsAcceptedPerWaitingTurn() throws Exception {
        var input = new HumanTurnInput();
        assertFalse(input.submit("too early"));
        input.markReady(input.beginTurn());
        assertFalse(input.submit("  "));
        assertTrue(input.submit("first"));
        assertFalse(input.submit("duplicate"));
        assertEquals("first",input.awaitInput());
        assertFalse(input.submit("between turns"));
        input.markReady(input.beginTurn());
        assertTrue(input.submit("next"));
        assertEquals("next",input.awaitInput());
    }
    @Test void endingATurnRejectsFurtherInput() {
        var input = new HumanTurnInput();
        input.markReady(input.beginTurn()); input.endTurn();
        assertFalse(input.submit("late"));
    }

    @Test void readinessIsRequiredAndOldTurnsAreRejected() throws Exception {
        var input = new HumanTurnInput();
        String old = input.beginTurn();
        assertFalse(input.submit("before panel"));
        assertFalse(input.markReady("wrong"));
        String current = input.beginTurn();
        assertFalse(input.markReady(old));
        assertTrue(input.markReady(current));
        assertTrue(input.markReady(current));
        assertTrue(input.submit("answer"));
        assertEquals("answer", input.awaitInput());
        assertFalse(input.markReady(current));
    }

    @Test void delayedReadinessDoesNotConsumeResponseTime() throws Exception {
        var input = new HumanTurnInput(java.time.Duration.ofSeconds(2), java.time.Duration.ofMillis(50));
        String turn = input.beginTurn();
        Thread.sleep(100);
        input.markReady(turn);
        input.submit("answer");
        assertEquals("answer", input.awaitInput());
    }

    @Test void missingReadinessAndMissingInputBothTimeOut() {
        var input = new HumanTurnInput(java.time.Duration.ofMillis(10), java.time.Duration.ofMillis(10));
        input.beginTurn();
        assertThrows(java.util.concurrent.TimeoutException.class, input::awaitInput);
        input.markReady(input.beginTurn());
        assertThrows(java.util.concurrent.TimeoutException.class, input::awaitInput);
        assertFalse(input.submit("late"));
    }

    @Test void duplicateReadinessDoesNotExtendDeadline() throws Exception {
        var input = new HumanTurnInput(java.time.Duration.ofSeconds(1), java.time.Duration.ofMillis(20));
        String turn = input.beginTurn();
        input.markReady(turn);
        Thread.sleep(40);
        input.markReady(turn);
        assertThrows(java.util.concurrent.TimeoutException.class, input::awaitInput);
    }

    @Test void cancellationInterruptsReadinessWait() throws Exception {
        var input = new HumanTurnInput();
        input.beginTurn();
        var interrupted = new java.util.concurrent.CountDownLatch(1);
        Thread worker = new Thread(() -> {
            try { input.awaitInput(); }
            catch (InterruptedException expected) { interrupted.countDown(); }
            catch (java.util.concurrent.TimeoutException unexpected) { }
        });
        worker.start();
        worker.interrupt();
        worker.join(1000);
        assertFalse(worker.isAlive());
        assertEquals(0, interrupted.getCount());
    }
}
