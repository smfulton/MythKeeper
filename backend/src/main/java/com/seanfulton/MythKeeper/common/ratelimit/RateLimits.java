package com.seanfulton.MythKeeper.common.ratelimit;

import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import com.seanfulton.MythKeeper.common.exception.TooManyRequestsException;

/** Counts what each {@link Limit} is about, and refuses what is over it. */
@Component
public class RateLimits {

    private final Map<Limit, RateLimiter> limiters = new EnumMap<>(Limit.class);

    public RateLimits(Environment settings, Clock clock) {
        for (Limit limit : Limit.values()) {
            int max = settings.getProperty(limit.setting, Integer.class, limit.max);
            if (max > 0) {
                limiters.put(limit, new RateLimiter(max, limit.window.toMillis(), clock::millis));
            }
        }
    }

    /** Counts it for this person or address, or throws 429 saying when to try again. */
    public void require(Limit limit, String who) {
        RateLimiter limiter = limiters.get(limit);
        long wait = limiter == null ? 0 : limiter.acquire(who);
        if (wait > 0) {
            long seconds = (wait + 999) / 1000;
            throw new TooManyRequestsException(limit.message + " Try again in " + inWords(seconds) + ".", seconds);
        }
    }

    static String inWords(long seconds) {
        if (seconds < 60) {
            return seconds == 1 ? "1 second" : seconds + " seconds";
        }
        long minutes = (seconds + 59) / 60;
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }
}
