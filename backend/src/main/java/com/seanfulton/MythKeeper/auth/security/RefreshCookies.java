package com.seanfulton.MythKeeper.auth.security;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The refresh token's cookie: httpOnly, so page scripts (and anything injected into them) can
 * never read it. Scoped to /api/v1 and only sent by requests that ask for credentials (sign-in,
 * refresh, sign-out, password change).
 *
 * SameSite defaults to Lax, which suits a frontend and API on the same site (localhost:5173 and
 * localhost:8080 count as one site). If they end up on different sites, set
 * app.auth.cookie-same-site=None (which needs Secure).
 */
@Component
public class RefreshCookies {

    public static final String NAME = "mk_refresh";

    static final String PATH = "/api/v1";

    private final boolean secure;

    private final String sameSite;

    public RefreshCookies(
            @Value("${app.auth.cookie-secure:true}") boolean secure,
            @Value("${app.auth.cookie-same-site:Lax}") String sameSite
    ) {
        this.secure = secure;
        this.sameSite = sameSite;
    }

    public ResponseCookie create(String token, Duration lifetime) {
        return base(token).maxAge(lifetime).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(0).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(PATH);
    }
}
