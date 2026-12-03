package com.payinsight.security;

import com.payinsight.exception.TooManyAttemptsException;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Slows down password guessing: after N failures for one name within a time window, further attempts are refused. */
public class LoginRateLimiter {

    private static final int MAX_TRACKED_KEYS = 5000;

    private final int maxFailures;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Long>> failures = new HashMap<>();

    public LoginRateLimiter(int maxFailures, Duration window, Clock clock) {
        this.maxFailures = maxFailures;
        this.window = window;
        this.clock = clock;
    }

    public synchronized void checkAllowed(String key) {
        Deque<Long> recent = recent(key);
        if (recent.size() >= maxFailures) {
            throw new TooManyAttemptsException("Too many failed attempts. Try again in a few minutes.");
        }
    }

    public synchronized void recordFailure(String key) {
        if (failures.size() >= MAX_TRACKED_KEYS) {
            failures.values().removeIf(d -> prune(d).isEmpty());
        }
        if (failures.size() < MAX_TRACKED_KEYS) {
            failures.computeIfAbsent(key.toLowerCase(), k -> new ArrayDeque<>()).addLast(clock.millis());
        }
    }

    public synchronized void recordSuccess(String key) {
        failures.remove(key.toLowerCase());
    }

    private Deque<Long> recent(String key) {
        Deque<Long> d = failures.get(key.toLowerCase());
        return d == null ? new ArrayDeque<>() : prune(d);
    }

    private Deque<Long> prune(Deque<Long> d) {
        long limit = clock.millis() - window.toMillis();
        while (!d.isEmpty() && d.peekFirst() < limit) {
            d.removeFirst();
        }
        return d;
    }
}
