package com.akshaya.mindclash.debate;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** One accepted argument per ready human turn. */
public class HumanTurnInput {
    private final ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(1);
    private final ArrayBlockingQueue<Long> readiness = new ArrayBlockingQueue<>(1);
    private final long readyWaitNanos;
    private final long responseWaitNanos;
    private String turnId;
    private boolean accepting;
    private boolean ready;
    private long readyDeadline;
    private long responseDeadline;

    public HumanTurnInput() {
        this(Duration.ofMinutes(5), Duration.ofMinutes(3));
    }

    HumanTurnInput(Duration readyWait, Duration responseWait) {
        readyWaitNanos = readyWait.toNanos();
        responseWaitNanos = responseWait.toNanos();
    }

    public synchronized String beginTurn() {
        endTurn();
        turnId = UUID.randomUUID().toString();
        readyDeadline = System.nanoTime() + readyWaitNanos;
        return turnId;
    }

    // Start the deadline once per turn.
    public synchronized boolean markReady(String id) {
        if (turnId == null || !turnId.equals(id)) return false;
        if (ready) return true;
        if (System.nanoTime() - readyDeadline >= 0) return false;
        ready = true;
        accepting = true;
        responseDeadline = System.nanoTime() + responseWaitNanos;
        readiness.offer(responseDeadline);
        return true;
    }

    public synchronized boolean submit(String text) {
        if (!accepting || System.nanoTime() - responseDeadline >= 0 || text == null || text.isBlank()) return false;
        accepting = false;
        return queue.offer(text);
    }

    public String awaitInput() throws InterruptedException, TimeoutException {
        try {
            Long deadline = readiness.poll(readyWaitNanos, TimeUnit.NANOSECONDS);
            if (deadline == null) throw new TimeoutException("Human turn readiness timed out.");
            String text = queue.poll(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (text == null) throw new TimeoutException("Human turn timed out.");
            return text;
        } finally {
            endTurn();
        }
    }

    public synchronized void endTurn() {
        turnId = null;
        accepting = false;
        ready = false;
        queue.clear();
        readiness.clear();
    }
}
