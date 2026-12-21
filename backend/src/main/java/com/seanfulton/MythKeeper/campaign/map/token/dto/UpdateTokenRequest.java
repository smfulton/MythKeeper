package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;

/**
 * Changes a token; a null field is left as it is. {@code clearHp} removes HP tracking,
 * {@code clearInitiative} takes the token out of the initiative order.
 * {@code size} is the squares along each side; left out, it is the usual one for {@code creatureSize}.
 * Players may change only {@code conditions}, and only on their own character's token.
 */
public record UpdateTokenRequest(
        String name,
        Boolean hidden,
        Boolean locked,
        CreatureSize creatureSize,
        Double size,
        Integer rotation,
        Integer hp,
        Integer maxHp,
        Boolean clearHp,
        List<String> conditions,
        Integer initiative,
        Boolean clearInitiative,
        /** Enemies: the name players see; "" shows them the GM's again. */
        String playerName
) {}
