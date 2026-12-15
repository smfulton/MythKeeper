package com.seanfulton.MythKeeper.campaign.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A chat line or a command: /roll, /gmroll, /note, /pubnote, /dmnote. */
public record PostLiveMessageRequest(

        @NotBlank(message = "Message is empty")
        @Size(max = 2000, message = "Message must be 2000 characters or fewer")
        String text

) {}
