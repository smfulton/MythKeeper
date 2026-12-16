package com.seanfulton.MythKeeper.campaign.map.token.entity;

/** What a token stands for; also its letter in the token code (P1, N1, E1). */
public enum TokenKind {
    PC("P"),
    NPC("N"),
    ENEMY("E");

    private final String letter;

    TokenKind(String letter) {
        this.letter = letter;
    }

    public String letter() {
        return letter;
    }
}
