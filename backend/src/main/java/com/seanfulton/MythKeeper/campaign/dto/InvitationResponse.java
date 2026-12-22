package com.seanfulton.MythKeeper.campaign.dto;

/**
 * What someone with an invite code is told before they join, signed in or not. Nothing else about the campaign.
 *
 * @param invitedBy the display name of who made the invite, or null if it isn't known
 * @param asGm they would join as a GM
 * @param campaignId only for someone who is in the campaign already
 */
public record InvitationResponse(String campaignName, String invitedBy, boolean asGm, String campaignId) {}
