package com.seanfulton.MythKeeper.user.dto;

import java.util.List;

/**
 * The checklist for new people. What is done is read from what exists, so nothing has to be ticked by hand.
 *
 * @param hidden finished or skipped; the rest is empty then
 * @param gm whether the steps are a GM's or a player's; null while they are in no campaign
 * @param campaign where the steps lead: their newest campaign in that role
 */
public record FirstStepsResponse(boolean hidden, Boolean gm, CampaignRef campaign, List<Step> steps) {

    public record CampaignRef(String id, String name) {}

    public record Step(Kind kind, boolean done) {}

    public enum Kind {
        CREATE_CAMPAIGN, INVITE_PLAYERS, ADD_MAP, RUN_SESSION,
        JOIN_CAMPAIGN, SESSION_ZERO, GET_CHARACTER, ROLL_DICE, PICK_DICE
    }

    public static FirstStepsResponse gone() {
        return new FirstStepsResponse(true, null, null, List.of());
    }
}
