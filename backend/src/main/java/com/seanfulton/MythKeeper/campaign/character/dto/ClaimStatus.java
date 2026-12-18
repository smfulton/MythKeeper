package com.seanfulton.MythKeeper.campaign.character.dto;

public enum ClaimStatus {
    UNCLAIMED,
    /** A player asked for it; a GM has to approve. */
    PENDING,
    CLAIMED
}
