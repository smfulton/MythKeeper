package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.live.entity.SpeakerKind;

/** One choice in the "speak as" picker. {@code id} is null for USER. */
public record SpeakerOption(SpeakerKind kind, String id, String name) {}
