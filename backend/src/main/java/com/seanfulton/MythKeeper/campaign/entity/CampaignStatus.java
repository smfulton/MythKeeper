package com.seanfulton.MythKeeper.campaign.entity;

/** Where a campaign is in its life. Anything but ACTIVE is read-only. */
public enum CampaignStatus {
    ACTIVE,
    /** The story is finished. */
    COMPLETED,
    /** Put away, finished or not. */
    ARCHIVED;

    public boolean isReadOnly() {
        return this != ACTIVE;
    }
}
