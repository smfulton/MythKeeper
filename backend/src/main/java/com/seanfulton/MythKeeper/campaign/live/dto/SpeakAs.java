package com.seanfulton.MythKeeper.campaign.live.dto;

import com.seanfulton.MythKeeper.campaign.live.entity.SpeakerKind;

/** Who to post as: yourself (USER, or leave it out), one of your characters, or (GM) an NPC. */
public record SpeakAs(SpeakerKind kind, String id) {}
