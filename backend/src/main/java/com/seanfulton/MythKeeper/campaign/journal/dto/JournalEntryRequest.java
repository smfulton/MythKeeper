package com.seanfulton.MythKeeper.campaign.journal.dto;

import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code sessionId}: the session it is about, or null. */
public record JournalEntryRequest(
        @NotBlank(message = "Give the entry a title")
        @Size(max = 150, message = "The title must be 150 characters or fewer") String title,
        @Size(max = 50_000, message = "An entry must be 50,000 characters or fewer") String body,
        boolean shared,
        @PublicId(GameSession.class) Long sessionId
) {}
