package com.seanfulton.MythKeeper.monitoring.dto;

import jakarta.validation.constraints.Size;

/** What the web app says about an error in it. {@code page} is an address without its ids. */
public record BrowserErrorRequest(
        @Size(max = 100) String type,
        @Size(max = 1000) String message,
        @Size(max = 10000) String stack,
        @Size(max = 200) String page
) {}
