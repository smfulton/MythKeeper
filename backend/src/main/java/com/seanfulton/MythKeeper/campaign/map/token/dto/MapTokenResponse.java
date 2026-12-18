package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;

/**
 * A token as one viewer may see it. Players never get hidden tokens, and get hp / maxHp only for
 * their own character's token; everyone gets {@code health} (BLOODIED at half HP or less, DOWN at 0).
 */
public record MapTokenResponse(
        String id,
        String mapId,
        TokenKind kind,
        int number,
        /** "P1", "N2", "E3". */
        String code,
        String name,
        String characterId,
        String npcId,
        /** PC tokens: who plays the character (they may move it). */
        String ownerUsername,
        double x,
        double y,
        int size,
        int rotation,
        boolean hidden,
        boolean locked,
        Integer hp,
        Integer maxHp,
        Health health,
        List<String> conditions,
        /** The score this token acts at; null when it isn't in the order. */
        Integer initiative,
        long version
) {
    public enum Health {
        BLOODIED,
        DOWN
    }
}
