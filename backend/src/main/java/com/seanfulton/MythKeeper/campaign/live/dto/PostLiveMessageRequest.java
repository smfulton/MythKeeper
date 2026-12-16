package com.seanfulton.MythKeeper.campaign.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A chat line or a command: /roll, /gmroll, /selfroll, /w, /me, /note, /pubnote, /dmnote.
 * {@code speakAs} is optional; it applies to chat, emotes, whispers and rolls.
 */
public record PostLiveMessageRequest(

        @NotBlank(message = "Message is empty")
        @Size(max = 2000, message = "Message must be 2000 characters or fewer")
        String text,

        SpeakAs speakAs

) {}
