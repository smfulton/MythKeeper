package com.seanfulton.MythKeeper.campaign.map.token.service;

import com.seanfulton.MythKeeper.campaign.map.fog.FogMask;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;

/**
 * Which players may know of a token on a map the table sees (GMs know of them all). One that a GM hid:
 * nobody. One whose middle is in the fog: only who plays it, so they can find themselves and walk out.
 * Any other: everyone.
 */
public record TokenSight(boolean everyone, String owner) {

    static TokenSight of(MapToken token) {
        if (token.isHidden()) {
            return new TokenSight(false, null);
        }
        if (FogMask.shows(token.getMap(), token.getX(), token.getY())) {
            return new TokenSight(true, null);
        }
        return new TokenSight(false, token.getKind() == TokenKind.PC && token.getCharacter().getOwner() != null
                ? token.getCharacter().getOwner().getUsername() : null);
    }

    boolean includes(String username) {
        return everyone || (owner != null && owner.equals(username));
    }
}
