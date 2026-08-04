package com.seanfulton.MythKeeper.auth;

public record RegisterRequest(
        String username,
        String email,
        String password,
        String displayName
) {}