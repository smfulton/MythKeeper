package com.seanfulton.MythKeeper.auth.dto;

import com.seanfulton.MythKeeper.user.dto.UserResponse;

public record AuthResponse(
        String token,
        UserResponse user
) {}