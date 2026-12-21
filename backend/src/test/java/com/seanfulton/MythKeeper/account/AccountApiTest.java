package com.seanfulton.MythKeeper.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** Deleting an account and taking its data along, over HTTP against PostgreSQL. Committed for real, then removed. */
@SpringBootTest
@AutoConfigureMockMvc
class AccountApiTest {

    private static final String PASSWORD = "right-password-1";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder encoder;

    private String ana;
    private String ben;
    private String anaToken;
    private String benToken;
    /** Ben's, with Ana as a player. */
    private String shared;
    private long sharedId;

    @BeforeEach
    void setUp() throws Exception {
        ana = "Ana" + System.nanoTime();
        ben = "Ben" + System.nanoTime();
        for (String name : new String[] {ana, ben}) {
            jdbc.update("insert into app_user (username, email, password_hash, display_name, enabled, created_at) values (?, ?, ?, ?, true, now())",
                    name, name + "@example.test", encoder.encode(PASSWORD), name + " D");
        }
        anaToken = signIn(ana);
        benToken = signIn(ben);
        shared = campaign(benToken, "Shared");
        sharedId = jdbc.queryForObject("select id from campaign where public_id = ?", Long.class, shared);
        join(shared, ana);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from campaign where owner_id in (select id from app_user where username in (?, ?))", ana, ben);
        jdbc.update("delete from app_user where username in (?, ?)", ana, ben);
    }

    @Test
    void everythingPrivateGoes_andTheTableKeepsTheRest_withoutAName() throws Exception {
        String alone = campaign(anaToken, "Alone");
        long character = character();
        long live = liveSession();
        message(live, "CHAT", "TABLE", id(ana), null, "hello table");
        message(live, "PRIVATE_NOTE", "AUTHOR", id(ana), null, "my secret");
        message(live, "CHAT", "WHISPER", id(ana), id(ben), "psst Ben");
        message(live, "SYSTEM", "TABLE", null, null, ana + " D started the live session.");
        jdbc.update("insert into loot_log (campaign_id, text, created_at) values (?, ?, now())", sharedId, ana + " D added a rope to the stash.");
        jdbc.update("insert into journal_entry (public_id, campaign_id, author_id, title, body, shared, created_at, updated_at) values (?, ?, ?, 'Mine', 'x', true, now(), now())",
                publicId(), sharedId, id(ana));
        jdbc.update("insert into npc (public_id, campaign_id, name, created_by) values (?, ?, 'Mira', ?)", publicId(), sharedId, id(ana));
        long anaId = id(ana);

        as(anaToken, get("/api/v1/users/me/deletion")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mustHandOver", hasSize(0)))
                .andExpect(jsonPath("$.willDelete[0].name").value("Alone"));
        delete(anaToken, PASSWORD, alone).andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        // Gone: the account, its sign-in, the campaign nobody else was in, journals and private notes.
        as(anaToken, get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(login(ana)).andExpect(status().isUnauthorized());
        assertThat(count("select count(*) from app_user where id = ?", anaId)).isZero();
        assertThat(count("select count(*) from refresh_token where user_id = ?", anaId)).isZero();
        assertThat(count("select count(*) from campaign where public_id = ?", alone)).isZero();
        assertThat(count("select count(*) from journal_entry where campaign_id = ?", sharedId)).isZero();
        assertThat(count("select count(*) from campaign_member where campaign_id = ?", sharedId)).isOne();

        // Kept, without a name.
        assertThat(jdbc.queryForList("select text from live_message where live_session_id = ? order by id", String.class, live))
                .containsExactly("hello table", "psst Ben", "Deleted user started the live session.");
        assertThat(count("select count(*) from live_message where live_session_id = ? and author_id is not null", live)).isZero();
        assertThat(jdbc.queryForObject("select text from loot_log where campaign_id = ?", String.class, sharedId))
                .isEqualTo("Deleted user added a rope to the stash.");
        assertThat(count("select count(*) from player_character where id = ? and owner_id is null", character)).isOne();
        as(benToken, get("/api/v1/campaigns/" + shared + "/npcs")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Mira"));

        // When Ben goes too, nobody is left to read the whisper.
        delete(benToken, PASSWORD, shared).andExpect(status().isNoContent());
        assertThat(count("select count(*) from campaign where id = ?", sharedId)).isZero();
    }

    @Test
    void aCampaignWithOthersInIt_stopsIt_andNothingChanges() throws Exception {
        String alone = campaign(benToken, "Alone");
        as(benToken, get("/api/v1/users/me/deletion"))
                .andExpect(jsonPath("$.mustHandOver[0].name").value("Shared"))
                .andExpect(jsonPath("$.mustHandOver[0].otherMembers").value(1))
                .andExpect(jsonPath("$.willDelete", hasSize(1)));
        delete(benToken, PASSWORD, alone).andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("Shared")));
        assertThat(count("select count(*) from campaign where public_id = ?", alone)).isOne();
        as(benToken, get("/api/v1/users/me")).andExpect(status().isOk());

        // Handed over, Ben is just a member of it.
        as(benToken, post("/api/v1/campaigns/" + shared + "/transfer").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + ana + "\"}")).andExpect(status().isOk());
        delete(benToken, PASSWORD, alone).andExpect(status().isNoContent());
        as(anaToken, get("/api/v1/campaigns/" + shared)).andExpect(status().isOk());
    }

