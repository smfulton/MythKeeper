package com.seanfulton.MythKeeper.campaign.map.token.dto;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotNull;

/**
 * Places a token: a character (PC + characterId), an NPC (NPC + npcId), or enemies (ENEMY + name,
 * with count 1..50: "Goblin" × 3 makes Goblin 1, Goblin 2 and Goblin 3). x and y are fractions of
 * the map (0..1); several enemies are laid out in a block around it, and grouped. {@code creatureSize} is for enemies
 * (the default is Medium); characters and NPCs bring their own.
 */
public record AddTokensRequest(
        @NotNull(message = "Kind is required") TokenKind kind,
        @PublicId(PlayerCharacter.class) Long characterId,
        @PublicId(Npc.class) Long npcId,
        String name,
        Integer count,
        double x,
        double y,
        Integer hp,
        Integer maxHp,
        Boolean hidden,
        CreatureSize creatureSize,
        /** Enemies: max HP rolled for each, like "2d8+2", in place of maxHp. */
        String hpDice,
        /** Enemies: the name players see in place of name (numbered the same way). */
        String playerName
) {}
