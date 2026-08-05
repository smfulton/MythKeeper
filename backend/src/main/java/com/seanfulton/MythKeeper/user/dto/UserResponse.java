package com.seanfulton.MythKeeper.user.dto;

public record UserResponse(
    Long id,
    String username,
    String displayName
) {}