package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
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
        /** The picture's id, for its address; null when there is none. */
        String imageId,
        double x,
        double y,
        CreatureSize creatureSize,
        /** Squares along each side: 0.5 to 6. */
        double size,
        /** For the GM only: the character's or NPC's own size, or the one an enemy was added with. */
        CreatureSize normalSize,
        int rotation,
        boolean hidden,
        boolean locked,
        Integer hp,
        Integer maxHp,
        Health health,
        List<String> conditions,
        /** The score this token acts at; null when it isn't in the order. */
        Integer initiative,
        /** GM only: the enemy group it is in; null when none. */
        String groupId,
        String groupName,
        /** Everyone: the group's colour on the map (amber, cyan, …), or null. */
        String groupColor,
        /** GM only: what players see as its name, when it differs; null when it doesn't. */
        String playerName,
        long version
) {
    /** For the table screen. */
    public MapTokenResponse withoutOwner() {
        return new MapTokenResponse(id, mapId, kind, number, code, name, characterId, npcId, null, imageId, x, y,
                creatureSize, size, normalSize, rotation, hidden, locked, hp, maxHp, health, conditions, initiative,
                groupId, groupName, groupColor, playerName, version);
    }

    public enum Health {
        BLOODIED,
        DOWN
    }
}
