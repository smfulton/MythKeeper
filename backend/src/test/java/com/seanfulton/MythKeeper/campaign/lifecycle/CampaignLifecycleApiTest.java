package com.seanfulton.MythKeeper.campaign.lifecycle;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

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
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyKind;
import com.seanfulton.MythKeeper.campaign.safety.entity.SafetyTopic;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Completing, archiving, handing over and duplicating a campaign, over HTTP and against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CampaignLifecycleApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;

    private User owner;
    private User dm;
    private User alice;
    private User stranger;
    private Campaign campaign;

    @BeforeEach
    void setUp() {
        owner = user("owner");
        dm = user("dm");
        alice = user("alice");
        stranger = user("stranger");
        campaign = new Campaign();
        campaign.setName("The Hollow King");
        campaign.setSystem("5e");
        campaign.setOwner(owner);
        em.persist(campaign);
        member(owner, CampaignRole.OWNER);
        member(dm, CampaignRole.DM);
        member(alice, CampaignRole.PLAYER);
    }

    // --- Status ---

    @Test
    void aCompletedCampaign_isReadOnlyForEveryone_untilOpenedAgain() throws Exception {
        setStatus(owner, "COMPLETED").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.statusChangedAt").isNotEmpty());

        send(alice, get(url("")), "").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        send(alice, get(url("/journal")), "").andExpect(status().isOk());
        send(alice, post(url("/journal")), "{\"title\":\"x\",\"shared\":false}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("completed")));
        send(dm, post(url("/quests")), "{\"title\":\"x\"}").andExpect(status().isConflict());
        send(owner, put(url("")), "{\"name\":\"Renamed\"}").andExpect(status().isConflict());
        send(owner, post(url("/invites")), "{\"role\":\"PLAYER\"}").andExpect(status().isConflict());
        // Strangers learn nothing: the usual 404.
        send(stranger, post(url("/journal")), "{\"title\":\"x\",\"shared\":false}").andExpect(status().isNotFound());

        setStatus(owner, "ACTIVE").andExpect(jsonPath("$.status").value("ACTIVE"));
        send(alice, post(url("/journal")), "{\"title\":\"x\",\"shared\":false}").andExpect(status().isCreated());
    }

    @Test
    void onlyTheOwner_changesTheStatus_andNotDuringALiveSession() throws Exception {
        setStatus(dm, "ARCHIVED").andExpect(status().isForbidden());
        setStatus(alice, "ARCHIVED").andExpect(status().isForbidden());
        setStatus(stranger, "ARCHIVED").andExpect(status().isNotFound());
        setStatus(owner, "SHELVED").andExpect(status().isBadRequest());

        jdbc.update("insert into game_session (public_id, campaign_id, session_number, title, visibility, created_at, updated_at) "
                + "values ('GameSession1', ?, 1, 'Live', 'PUBLIC', now(), now())", campaign.getId());
        jdbc.update("insert into live_session (public_id, campaign_id, game_session_id, started_by) "
                + "select 'LiveSession1', ?, id, ? from game_session where public_id = 'GameSession1'", campaign.getId(), owner.getId());
        setStatus(owner, "ARCHIVED").andExpect(status().isConflict());
    }

    @Test
    void whileArchived_membersMayStillLeave_andTheOwnerMayDelete() throws Exception {
        setStatus(owner, "ARCHIVED");
        send(alice, delete(url("/members/" + dm.getUsername())), "").andExpect(status().isConflict());
        send(alice, delete(url("/members/" + alice.getUsername())), "").andExpect(status().is2xxSuccessful());
        send(owner, delete(url("")), "").andExpect(status().is2xxSuccessful());
        assertEquals(0, jdbc.queryForObject("select count(*) from campaign where id = ?", Integer.class, campaign.getId()));
    }

    @Test
    void nobodyJoins_aCampaignPutAway() throws Exception {
        String code = JsonPath.read(send(owner, post(url("/invites")), "{\"role\":\"PLAYER\"}")
                .andReturn().getResponse().getContentAsString(), "$.inviteCode");
        setStatus(owner, "ARCHIVED");
        send(stranger, post("/api/v1/campaigns/join"), "{\"inviteCode\":\"" + code + "\"}").andExpect(status().isConflict());
    }

    @Test
    void theDashboard_listsPutAwayCampaigns_withTheirStatus() throws Exception {
        setStatus(owner, "ARCHIVED");
        send(alice, get("/api/v1/campaigns"), "").andExpect(jsonPath("$[0].status").value("ARCHIVED"));
    }

    // --- Owner ---

    @Test
    void theOwner_handsTheCampaignToAMember_andStaysOnAsDm() throws Exception {
        send(dm, post(url("/transfer")), transfer(alice)).andExpect(status().isForbidden());
        send(owner, post(url("/transfer")), transfer(stranger)).andExpect(status().isNotFound());
        send(owner, post(url("/transfer")), transfer(owner)).andExpect(status().isBadRequest());

        send(owner, post(url("/transfer")), transfer(alice)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerUsername").value(alice.getUsername()))
                .andExpect(jsonPath("$.role").value("DM"));
        assertEquals("OWNER", role(alice));
        assertEquals("DM", role(owner));
        setStatus(owner, "ARCHIVED").andExpect(status().isForbidden());
        setStatus(alice, "ARCHIVED").andExpect(status().isOk());
        // Handing it on works while archived too.
        send(alice, post(url("/transfer")), transfer(dm)).andExpect(status().isOk());
        assertEquals("OWNER", role(dm));
    }

    // --- Duplicate ---

    @Test
    void duplicating_copiesTheSettingsAndPreparedWorld_intoACampaignOfMine() throws Exception {
        Location city = location("Greyhaven", null);
        Location mill = location("The Mill", city);
        Npc miller = new Npc();
        miller.setCampaign(campaign);
        miller.setName("Old Bram");
        miller.setLocation(mill);
        miller.setGmNotes("Is the ghost");
        em.persist(miller);
        Quest quest = new Quest();
        quest.setCampaign(campaign);
        quest.setTitle("The haunting");
        quest.setStatus(QuestStatus.COMPLETED);
        quest.setGiver(miller);
        quest.setVisibility(Visibility.GM_ONLY);
        em.persist(quest);
        LootCurrency gold = new LootCurrency();
        gold.setCampaign(campaign);
        gold.setName("Gold");
        em.persist(gold);
        SafetyTopic line = new SafetyTopic();
        line.setCampaign(campaign);
        line.setKind(SafetyKind.LINE);
        line.setText("Spiders");
        em.persist(line);
        jdbc.update("update campaign set advancement = 'XP', max_characters_per_player = 2 where id = ?", campaign.getId());
        setStatus(owner, "COMPLETED");

        send(alice, post(url("/duplicate")), "{}").andExpect(status().isForbidden());
        String copy = JsonPath.read(send(dm, post(url("/duplicate")), "{}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("The Hollow King (copy)"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.ownerUsername").value(dm.getUsername()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        Long copyId = jdbc.queryForObject("select id from campaign where public_id = ?", Long.class, copy);

        assertEquals(List.of(Map.of("advancement", "XP", "max_characters_per_player", 2, "system", "5e")),
                jdbc.queryForList("select advancement, max_characters_per_player, system from campaign where id = ?", copyId));
        assertEquals(1, count("select count(*) from campaign_member where campaign_id = ?", copyId));
        assertEquals("Greyhaven", jdbc.queryForObject("""
                select p.name from location l join location p on p.id = l.parent_id where l.campaign_id = ? and l.name = 'The Mill'
                """, String.class, copyId));
        assertEquals("The Mill", jdbc.queryForObject("""
                select l.name from npc n join location l on l.id = n.location_id where n.campaign_id = ? and n.gm_notes = 'Is the ghost'
                """, String.class, copyId));
        assertEquals(List.of(Map.of("status", "ACTIVE", "visibility", "GM_ONLY", "name", "Old Bram")), jdbc.queryForList("""
                select q.status, q.visibility, n.name from quest q join npc n on n.id = q.giver_npc_id where q.campaign_id = ?
                """, copyId));
        assertEquals(1, count("select count(*) from loot_currency where campaign_id = ? and name = 'Gold'", copyId));
        assertEquals(1, count("select count(*) from safety_topic where campaign_id = ? and text = 'Spiders'", copyId));
        // The original is untouched.
        assertEquals(2, count("select count(*) from location where campaign_id = ?", campaign.getId()));
        assertFalse(jdbc.queryForObject("select status from quest where id = ?", String.class, quest.getId()).equals("ACTIVE"));

        send(owner, post(url("/duplicate")), "{\"name\":\"  Second run \"}").andExpect(jsonPath("$.name").value("Second run"));
        assertTrue(count("select count(*) from campaign where owner_id = ?", owner.getId()) >= 2);
    }

    // --- Helpers ---

    private Location location(String name, Location parent) {
        Location place = new Location();
        place.setCampaign(campaign);
        place.setName(name);
        place.setParent(parent);
        em.persist(place);
        return place;
    }

    private int count(String sql, Object... args) {
        em.flush();
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private String role(User user) {
        return jdbc.queryForObject("select role from campaign_member where campaign_id = ? and user_id = ?", String.class,
                campaign.getId(), user.getId());
    }

    private static String transfer(User to) {
        return "{\"username\":\"" + to.getUsername() + "\"}";
    }

    private ResultActions setStatus(User user, String status) throws Exception {
        return send(user, put(url("/status")), "{\"status\":\"" + status + "\"}");
    }

    private String url(String path) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + path;
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(campaign.getId(), user.getId()));
        member.setCampaign(em.getReference(Campaign.class, campaign.getId()));
        member.setUser(em.getReference(User.class, user.getId()));
        member.setRole(role);
        em.persist(member);
        em.flush();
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
