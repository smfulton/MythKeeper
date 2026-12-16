package com.seanfulton.MythKeeper.campaign.map.token.dto;

import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;

import jakarta.validation.constraints.NotNull;

/**
 * Places a token: a character (PC + characterId), an NPC (NPC + npcId), or enemies (ENEMY + name,
 * with count 1..20: "Goblin" × 3 makes Goblin 1, Goblin 2 and Goblin 3). x and y are fractions of
 * the map (0..1); further enemies are laid out beside the first.
 */
public record AddTokensRequest(
        @NotNull(message = "Kind is required") TokenKind kind,
        Long characterId,
        Long npcId,
        String name,
        Integer count,
        double x,
        double y,
        Integer hp,
        Integer maxHp,
        Boolean hidden
) {}
