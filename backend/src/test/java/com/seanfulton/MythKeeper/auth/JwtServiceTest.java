package com.seanfulton.MythKeeper.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.auth.service.JwtService;


class JwtServiceTest {

    private JwtService jwtService;


    @BeforeEach
    void setup() {

        jwtService = new JwtService(
                "mythkeeper-test-secret-key-that-is-long-enough-for-jwt",
                3600000
        );

    }


    @Test
    void generateToken_returnsToken() {

        String token = jwtService.generateToken("sean");


        assertNotNull(token);
    }


    @Test
    void generatedToken_containsUsername() {

        String token = jwtService.generateToken("sean");


        String username =
                jwtService.extractUsername(token);


        assertEquals(
                "sean",
                username
        );
    }
}