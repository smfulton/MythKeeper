package com.seanfulton.MythKeeper.user.dto;

public record UserResponse(
    String username,
    String displayName,
    /** For emails; null if it isn't known. The app itself shows times in the browser's zone. */
    String timeZone,
    /** Null while they have the dice everyone starts with. */
    DiceSkin dice
) {}