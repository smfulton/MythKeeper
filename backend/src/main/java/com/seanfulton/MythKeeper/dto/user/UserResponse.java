package com.seanfulton.MythKeeper.dto.user;

public record UserResponse(
    Long id,
    String username,
    String displayName
) {}