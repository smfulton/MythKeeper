package com.seanfulton.MythKeeper.auth.dto;

import com.seanfulton.MythKeeper.user.dto.UserResponse;

/**
 * A short-lived access token (send it as "Authorization: Bearer ...") and who it is for.
 * The refresh token is never in the body: it comes as the httpOnly mk_refresh cookie.
 */
public record AuthResponse(
        String token,
        UserResponse user,
        long expiresIn
) {}