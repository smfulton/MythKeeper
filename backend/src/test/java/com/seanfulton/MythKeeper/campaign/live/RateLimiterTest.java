package com.seanfulton.MythKeeper.campaign.live;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.campaign.live.service.RateLimiter;

class RateLimiterTest {

    @Test
    void allowsMaxPerWindow_perKey_andRecoversAsTheWindowSlides() {
        AtomicLong now = new AtomicLong(1_000);
        RateLimiter limiter = new RateLimiter(3, 1_000, now::get);

        assertTrue(limiter.tryAcquire("a"));
        now.addAndGet(100);
        assertTrue(limiter.tryAcquire("a"));
        assertTrue(limiter.tryAcquire("a"));
        assertFalse(limiter.tryAcquire("a"));
        assertTrue(limiter.tryAcquire("b"), "another key has its own allowance");

        now.set(2_000); // the first one has left the window
        assertTrue(limiter.tryAcquire("a"));
        assertFalse(limiter.tryAcquire("a"));

        now.set(3_200);
        assertTrue(limiter.tryAcquire("a"));
    }

    @Test
    void refusedAttemptsDoNotCount() {
        AtomicLong now = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(1, 1_000, now::get);
        assertTrue(limiter.tryAcquire("a"));
        for (int i = 0; i < 10; i++) {
            now.addAndGet(50);
            assertFalse(limiter.tryAcquire("a"));
        }
        now.set(1_000);
        assertTrue(limiter.tryAcquire("a"));
    }
}
