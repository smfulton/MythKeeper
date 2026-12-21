package com.seanfulton.MythKeeper.common.ratelimit;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * At most {@code max} actions per key in any {@code windowMillis}. In memory, so it is per server
 * and starts afresh when that restarts.
 */
public class RateLimiter {

    private final int max;

    private final long windowMillis;

    private final LongSupplier clock;

    private final Map<String, Deque<Long>> recent = new ConcurrentHashMap<>();

    public RateLimiter(int max, long windowMillis, LongSupplier clock) {
        this.max = max;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    /** Records the action and returns true, or returns false when the key is over its limit. */
    public boolean tryAcquire(String key) {
        return acquire(key) == 0;
    }

    /** Records the action and returns 0, or returns in how many milliseconds the key may try again. */
    public long acquire(String key) {
        long now = clock.getAsLong();
        long[] wait = {0};
        recent.compute(key, (k, times) -> {
            Deque<Long> list = times == null ? new ArrayDeque<>() : times;
            while (!list.isEmpty() && now - list.peekFirst() >= windowMillis) {
                list.pollFirst();
            }
            if (list.size() < max) {
                list.addLast(now);
            } else {
                wait[0] = Math.max(1, list.peekFirst() + windowMillis - now);
            }
            return list;
        });
        // Keep the map small: drop keys that have gone quiet.
        if (recent.size() > 10_000) {
            recent.entrySet().removeIf(entry -> entry.getValue().isEmpty()
                    || now - entry.getValue().peekLast() >= windowMillis);
        }
        return wait[0];
    }
}
