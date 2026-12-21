package com.seanfulton.MythKeeper.auth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Password guessing is slowed down, per username and per address, over HTTP and against PostgreSQL. A refused
 * sign-in rolls its transaction back, so this commits for real (a test transaction would hide that) and cleans up.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LoginThrottleApiTest {

    private static final String RIGHT = "right-password-1";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder encoder;

    private String username;
    private String address;

    @BeforeEach
    void setUp() {
        username = "Ana" + System.nanoTime();
        address = "10.1." + (System.nanoTime() % 250) + "." + (System.nanoTime() % 250);
        jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, ?, 'Ana', true, now())",
                username, username + "@example.test", encoder.encode(RIGHT));
        jdbc.update("delete from login_failure where address = ?", address);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from login_failure where address in (?, '10.2.0.1', '10.3.0.1') or username_key = ?", address, username.toLowerCase());
        jdbc.update("delete from refresh_token where user_id = (select id from app_user where username = ?)", username);
        jdbc.update("delete from app_user where username = ?", username);
    }

    @Test
    void fiveWrongPasswords_stopEvenTheRightOne_forAWhile() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(username.toLowerCase(), "wrong-" + i, address).andExpect(status().isUnauthorized());
        }
        login(username, RIGHT, address)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", matchesPattern("8[5-9]\\d|900")))
                .andExpect(jsonPath("$.message").value("Too many failed sign-ins. Try again in 15 minutes, or reset your password."));
        // Not from another address either: it is the account that is being guessed.
        login(username, RIGHT, "10.2.0.1").andExpect(status().isTooManyRequests());

        // Fifteen minutes on, it works again.
        jdbc.update("update login_failure set failed_at = failed_at - interval '16 minutes' where username_key = ?", username.toLowerCase());
        login(username, RIGHT, address).andExpect(status().isOk());
    }

    @Test
    void anUnknownUsername_isRefusedTheSameWay() throws Exception {
        String nobody = "nobody" + System.nanoTime();
        for (int i = 0; i < 5; i++) {
            login(nobody, "wrong", address).andExpect(status().isUnauthorized());
        }
        login(nobody, "wrong", address).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message", containsString("Too many failed sign-ins")));
    }

    @Test
    void aSignInThatWorks_startsTheCountAfresh() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(username, "wrong", address);
        }
        login(username, RIGHT, address).andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            login(username, "wrong", address).andExpect(status().isUnauthorized());
        }
        login(username, RIGHT, address).andExpect(status().isOk());
    }

    @Test
    void oneAddress_tryingManyUsernames_isStopped() throws Exception {
        Timestamp now = Timestamp.from(Instant.now().minus(1, ChronoUnit.MINUTES));
        for (int i = 0; i < 30; i++) {
            jdbc.update("insert into login_failure (username_key, address, failed_at) values (?, ?, ?)", "guess" + i, address, now);
        }
        login(username, RIGHT, address).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Too many failed sign-ins. Try again in 14 minutes, or reset your password."));
        login(username, RIGHT, "10.3.0.1").andExpect(status().isOk());
    }

    private ResultActions login(String name, String password, String from) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(from);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"" + name + "\", \"password\": \"" + password + "\"}"));
    }
}
