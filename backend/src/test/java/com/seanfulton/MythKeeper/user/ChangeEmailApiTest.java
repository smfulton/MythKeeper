package com.seanfulton.MythKeeper.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.service.NotificationQueue;
import com.seanfulton.MythKeeper.user.service.EmailConfirmationService;

/** Changing the email address over HTTP, against PostgreSQL; the notice to the old one follows on the queue. */
@SpringBootTest
@AutoConfigureMockMvc
class ChangeEmailApiTest {

    private static final String EMAIL = "/api/v1/users/me/email";
    private static final String PASSWORD = "right-password-1";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtService jwt;
    @Autowired private NotificationQueue queue;
    @Autowired private EmailConfirmationService service;
    @MockitoBean private Mailer mailer;

    private String ana;
    private String ben;
    private String oldEmail;
    private String newEmail;

    @BeforeEach
    void setUp() {
        when(mailer.isEnabled()).thenReturn(true);
        ana = "Ana" + System.nanoTime();
        ben = "Ben" + System.nanoTime();
        oldEmail = ana + "@old.test";
        newEmail = ana + "@new.test";
        for (String name : new String[] {ana, ben}) {
            jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at, email_confirmed_at) values (?, ?, ?, 'X', true, now(), now())",
                    name, name + "@old.test", encoder.encode(PASSWORD));
        }
    }

    @AfterEach
    void cleanUp() {
        queue.await();
        jdbc.update("delete from app_user where username in (?, ?)", ana, ben);
    }

    @Test
    void theNewAddress_takesOver_onlyWithItsCode_andTheOldOneIsTold() throws Exception {
        jdbc.update("insert into password_reset (user_id, token_hash, expires_at, sent_at, sent_count, counted_since) "
                + "values ((select id from app_user where username = ?), ?, now() + interval '20 minutes', now(), 1, now())", ana, "a".repeat(64));

        change(newEmail, PASSWORD).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.email").value(oldEmail))
                .andExpect(jsonPath("$.newEmail").value(newEmail));
        String code = codeSentTo(newEmail);

        confirm(code.equals("000000") ? "111111" : "000000").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("That code is not right"));
        assertThat(emailOf(ana)).isEqualTo(oldEmail);

        confirm(code).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(newEmail))
                .andExpect(jsonPath("$.confirmed").value(true))
                .andExpect(jsonPath("$.newEmail").value(nullValue()));
        queue.await();
        verify(mailer).send(eq(oldEmail), contains("was changed"), any());
        assertThat(count("password_reset")).as("a reset link sent to the old address").isZero();
        confirm(code).andExpect(status().isBadRequest());
    }

    @Test
    void anUnconfirmedOldAddress_isNotWrittenTo() throws Exception {
        jdbc.update("update app_user set email_confirmed_at = null where username = ?", ana);
        change(newEmail, PASSWORD);
        confirm(codeSentTo(newEmail)).andExpect(status().isOk());
        queue.await();
        verify(mailer, never()).send(eq(oldEmail), any(), any());
    }

    @Test
    void aCodeForTheNewAddress_doesNotConfirmTheOldOne() throws Exception {
        jdbc.update("update app_user set email_confirmed_at = null where username = ?", ana);
        change(newEmail, PASSWORD);
        String code = codeSentTo(newEmail);

        as(post("/api/v1/users/me/email-code/confirm"), "{\"code\":\"" + code + "\"}").andExpect(status().isBadRequest());
        as(get(EMAIL), null).andExpect(jsonPath("$.confirmed").value(false)).andExpect(jsonPath("$.email").value(oldEmail));
    }

    @Test
    void refuses_aWrongPassword_theSameAddress_aTakenOne_andNonsense() throws Exception {
        change(newEmail, "wrong").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Your password is incorrect"));
        change(oldEmail, PASSWORD).andExpect(status().isBadRequest());
        change((ben + "@old.test").toUpperCase(), PASSWORD).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Another account uses that address"));
        change("not an address", PASSWORD).andExpect(status().isBadRequest());
        verify(mailer, never()).send(any(), any(), any());
    }

    @Test
    void anAddressTakenMeanwhile_isRefusedAtTheEnd() throws Exception {
        change(newEmail, PASSWORD);
        jdbc.update("update app_user set email = ? where username = ?", newEmail, ben);
        confirm(codeSentTo(newEmail)).andExpect(status().isConflict());
        assertThat(emailOf(ana)).isEqualTo(oldEmail);
    }

    @Test
    void codes_areLimited_runOut_andCanBeCancelled() throws Exception {
        change(newEmail, PASSWORD);
        String code = codeSentTo(newEmail);
        change(newEmail, PASSWORD).andExpect(status().isTooManyRequests());

        as(delete(EMAIL + "/change"), null).andExpect(status().isOk()).andExpect(jsonPath("$.newEmail").value(nullValue()));
        confirm(code).andExpect(status().isBadRequest());
        change(newEmail, PASSWORD).andExpect(status().isTooManyRequests()); // cancelling doesn't reset the limit

        jdbc.update("update email_code set new_email = ?, expires_at = now() - interval '1 second' where user_id = (select id from app_user where username = ?)", newEmail, ana);
        confirm(code).andExpect(status().isBadRequest());
        as(get(EMAIL), null).andExpect(jsonPath("$.newEmail").value(nullValue()));
    }

    @Test
    void usingACode_stillCountsTowardsTheDay() throws Exception {
        for (int i = 0; i < 5; i++) {
            String next = i + newEmail;
            change(next, PASSWORD).andExpect(status().isAccepted());
            confirm(codeSentTo(next)).andExpect(status().isOk());
        }
        change(newEmail, PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void codesNobodyUsed_areDeletedAfterADay() throws Exception {
        change(newEmail, PASSWORD);
        service.deleteOld();
        assertThat(count("email_code")).isOne();
        jdbc.update("update email_code set sent_at = now() - interval '25 hours' where user_id = (select id from app_user where username = ?)", ana);
        service.deleteOld();
        assertThat(count("email_code")).isZero();
    }

    @Test
    void withoutAMailServer_nothingChanges() throws Exception {
        when(mailer.isEnabled()).thenReturn(false);
        as(get(EMAIL), null).andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        change(newEmail, PASSWORD).andExpect(status().isConflict());
        mvc.perform(get(EMAIL)).andExpect(status().isUnauthorized());
    }

    private ResultActions change(String email, String password) throws Exception {
        return as(post(EMAIL), "{\"newEmail\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions confirm(String code) throws Exception {
        return as(post(EMAIL + "/confirm"), "{\"code\":\"" + code + "\"}");
    }

    private ResultActions as(MockHttpServletRequestBuilder request, String body) throws Exception {
        request.header("Authorization", "Bearer " + jwt.generateToken(ana));
        return mvc.perform(body == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String codeSentTo(String address) {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer, atLeastOnce()).send(eq(address), any(), text.capture());
        return text.getValue().substring(0, 6);
    }

    private String emailOf(String username) {
        return jdbc.queryForObject("select email from app_user where username = ?", String.class, username);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table + " where user_id = (select id from app_user where username = ?)", Integer.class, ana);
    }
}