    @Test
    void needsThePassword_andTheListThatWasShown() throws Exception {
        delete(anaToken, "wrong").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Your password is incorrect"));
        campaign(anaToken, "Made in another tab");
        delete(anaToken, PASSWORD).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Your campaigns have changed. Look at the list again"));
        as(anaToken, get("/api/v1/users/me")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/users/me/delete")).andExpect(status().isUnauthorized());
    }

    @Test
    void aNameSomeoneElseHasToo_staysInTheLog() throws Exception {
        jdbc.update("update app_user set display_name = 'Sam' where username in (?, ?)", ana, ben);
        jdbc.update("insert into loot_log (campaign_id, text, created_at) values (?, 'Sam added a rope.', now())", sharedId);
        delete(anaToken, PASSWORD).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select text from loot_log where campaign_id = ?", String.class, sharedId)).isEqualTo("Sam added a rope.");
    }

    @Test
    void theDownload_hasMyThings_andNobodyElses() throws Exception {
        campaign(anaToken, "Alone");
        campaign(anaToken, "Alone");
        character();
        long live = liveSession();
        message(live, "CHAT", "TABLE", id(ana), null, "hello table");
        message(live, "CHAT", "TABLE", id(ben), null, "Ben's words");

        Map<String, String> files = unzip(as(anaToken, get("/api/v1/users/me/export")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("mythkeeper-my-data.zip")))
                .andReturn().getResponse().getContentAsByteArray());

        assertThat(files.keySet()).containsExactlyInAnyOrder(
                "my-data.json", "campaigns/1-alone.mythkeeper.json", "campaigns/2-alone.mythkeeper.json");
        String mine = files.get("my-data.json");
        assertThat(JsonPath.<String>read(mine, "$.account.email")).isEqualTo(ana + "@example.test");
        assertThat(JsonPath.<String>read(mine, "$.characters[0].character.name")).isEqualTo("Thorin");
        assertThat(JsonPath.<Integer>read(mine, "$.messages.length()")).isOne();
        assertThat(JsonPath.<String>read(mine, "$.messages[0].text")).isEqualTo("hello table");
        assertThat(mine).doesNotContain("Ben's words").doesNotContain("$2a$").doesNotContainIgnoringCase("hash");

        // A campaign file from it can be imported again.
        as(anaToken, post("/api/v1/campaigns/import").contentType(MediaType.APPLICATION_JSON)
                .content(files.get("campaigns/1-alone.mythkeeper.json"))).andExpect(status().isCreated());
    }

    // --- Helpers ---

    private ResultActions delete(String token, String password, String... campaignIds) throws Exception {
        String ids = campaignIds.length == 0 ? "" : "\"" + String.join("\",\"", campaignIds) + "\"";
        return as(token, post("/api/v1/users/me/delete").contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + password + "\",\"campaignIds\":[" + ids + "]}"));
    }

    private ResultActions as(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private static MockHttpServletRequestBuilder login(String username) {
        return post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}");
    }

    private String signIn(String username) throws Exception {
        return JsonPath.read(mvc.perform(login(username)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    private String campaign(String token, String name) throws Exception {
        return JsonPath.read(as(token, post("/api/v1/campaigns").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}")).andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private void join(String campaign, String username) {
        jdbc.update("insert into campaign_member (campaign_id, user_id, role) select c.id, u.id, 'PLAYER' from campaign c, app_user u where c.public_id = ? and u.username = ?",
                campaign, username);
    }

    private long character() throws Exception {
        String created = as(benToken, post("/api/v1/campaigns/" + shared + "/characters").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Thorin\",\"level\":1}")).andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        String characterId = JsonPath.read(created, "$.id");
        jdbc.update("update player_character set owner_id = ?, reserved_for_id = null, claim_requested_by_id = null, claimed_at = now() where public_id = ?", id(ana), characterId);
        return jdbc.queryForObject("select id from player_character where public_id = ?", Long.class, characterId);
    }

    private long liveSession() {
        Long log = jdbc.queryForObject("insert into game_session (public_id, campaign_id, session_number, title) values (?, ?, 1, 'One') returning id",
                Long.class, publicId(), sharedId);
        return jdbc.queryForObject("insert into live_session (public_id, campaign_id, game_session_id, ended_at) values (?, ?, ?, now()) returning id",
                Long.class, publicId(), sharedId, log);
    }

    private void message(long live, String kind, String audience, Long author, Long recipient, String text) {
        jdbc.update("insert into live_message (public_id, live_session_id, kind, audience, author_id, recipient_id, text) values (?, ?, ?, ?, ?, ?, ?)",
                publicId(), live, kind, audience, author, recipient, text);
    }

    private long id(String username) {
        return jdbc.queryForObject("select id from app_user where username = ?", Long.class, username);
    }

    private int count(String sql, Object argument) {
        return jdbc.queryForObject(sql, Integer.class, argument);
    }

    private static String publicId() {
        return java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static Map<String, String> unzip(byte[] bytes) throws Exception {
        Map<String, String> files = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }
}
