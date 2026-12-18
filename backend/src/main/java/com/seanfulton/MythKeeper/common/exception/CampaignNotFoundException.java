package com.seanfulton.MythKeeper.common.exception;

/** Also thrown when the campaign exists but the user isn't a member: both look the same to them. */
public class CampaignNotFoundException extends RuntimeException {

    public CampaignNotFoundException() {
        super("Campaign not found");
    }
}
