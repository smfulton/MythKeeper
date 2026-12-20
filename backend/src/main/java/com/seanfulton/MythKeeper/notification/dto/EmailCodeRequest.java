package com.seanfulton.MythKeeper.notification.dto;

import jakarta.validation.constraints.Size;

/** The browser's time zone: kept for emails if the account has none yet. */
public record EmailCodeRequest(

        @Size(max = 50, message = "Unknown time zone")
        String timeZone

) {}
