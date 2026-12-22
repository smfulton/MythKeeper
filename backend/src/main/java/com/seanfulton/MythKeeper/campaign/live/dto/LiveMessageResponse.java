package com.seanfulton.MythKeeper.campaign.live.dto;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.SpeakerKind;
import com.seanfulton.MythKeeper.user.dto.DiceSkin;

/** The same payload goes to everyone allowed to read the message. */
public record LiveMessageResponse(
        String id,
        String liveSessionId,
        LiveMessageKind kind,
        LiveAudience audience,
        /** Null for system messages. */
        String authorUsername,
        String authorName,
        /** Shown instead of authorName when set (a character or NPC). */
        String speakerName,
        SpeakerKind speakerKind,
        /** Whispers only. */
        String recipientUsername,
        String recipientName,
        String text,
        String rollExpression,
        /** The total when the message holds exactly one roll. */
        Integer rollTotal,
        String rollBreakdown,
        /** Every die of every roll; null for older messages. */
        RollDetail rollDetail,
        /** How the author's dice look now; null without a roll, and for the look everyone starts with. */
        DiceSkin dice,
        LocalDateTime createdAt
) {
    /** For the table screen. */
    public LiveMessageResponse withoutUsernames() {
        return new LiveMessageResponse(id, liveSessionId, kind, audience, null, authorName, speakerName, speakerKind,
                null, recipientName, text, rollExpression, rollTotal, rollBreakdown, rollDetail, dice, createdAt);
    }
}
