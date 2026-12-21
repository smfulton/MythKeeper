package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenGroup;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.common.publicid.PublicId;

import jakarta.validation.constraints.NotNull;

/** Puts a removed token back exactly as it was, with its number (the GM's undo). */
public record RestoreTokenRequest(
        @NotNull TokenKind kind,
        int number,
        @PublicId(PlayerCharacter.class) Long characterId,
        @PublicId(Npc.class) Long npcId,
        String name,
        double x,
        double y,
        @NotNull CreatureSize creatureSize,
        double size,
        /** Enemies only. */
        CreatureSize normalSize,
        int rotation,
        boolean hidden,
        boolean locked,
        Integer hp,
        Integer maxHp,
        List<String> conditions,
        Integer initiative,
        /** Enemies only. Without it, or when the picture is gone, the plain circle comes back. */
        @PublicId(TokenImage.class) Long imageId,
        /** Enemies only: the group it was in, if that still exists. */
        @PublicId(TokenGroup.class) Long groupId,
        String playerName
) {}
