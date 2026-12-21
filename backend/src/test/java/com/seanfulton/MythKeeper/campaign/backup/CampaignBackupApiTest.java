package com.seanfulton.MythKeeper.campaign.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** A campaign to a file and back, over HTTP and against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CampaignBackupApiTest {

    private static final String FILE = """
            {"format": "mythkeeper-campaign", "version": 1, "exportedAt": "2026-12-01T10:00:00Z", "somethingNew": true,
             "campaign": {"name": "The Hollow King", "description": "Ghosts.", "system": "D&D 5e", "maxCharactersPerPlayer": 2,
                          "playersCreateCharacters": false, "initiativeEnabled": true, "advancement": "XP"},
             "locations": [
               {"key": "mill", "parentKey": "vale", "name": "The Mill", "type": "BUILDING", "gmNotes": "Trapdoor", "visibility": "GM_ONLY"},
               {"key": "vale", "name": "Greyvale", "type": "REGION"}],
             "npcs": [{"key": "bram", "name": "Old Bram", "title": "The miller", "status": "ALIVE", "locationKey": "mill"}],
             "quests": [{"title": "Find the ghost", "status": "COMPLETED", "giverKey": "bram", "locationKey": "mill", "reward": "50 gold"}],
             "sessions": [{"number": 2, "title": "The Trapdoor", "playedOn": "2026-11-20", "summary": "Down we went."},
                          {"number": 1, "title": "Arrival", "visibility": "GM_ONLY"}],
             "characters": [{"name": "Thorin", "race": "Dwarf", "className": "Fighter", "level": 5, "xp": 6500,
                             "template": "fifth-edition", "sheet": {"str": 16, "subclass": "Champion", "level": 20, "bogus": 1}},
                            {"name": "Mira", "template": "no-such-template", "sheet": {"str": 9}}],
             "safety": [{"kind": "LINE", "text": "Spiders"}],
             "currencies": ["Gold", "Silver"]}
            """;

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;

    private User gm;
    private User other;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        other = user("other");
    }

    @Test
    void aFile_becomesACampaign_andExportsTheSame() throws Exception {
        String created = importFile(gm, FILE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("The Hollow King"))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");

        mvc.perform(get("/api/v1/campaigns/" + id + "/export").header("Authorization", bearer(gm)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("the-hollow-king.mythkeeper.json")))
                .andExpect(jsonPath("$.format").value("mythkeeper-campaign"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.campaign.maxCharactersPerPlayer").value(2))
                .andExpect(jsonPath("$.campaign.playersCreateCharacters").value(false))
                .andExpect(jsonPath("$.campaign.advancement").value("XP"))
                .andExpect(jsonPath("$.locations[?(@.name == 'The Mill')].gmNotes").value("Trapdoor"))
                .andExpect(jsonPath("$.locations[?(@.name == 'The Mill')].visibility").value("GM_ONLY"))
                .andExpect(jsonPath("$.npcs[0].name").value("Old Bram"))
                .andExpect(jsonPath("$.quests[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.quests[0].giverKey").value(JsonPath.<String>read(exportOf(id), "$.npcs[0].key")))
                .andExpect(jsonPath("$.sessions[0].number").value(1))
                .andExpect(jsonPath("$.sessions[0].visibility").value("GM_ONLY"))
                .andExpect(jsonPath("$.sessions[1].playedOn").value("2026-11-20"))
                .andExpect(jsonPath("$.characters[?(@.name == 'Thorin')].xp").value(6500))
                .andExpect(jsonPath("$.characters[?(@.name == 'Thorin')].level").value(5))
                .andExpect(jsonPath("$.characters[?(@.name == 'Thorin')].sheet.str").value(16))
                .andExpect(jsonPath("$.characters[?(@.name == 'Thorin')].sheet.subclass").value("Champion"))
                .andExpect(jsonPath("$.characters[?(@.name == 'Thorin')].sheet.bogus").isEmpty())
                .andExpect(jsonPath("$.characters[?(@.name == 'Mira')].template").value("basic"))
                .andExpect(jsonPath("$.safety[0].text").value("Spiders"))
                .andExpect(jsonPath("$.currencies[1]").value("Silver"));

        // The parent tree and the links came through, and the characters are nobody's.
        String export = exportOf(id);
        String vale = JsonPath.<java.util.List<String>>read(export, "$.locations[?(@.name == 'Greyvale')].key").get(0);
        assertThat(JsonPath.<java.util.List<String>>read(export, "$.locations[?(@.name == 'The Mill')].parentKey")).containsExactly(vale);
        assertThat(jdbc.queryForObject("select count(*) from player_character c join campaign k on k.id = c.campaign_id "
                + "where k.public_id = ? and c.owner_id is null", Integer.class, id)).isEqualTo(2);
    }

    @Test
    void onlyGmsExport() throws Exception {
        String id = JsonPath.read(importFile(gm, FILE).andReturn().getResponse().getContentAsString(), "$.id");
        String invite = JsonPath.read(mvc.perform(post("/api/v1/campaigns/" + id + "/invites").header("Authorization", bearer(gm))
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"PLAYER\"}")).andReturn().getResponse().getContentAsString(), "$.inviteCode");
        mvc.perform(get("/api/v1/campaigns/" + id + "/export").header("Authorization", bearer(other))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/campaigns/join").header("Authorization", bearer(other))
                .contentType(MediaType.APPLICATION_JSON).content("{\"inviteCode\": \"" + invite + "\"}")).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/v1/campaigns/" + id + "/export").header("Authorization", bearer(other))).andExpect(status().isForbidden());
    }

    @Test
    void aBadFile_makesNothing() throws Exception {
        expectRefused(FILE.replace("mythkeeper-campaign", "something-else"), "MythKeeper campaign file");
        expectRefused(FILE.replace("\"version\": 1", "\"version\": 2"), "newer MythKeeper");
        expectRefused(FILE.replace("\"giverKey\": \"bram\"", "\"giverKey\": \"nobody\""), "giver isn't in the file");
        expectRefused(FILE.replace("{\"key\": \"vale\",", "{\"key\": \"vale\", \"parentKey\": \"mill\","), "inside itself");
        expectRefused(FILE.replace("\"number\": 1", "\"number\": 2"), "Two sessions");
        expectRefused(FILE.replace("\"Silver\"", "\"gold\""), "Currency names");
        expectRefused(FILE.replace("\"name\": \"The Hollow King\"", "\"name\": \"  \""), "no name");
        importFile(gm, "not json").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from campaign where owner_id = ?", Integer.class, gm.getId())).isZero();
    }

    // --- Helpers ---

    private void expectRefused(String file, String message) throws Exception {
        importFile(gm, file).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(message)))
                .andExpect(jsonPath("$.id").doesNotExist());
    }

    private ResultActions importFile(User user, String file) throws Exception {
        return mvc.perform(post("/api/v1/campaigns/import").header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(file));
    }

    private String exportOf(String id) throws Exception {
        return mvc.perform(get("/api/v1/campaigns/" + id + "/export").header("Authorization", bearer(gm)))
                .andReturn().getResponse().getContentAsString();
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getUsername());
    }

    private User user(String name) {
        User user = new User();
        user.setUsername(name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        user.setEnabled(true);
        em.persist(user);
        em.flush();
        return user;
    }
}
