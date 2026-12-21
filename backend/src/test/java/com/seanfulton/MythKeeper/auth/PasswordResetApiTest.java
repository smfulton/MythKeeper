package com.seanfulton.MythKeeper.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.service.NotificationQueue;

import jakarta.servlet.http.Cookie;

/**
 * Forgot password, over HTTP and against PostgreSQL. The email goes out on the notification queue, after the
 * answer, so this uses committed data and removes it afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetApiTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MINUTES);

    private static final Pattern LINK = Pattern.compile("/reset-password#token=([A-Za-z0-9_-]+)");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder encoder;
    @Autowired private NotificationQueue queue;
    @Autowired private SettableClock clock;
    @MockitoBean private Mailer mailer;

    private String username;
    private String email;

    static class SettableClock extends Clock {

        private volatile Instant now = NOW;

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @TestConfiguration
    static class ClockConfig {

        @Bean
        @Primary
        SettableClock settableClock() {
            return new SettableClock();
        }
    }

    @BeforeEach
    void setUp() {
        clock.now = NOW;
        when(mailer.isEnabled()).thenReturn(true);
        username = "reset" + System.nanoTime();
        email = username + "@Example.test";
        jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, ?, 'Ana', true, now())",
                username, email, encoder.encode("old-password-1"));
    }

    @AfterEach
    void cleanUp() {
        queue.await();
        jdbc.update("delete from app_user where username = ?", username);
    }

    @Test
    void aLink_setsANewPassword_once_andSignsOutEverywhere() throws Exception {
        Cookie earlier = login("old-password-1").andExpect(status().isOk()).andReturn().getResponse().getCookie("mk_refresh");

        // Any case of the address; the answer comes before the email.
        ask(email.toUpperCase()).andExpect(status().isAccepted());
        String token = sentToken();

        reset(token, "new-password-2").andExpect(status().isNoContent());
        login("old-password-1").andExpect(status().isUnauthorized());
        login("new-password-2").andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/refresh").cookie(earlier)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select email_confirmed_at is not null from app_user where username = ?", Boolean.class, username)).isTrue();

        reset(token, "third-password-3").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This link no longer works. Ask for a new one"));
        reset("made-up", "third-password-3").andExpect(status().isBadRequest());
    }

    @Test
    void anUnknownAddress_getsTheSameAnswer_andNothingIsSent() throws Exception {
        ask("nobody-" + System.nanoTime() + "@example.test").andExpect(status().isAccepted());
        queue.await();
        verify(mailer, never()).send(any(), any(), any());
    }

    @Test
    void linksRunOut_andComeOnlySoOften() throws Exception {
        ask(email);
        String first = sentToken();
        clearInvocations(mailer);

        // Within a minute: nothing more is sent, and the answer doesn't say so.
        ask(email).andExpect(status().isAccepted());
        queue.await();
        verify(mailer, never()).send(any(), any(), any());

        clock.now = NOW.plus(Duration.ofMinutes(2));
        ask(email);
        String second = sentToken();
        reset(first, "new-password-2").andExpect(status().isBadRequest()); // replaced by the second

        clock.now = NOW.plus(Duration.ofMinutes(33));
        reset(second, "new-password-2").andExpect(status().isBadRequest()); // 30 minutes are up

        // Five a day.
        for (int i = 0; i < 4; i++) {
            clock.now = clock.now.plus(Duration.ofMinutes(2));
            ask(email);
            queue.await(); // before the clock moves on
        }
        queue.await();
        clearInvocations(mailer);
        clock.now = clock.now.plus(Duration.ofMinutes(2));
        ask(email).andExpect(status().isAccepted());
        queue.await();
        verify(mailer, never()).send(any(), any(), any());
    }

    @Test
    void withoutEmail_itSaysSo() throws Exception {
        when(mailer.isEnabled()).thenReturn(false);
        ask(email).andExpect(status().isConflict());
        reset("x", "short").andExpect(status().isBadRequest());
    }

    // --- Helpers ---

    private String sentToken() {
        queue.await();
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer, times(1)).send(eq(email), eq("Reset your MythKeeper password"), text.capture());
        clearInvocations(mailer);
        Matcher link = LINK.matcher(text.getValue());
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    private ResultActions ask(String address) throws Exception {
        return mvc.perform(post("/api/v1/auth/password-reset").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + address + "\"}"));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + token + "\", \"newPassword\": \"" + password + "\"}"));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}"));
    }
}
