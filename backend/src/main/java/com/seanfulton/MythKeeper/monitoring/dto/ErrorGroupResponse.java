package com.seanfulton.MythKeeper.monitoring.dto;

import java.time.Instant;

/** One kind of error. {@code id} is a hash of what makes it that kind; {@code source} is SERVER or BROWSER. */
public record ErrorGroupResponse(
        String id,
        String source,
        String place,
        String title,
        String detail,
        int times,
        int timesLastDay,
        Instant firstAt,
        Instant lastAt
) {}
