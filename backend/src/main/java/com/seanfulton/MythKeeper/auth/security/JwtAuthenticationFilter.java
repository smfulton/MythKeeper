package com.seanfulton.MythKeeper.auth.security;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Reads a "Bearer" token, verifies it, and puts the username into the security context.
 * Invalid, expired or orphaned tokens leave the request unauthenticated; the security
 * config then answers 401 for protected routes.
 */
@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokens;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository, RefreshTokenService refreshTokens) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.refreshTokens = refreshTokens;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null
                && authHeader.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            authenticate(authHeader.substring(BEARER_PREFIX.length()));
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(String token) {
        String username;
        UUID signIn;

        try {
            username = jwtService.extractUsername(token);
            signIn = jwtService.extractSignIn(token);
        } catch (JwtException | IllegalArgumentException ex) {
            // Not which page: with the time, it could give away who tapped the X-card.
            log.debug("Rejected JWT: {}", ex.getMessage());
            return;
        }

        Optional<User> user = userRepository.findByUsername(username);

        if (user.isEmpty() || !user.get().isEnabled()) {
            log.debug("JWT subject '{}' is missing or disabled", username);
            return;
        }

        if (signIn != null && !refreshTokens.isLive(signIn)) {
            log.debug("JWT of '{}' belongs to a sign-in that was ended", username);
            return;
        }

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                )
        );
    }
}
