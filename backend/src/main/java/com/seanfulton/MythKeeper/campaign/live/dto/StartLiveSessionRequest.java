package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.Size;

/**
 * Body for starting a live session. Give gameSessionId to continue an existing session
 * log entry; otherwise a new entry is created with the next number (title optional,
 * defaults to "Session N").
 */
public record StartLiveSessionRequest(

        @PublicId(GameSession.class) Long gameSessionId,

        @Size(max = 150, message = "Title must be 150 characters or fewer")
        String title

) {}
