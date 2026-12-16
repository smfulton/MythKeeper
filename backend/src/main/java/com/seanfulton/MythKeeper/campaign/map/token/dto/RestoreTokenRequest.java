package com.seanfulton.MythKeeper.campaign.map.token.dto;

import java.util.List;

import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;

import jakarta.validation.constraints.NotNull;

/** Puts a removed token back exactly as it was, with its number (the GM's undo). */
public record RestoreTokenRequest(
        @NotNull TokenKind kind,
        int number,
        Long characterId,
        Long npcId,
        String name,
        double x,
        double y,
        int size,
        int rotation,
        boolean hidden,
        boolean locked,
        Integer hp,
        Integer maxHp,
        List<String> conditions
) {}
