package com.seanfulton.MythKeeper.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import com.seanfulton.MythKeeper.auth.service.JwtService;

/** The limits over HTTP, with small numbers so that a few requests reach them. */
@SpringBootTest(properties = {"app.rate-limits.chat=4", "app.rate-limits.notify=2", "app.rate-limits.join=3",
        "app.rate-limits.register=2", "app.rate-limits.password=2", "app.rate-limits.heavy=0"})
@AutoConfigureMockMvc
class RateLimitApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;

    private String ana;
    private String ben;
    private String campaign;

    @BeforeEach
    void setUp() throws Exception {
        ana = "Ana" + System.nanoTime();
        ben = "Ben" + System.nanoTime();
        for (String name : new String[] {ana, ben}) {
            jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, 'x', ?, true, now())",
                    name, name + "@example.test", name);
        }
        campaign = JsonPath.read(as(ana, post("/api/v1/campaigns"), "{\"name\":\"Table\"}").andReturn().getResponse().getContentAsString(), "$.id");
        jdbc.update("insert into campaign_member (campaign_id, user_id, role) select c.id, u.id, 'PLAYER' from campaign c, app_user u where c.public_id = ? and u.username = ?",
                campaign, ben);
        as(ana, post("/api/v1/campaigns/" + campaign + "/live"), "{}").andExpect(status().isCreated());
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from campaign where public_id = ?", campaign);
        jdbc.update("delete from app_user where username in (?, ?)", ana, ben);
    }

    @Test
    void aFloodOfChat_isStopped_forThatPersonOnly() throws Exception {
        for (int i = 0; i < 4; i++) {
            say(ana, "/roll 1d20").andExpect(status().isCreated());
        }
        say(ana, "one more").andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", matchesPattern("[1-9]|10")))
                .andExpect(jsonPath("$.message", matchesPattern("You're sending messages too fast\\. Try again in \\d+ seconds?\\.")));
        say(ben, "hello").andExpect(status().isCreated());
    }

    @Test
    void mentionsAndWhispers_haveTheirOwnLimit_andARefusedOneIsNotSaved() throws Exception {
        say(ana, "@" + ben + " look").andExpect(status().isCreated());
        say(ana, "/w " + ben + " psst").andExpect(status().isCreated());
        say(ana, "@" + ben + " again").andExpect(status().isTooManyRequests());
        assertThat(jdbc.queryForObject("select count(*) from live_message where text like '%again'", Integer.class)).isZero();
        say(ana, "plain chat still works").andExpect(status().isCreated());
    }

    @Test
    void guessingInviteCodes_isStopped() throws Exception {
        for (int i = 0; i < 3; i++) {
            as(ben, post("/api/v1/campaigns/join"), "{\"inviteCode\":\"WRONGCODE" + i + "\"}").andExpect(status().isNotFound());
        }
        as(ben, post("/api/v1/campaigns/join"), "{\"inviteCode\":\"WRONGCODE9\"}").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Too many invite codes tried. Try again in 15 minutes."));
    }

    @Test
    void signUps_areLimitedByNetwork() throws Exception {
        String bad = "{}"; // refused anyway: every try counts
        register("2001:db8:1:2::1", bad).andExpect(status().isBadRequest());
        register("2001:db8:1:2:ffff::9", bad).andExpect(status().isBadRequest());
        register("2001:db8:1:2:3::7", bad).andExpect(status().isTooManyRequests());
        register("2001:db8:1:3::1", bad).andExpect(status().isBadRequest());
        register("10.9.8.7", bad).andExpect(status().isBadRequest());
    }

    @Test
    void passwordChecks_shareOneLimit() throws Exception {
        as(ana, post("/api/v1/users/me/delete"), "{\"password\":\"guess\",\"campaignIds\":[]}").andExpect(status().isBadRequest());
        as(ana, post("/api/v1/users/me/email"), "{\"newEmail\":\"a@b.test\",\"password\":\"guess\"}").andExpect(status().is4xxClientError());
        as(ana, post("/api/v1/users/me/delete"), "{\"password\":\"guess\",\"campaignIds\":[]}").andExpect(status().isTooManyRequests());
    }

    @Test
    void zero_turnsALimitOff() throws Exception {
        for (int i = 0; i < 12; i++) {
            as(ana, get("/api/v1/campaigns/" + campaign + "/export"), null).andExpect(status().isOk());
        }
    }

    private ResultActions say(String who, String text) throws Exception {
        return as(who, post("/api/v1/campaigns/" + campaign + "/live/messages"), "{\"text\":\"" + text + "\"}");
    }

    private ResultActions register(String address, String body) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body).with(request -> {
            request.setRemoteAddr(address);
            return request;
        }));
    }

    private ResultActions as(String who, MockHttpServletRequestBuilder request, String body) throws Exception {
        request.header("Authorization", "Bearer " + jwt.generateToken(who));
        return mvc.perform(body == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
