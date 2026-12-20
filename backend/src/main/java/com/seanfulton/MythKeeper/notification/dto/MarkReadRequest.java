package com.seanfulton.MythKeeper.notification.dto;

import java.util.Set;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The public ids of the ones the reader has seen. One that came in meanwhile stays unread. */
public record MarkReadRequest(

        @NotNull(message = "Say which notifications")
        @Size(max = 200, message = "At most 200 at a time")
        Set<String> ids

) {}
