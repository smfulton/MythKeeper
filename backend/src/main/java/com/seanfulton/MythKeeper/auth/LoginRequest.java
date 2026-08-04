package com.seanfulton.MythKeeper.auth;

public record LoginRequest(
        String username,
        String password
) {}