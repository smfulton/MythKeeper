package com.seanfulton.MythKeeper.campaign.entity;

/**
 * Who can see a piece of campaign content. Shared by sessions and, later, NPCs,
 * quests and locations.
 *
 * PUBLIC: every campaign member. GM_ONLY: the campaign OWNER and DMs.
 */
public enum Visibility {
    PUBLIC,
    GM_ONLY;

    /** OWNER and DM run the game, so they see GM-only content and GM notes. */
    public static boolean isGameMaster(CampaignRole role) {
        return role == CampaignRole.OWNER || role == CampaignRole.DM;
    }

    public boolean isVisibleTo(CampaignRole role) {
        return this == PUBLIC || isGameMaster(role);
    }
}
