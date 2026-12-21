package com.seanfulton.MythKeeper.auth.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private static final String SIGN_IN = "sid";

    private final SecretKey key;
    private final long expiration;


    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long expiration
    ) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
    }


    /** A token that belongs to no sign-in, so only running out ends it. */
    public String generateToken(String username) {
        return generateToken(username, null);
    }

    /** A token that is good only while the sign-in it was made from is. */
    public String generateToken(String username, UUID signIn) {

        return Jwts.builder()
                .subject(username)
                .claim(SIGN_IN, signIn == null ? null : signIn.toString())
                .issuedAt(new Date())
                .expiration(
                        new Date(System.currentTimeMillis() + expiration)
                )
                .signWith(key)
                .compact();
    }


    /** How long an access token lasts, in seconds (the client refreshes a little before). */
    public long expiresInSeconds() {
        return expiration / 1000;
    }

    public String extractUsername(String token) {

        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    /** The sign-in the token was made from, or null. */
    public UUID extractSignIn(String token) {
        String signIn = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get(SIGN_IN, String.class);
        return signIn == null ? null : UUID.fromString(signIn);
    }

    public boolean isTokenValid(
        String token
    ) {

        try {

            Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);

            return true;

        } catch (Exception ex) {

            return false;
        }
    }
}