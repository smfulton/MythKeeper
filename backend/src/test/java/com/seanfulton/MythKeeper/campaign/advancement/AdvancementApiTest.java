package com.seanfulton.MythKeeper.campaign.advancement;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** XP, milestone levels and awards over HTTP and against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class AdvancementApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateService sheetTemplates;
    @Autowired private SheetTemplateRepository templates;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User dm;
    private User alice;
    private User stranger;
    private Campaign campaign;
    private Campaign other;
    /** Played by alice (5th Edition), by nobody, and in another campaign. */
    private String thorin;
    private String lyra;
    private String elsewhere;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        dm = user("dm");
        alice = user("alice");
        stranger = user("stranger");
        campaign = campaign("The Hollow King", gm);
        member(campaign, dm, CampaignRole.DM);
        member(campaign, alice, CampaignRole.PLAYER);
        other = campaign("Elsewhere", stranger);
        member(other, alice, CampaignRole.PLAYER);
        thorin = character(campaign, "Thorin", alice, templates.findByTemplateKey("fifth-edition").orElseThrow());
        lyra = character(campaign, "Lyra", null, sheetTemplates.basic());
        elsewhere = character(other, "Elsa", alice, sheetTemplates.basic());
    }

    @Test
    void everyMemberSeesWhereCharactersStand() throws Exception {
        for (User member : List.of(gm, dm, alice)) {
            advancement(member)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mode").value("MILESTONES"))
                    .andExpect(jsonPath("$.characters[*].name", contains("Lyra", "Thorin")))
                    .andExpect(jsonPath("$.characters[*].level", contains(1, 1)))
                    .andExpect(jsonPath("$.characters[1].playedBy").value("alice"))
                    .andExpect(jsonPath("$.characters[1].nextLevelAt").value(300))
                    .andExpect(jsonPath("$.characters[0].nextLevelAt").value(nullValue()))
                    .andExpect(jsonPath("$.awards", hasSize(0)));
        }
        advancement(gm).andExpect(jsonPath("$.gm").value(true));
        advancement(dm).andExpect(jsonPath("$.gm").value(true));
        advancement(alice).andExpect(jsonPath("$.gm").value(false))
                .andExpect(jsonPath("$.characters[*].mine", contains(false, true)));
    }

    @Test
    void strangersAndPlayers_mayNotChangeIt() throws Exception {
        send(stranger, get(url("")), "").andExpect(status().isNotFound());
        send(stranger, post(url("/awards")), award("LEVEL", 1, false, null, thorin)).andExpect(status().isNotFound());
        send(alice, post(url("/awards")), award("LEVEL", 1, false, null, thorin)).andExpect(status().isForbidden());
        send(alice, put(url("/mode")), "{\"mode\":\"XP\"}").andExpect(status().isForbidden());
        mvc.perform(get(url(""))).andExpect(status().isUnauthorized());
        assertEquals(1, level(thorin));
    }

    @Test
    void aMilestone_raisesTheLevelAndIsInTheHistory() throws Exception {
        send(dm, post(url("/awards")), award("LEVEL", 1, false, "  Freed the  village ", thorin, lyra))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characters[*].level", contains(2, 2)))
                .andExpect(jsonPath("$.awards[0].kind").value("LEVEL"))
                .andExpect(jsonPath("$.awards[0].reason").value("Freed the village"))
                .andExpect(jsonPath("$.awards[0].by").value("dm"))
                .andExpect(jsonPath("$.awards[0].shares[*].name", contains("Lyra", "Thorin")))
                .andExpect(jsonPath("$.awards[0].shares[*].amount", contains(1, 1)));
        assertEquals(2, level(thorin));
        assertTrue(events.stream(LiveDelivery.class)
                .anyMatch(sent -> sent.event().type() == Type.CHARACTERS_CHANGED && sent.toTable()));
        // The character's own page says so too.
        send(alice, get("/api/v1/campaigns/" + campaign.getPublicId() + "/characters/" + thorin), "")
                .andExpect(jsonPath("$.level").value(2));
    }

    @Test
    void xp_needsTheXpMode_andIsGivenEachOrSplit() throws Exception {
        send(gm, post(url("/awards")), award("XP", 300, false, null, thorin)).andExpect(status().isBadRequest());
        send(gm, put(url("/mode")), "{\"mode\":\"XP\"}").andExpect(jsonPath("$.mode").value("XP"));

        send(gm, post(url("/awards")), award("XP", 300, false, "Goblins", thorin, lyra))
                .andExpect(jsonPath("$.characters[*].xp", contains(300, 300)));
        // 1001 between two: 500 each, the rest is dropped.
        send(gm, post(url("/awards")), award("XP", 1001, true, "Ogre", thorin, lyra))
                .andExpect(jsonPath("$.characters[*].xp", contains(800, 800)))
                .andExpect(jsonPath("$.awards[0].shares[*].amount", contains(500, 500)))
                .andExpect(jsonPath("$.awards[*].reason", contains("Ogre", "Goblins")));
        // XP doesn't change the level: the GM levels up when they like.
        assertEquals(1, level(thorin));
        advancement(alice).andExpect(jsonPath("$.characters[1].nextLevelAt").value(300));

        send(gm, post(url("/awards")), award("XP", 1, true, null, thorin, lyra)).andExpect(status().isBadRequest());
        send(gm, post(url("/awards")), award("LEVEL", 2, true, null, thorin)).andExpect(status().isBadRequest());
    }

    @Test
    void takingBack_undoesItForTheCharactersStillThere() throws Exception {
        send(gm, put(url("/mode")), "{\"mode\":\"XP\"}");
        String award = JsonPath.read(send(gm, post(url("/awards")), award("XP", 200, false, null, thorin, lyra))
                .andReturn().getResponse().getContentAsString(), "$.awards[0].id");
        String levels = JsonPath.read(send(gm, post(url("/awards")), award("LEVEL", 2, false, null, thorin))
                .andReturn().getResponse().getContentAsString(), "$.awards[0].id");

        send(alice, delete(url("/awards/" + award)), "").andExpect(status().isForbidden());
        send(gm, delete("/api/v1/campaigns/" + campaign.getPublicId() + "/characters/" + lyra), "").andExpect(status().is2xxSuccessful());
        advancement(alice).andExpect(jsonPath("$.awards[1].shares[0].characterId").value(nullValue()))
                .andExpect(jsonPath("$.awards[1].shares[1].characterId").value(thorin))
                .andExpect(jsonPath("$.awards[1].shares[*].name", contains("Lyra", "Thorin")));

        send(dm, delete(url("/awards/" + award)), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characters[0].xp").value(0))
                .andExpect(jsonPath("$.awards", hasSize(1)));
        send(dm, delete(url("/awards/" + award)), "").andExpect(status().isNotFound());

        // The GM set the level lower by hand since: taking two back would go below 1.
        jdbc.update("update player_character set level = 1 where public_id = ?", thorin);
        send(gm, delete(url("/awards/" + levels)), "").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Thorin")));
        jdbc.update("update player_character set level = 5 where public_id = ?", thorin);
        send(gm, delete(url("/awards/" + levels)), "").andExpect(jsonPath("$.characters[0].level").value(3));
    }

    @Test
    void limits_andOtherCampaigns() throws Exception {
        jdbc.update("update player_character set level = 29 where public_id = ?", thorin);
        send(gm, post(url("/awards")), award("LEVEL", 2, false, null, thorin, lyra)).andExpect(status().isConflict());
        assertEquals(1, level(lyra)); // all or nothing
        send(gm, post(url("/awards")), award("LEVEL", 11, false, null, lyra)).andExpect(status().isBadRequest());
        send(gm, post(url("/awards")), award("LEVEL", 1, false, null, elsewhere)).andExpect(status().isNotFound());
        send(gm, post(url("/awards")), award("LEVEL", 0, false, null, lyra)).andExpect(status().isBadRequest());
        send(gm, post(url("/awards")), award("LEVEL", 1, false, null)).andExpect(status().isBadRequest());
        // The same character twice counts once.
        send(gm, post(url("/awards")), award("LEVEL", 1, false, null, lyra, lyra))
                .andExpect(jsonPath("$.awards[0].shares", hasSize(1)));
        assertEquals(2, level(lyra));
    }

    // --- Helpers ---

    private ResultActions advancement(User user) throws Exception {
        return send(user, get(url("")), "");
    }

    private static String award(String kind, long amount, boolean split, String reason, String... characters) {
        String who = Arrays.stream(characters).map(id -> "{\"characterId\":\"" + id + "\"}").collect(Collectors.joining(","));
        return "{\"kind\":\"" + kind + "\",\"amount\":" + amount + ",\"split\":" + split
                + (reason == null ? "" : ",\"reason\":\"" + reason + "\"") + ",\"characters\":[" + who + "]}";
    }

    private int level(String character) {
        em.flush();
        return jdbc.queryForObject("select level from player_character where public_id = ?", Integer.class, character);
    }

    private String url(String path) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/advancement" + path;
    }

    /** Each request starts without what an earlier one loaded, as in the running app. */
    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Campaign campaign(String name, User owner) {
        Campaign created = new Campaign();
        created.setName(name);
        created.setOwner(owner);
        em.persist(created);
        member(created, owner, CampaignRole.OWNER);
        return created;
    }

    private void member(Campaign where, User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(where.getId(), user.getId()));
        member.setCampaign(em.getReference(Campaign.class, where.getId()));
        member.setUser(em.getReference(User.class, user.getId()));
        member.setRole(role);
        em.persist(member);
        em.flush();
    }

    private String character(Campaign where, String name, User player, SheetTemplate template) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(where);
        character.setCreatedBy(where.getOwner());
        character.changeOwner(player);
        character.setSheetTemplate(template);
        character.setName(name);
        em.persist(character);
        em.flush();
        return character.getPublicId();
    }

    private User user(String name) {
        User user = new User();
        user.setUsername(name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        user.setEnabled(true);
        em.persist(user);
        return user;
    }
}
