package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

/**
 * Changes a token; a null field is left as it is. {@code clearHp} removes HP tracking,
 * {@code clearInitiative} takes the token out of the initiative order.
 * Players may change only {@code conditions}, and only on their own character's token.
 */
public record UpdateTokenRequest(
        String name,
        Boolean hidden,
        Boolean locked,
        Integer size,
        Integer rotation,
        Integer hp,
        Integer maxHp,
        Boolean clearHp,
        List<String> conditions,
        Integer initiative,
        Boolean clearInitiative
) {}
