package com.seanfulton.MythKeeper.campaign.live.service;

import java.util.Set;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;

/**
 * An event to push once the transaction commits. Table events go to the campaign topic;
 * otherwise only to the listed usernames.
 */
public record LiveDelivery(LiveEvent event, boolean toTable, Set<String> usernames) {

    public static LiveDelivery toTable(LiveEvent event) {
        return new LiveDelivery(event, true, Set.of());
    }

    public static LiveDelivery toUsers(LiveEvent event, Set<String> usernames) {
        return new LiveDelivery(event, false, Set.copyOf(usernames));
    }
}
