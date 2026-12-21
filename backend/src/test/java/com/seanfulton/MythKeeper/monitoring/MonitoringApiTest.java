package com.seanfulton.MythKeeper.monitoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.safety.service.XCardService;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.user.service.UserSummaryService;

@SpringBootTest(properties = {"app.admin.usernames=Boss_monitoring, ghost_monitoring", "app.rate-limits.client-error=5"})
@AutoConfigureMockMvc
class MonitoringApiTest {

    private static final String ADMIN = "Boss_monitoring";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @Autowired private ErrorLog errors;

    // Stands in for anything that breaks.
    @MockitoBean private UserSummaryService summary;
    @MockitoBean private XCardService xCard;
    @MockitoBean private Mailer mailer;

    private String player;

    @BeforeEach
    void setUp() {
        player = "player" + System.nanoTime();
        for (String name : new String[] {ADMIN, player}) {
            jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, 'x', ?, true, now())",
                    name, name + "@example.test", name);
        }
        jdbc.update("delete from error_group");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from error_group");
        jdbc.update("delete from app_user where username in (?, ?)", ADMIN, player);
    }

    @Test
    void aServerError_isShownAsACode_thatTheAdminCanLookUp() throws Exception {
        when(summary.getSummary(any())).thenThrow(new IllegalStateException("secret text"));
        String body = as(player, get("/api/v1/users/me/summary")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message", matchesPattern("Something went wrong on the server\\. Error code: [A-Z2-9]{4}-[A-Z2-9]{4}")))
                .andReturn().getResponse().getContentAsString();
        as(player, get("/api/v1/users/me/summary")).andExpect(status().isInternalServerError());

        String code = JsonPath.read(body, "$.code");
        String found = as(ADMIN, get("/api/v1/admin/errors/by-code/" + code.toLowerCase().replace("-", " "))).andExpect(status().isOk())
                .andExpect(jsonPath("$.error.place").value("GET /api/v1/users/me/summary"))
                .andExpect(jsonPath("$.error.source").value("SERVER"))
                .andExpect(jsonPath("$.error.times").value(2))
                .andExpect(jsonPath("$.error.timesLastDay").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(found).doesNotContain("secret text", player);

        String id = JsonPath.read(found, "$.error.id");
        as(ADMIN, delete("/api/v1/admin/errors/" + id)).andExpect(status().isNoContent());
        as(ADMIN, get("/api/v1/admin/errors")).andExpect(jsonPath("$.length()").value(0));
        as(ADMIN, get("/api/v1/admin/errors/by-code/" + code)).andExpect(status().isNotFound());
    }

    @Test
    void anErrorAboutTheXCard_isNotStored() throws Exception {
        doThrow(new IllegalStateException()).when(xCard).tap(any());
        String campaign = JsonPath.read(as(player, post("/api/v1/campaigns").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"T\"}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        try {
            as(player, post("/api/v1/campaigns/" + campaign + "/live/x-card")).andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").doesNotExist());
            assertThat(count()).isZero();
        } finally {
            jdbc.update("delete from campaign where public_id = ?", campaign);
        }
    }

    @Test
    void aCallersMistake_isNoError() throws Exception {
        as(player, post("/api/v1/campaigns").contentType(MediaType.TEXT_PLAIN).content("x")).andExpect(status().isUnsupportedMediaType());
        assertThat(count()).isZero();
    }

    @Test
    void aBrowserError_needsNoSignIn_andIsLimited() throws Exception {
        String report = "{\"type\":\"TypeError\",\"message\":\"x is undefined\",\"stack\":\"\",\"page\":\"/login\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/client-errors").contentType(MediaType.APPLICATION_JSON).content(report)).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code", containsString("-")));
        }
        mvc.perform(post("/api/v1/client-errors").contentType(MediaType.APPLICATION_JSON).content(report)).andExpect(status().isTooManyRequests());
        as(ADMIN, get("/api/v1/admin/errors")).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].times").value(5))
                .andExpect(jsonPath("$[0].title").value("TypeError: x is undefined")).andExpect(jsonPath("$[0].place").value("/login"));
    }

    @Test
    void anErrorInTheBackground_isPickedUpFromTheLog() throws Exception {
        LoggerFactory.getLogger("some.NightlyJob").error("It failed", new IllegalStateException("secret"));
        LoggerFactory.getLogger("some.NightlyJob").error("Without an exception");
        as(ADMIN, get("/api/v1/admin/errors")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].place").value("Background: NightlyJob"));
    }

    @Test
    void errorsAreForgotten_after30Days() {
        errors.server(new IllegalStateException(), "old", ErrorLog.newCode());
        errors.server(new IllegalStateException(), "new", ErrorLog.newCode());
        Timestamp old = Timestamp.from(Instant.now().minus(Duration.ofDays(31)));
        jdbc.update("update error_event set happened_at = ? where fingerprint = (select fingerprint from error_group where place = 'old')", old);
        jdbc.update("update error_group set last_at = ? where place = 'old'", old);
        errors.deleteOld();
        assertThat(errors.recent()).extracting("place").containsExactly("new");
    }

    @Test
    void theStatus_triesDatabaseStorageAndMail() throws Exception {
        as(ADMIN, get("/api/v1/admin/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.database.version").isNotEmpty()).andExpect(jsonPath("$.database.migration").isNotEmpty())
                .andExpect(jsonPath("$.storage.problem", nullValue())).andExpect(jsonPath("$.storage.freeBytes").isNumber())
                .andExpect(jsonPath("$.errorsLastDay").value(0));
        as(ADMIN, get("/api/v1/admin/status/email")).andExpect(jsonPath("$.on").value(false));
        when(mailer.isEnabled()).thenReturn(true);
        as(ADMIN, get("/api/v1/admin/status/email")).andExpect(jsonPath("$.on").value(true)).andExpect(jsonPath("$.problem", nullValue()));
        doThrow(new java.net.ConnectException()).when(mailer).check();
        as(ADMIN, get("/api/v1/admin/status/email")).andExpect(jsonPath("$.problem", containsString("ConnectException")));
    }

    @Test
    void nobodyElse_getsIn_orCanTakeAnAdminsName() throws Exception {
        for (String path : new String[] {"/status", "/status/email", "/errors", "/errors/by-code/AAAABBBB"}) {
            as(player, get("/api/v1/admin" + path)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Resource not found"));
            mvc.perform(get("/api/v1/admin" + path)).andExpect(status().isUnauthorized());
        }
        as(player, delete("/api/v1/admin/errors/x")).andExpect(status().isNotFound());
        as(player, get("/api/v1/users/me/admin")).andExpect(jsonPath("$.admin").value(false));
        as(ADMIN, get("/api/v1/users/me/admin")).andExpect(jsonPath("$.admin").value(true));

        // Listed, but there is no such account yet
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(
                "{\"username\":\"Ghost_monitoring\",\"email\":\"ghost@example.test\",\"password\":\"long-enough-1\",\"displayName\":\"G\"}"))
                .andExpect(status().isConflict());
    }

    private int count() {
        return jdbc.queryForObject("select count(*) from error_event", Integer.class);
    }

    private ResultActions as(String who, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + jwt.generateToken(who)));
    }
}
