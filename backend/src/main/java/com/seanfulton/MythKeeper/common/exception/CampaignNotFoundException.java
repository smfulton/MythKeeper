package com.seanfulton.MythKeeper.common.exception;

public class CampaignNotFoundException
        extends RuntimeException {

    public CampaignNotFoundException(
            Long campaignId
    ) {
        super(
            "Campaign not found: " + campaignId
        );
    }
}