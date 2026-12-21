package com.seanfulton.MythKeeper.campaign.recent;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * "Since last session" over HTTP and against PostgreSQL. Older tables keep local times, as the app writes them,
 * so the fixtures write those as LocalDateTime too.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecentChangesApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;

    private User gm;
    private User alice;
    private User bob;
    private User stranger;
    private Campaign campaign;
    private int journals;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        alice = user("alice");
        bob = user("bob");
        stranger = user("stranger");
        campaign = new Campaign();
        campaign.setName("The Hollow King");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(alice, CampaignRole.PLAYER);
        member(bob, CampaignRole.PLAYER);
    }

    @Test
    void playersSeeWhatChangedSinceTheLastSession_asTheyMaySeeIt() throws Exception {
        String played = endedSession(1, "The Mill", Visibility.PUBLIC, 3);
        quest("Old news", Visibility.PUBLIC, 5); // before the session ended
        quest("Find the ghost", Visibility.PUBLIC, 0);
        String changed = quest("Pay the toll", Visibility.PUBLIC, 5);
        jdbc.update("update quest set updated_at = ? where public_id = ?", LocalDateTime.now(), changed);
        npc("The real villain", Visibility.GM_ONLY);
        npc("Old Bram", Visibility.PUBLIC);

        since(alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSession.id").value(played))
                .andExpect(jsonPath("$.lastSession.number").value(1))
                .andExpect(jsonPath("$.changes[*].title", containsInAnyOrder("Find the ghost", "Pay the toll", "Old Bram")))
                .andExpect(jsonPath("$.changes[?(@.title == 'Find the ghost')].isNew").value(true))
                .andExpect(jsonPath("$.changes[?(@.title == 'Pay the toll')].isNew").value(false))
                .andExpect(jsonPath("$.changes[?(@.title == 'Old Bram')].kind").value("NPC"))
                .andExpect(jsonPath("$.more").value(false));
        since(gm).andExpect(jsonPath("$.changes[*].title", hasItem("The real villain")));
    }

    @Test
    void aHiddenSession_isntNamedToPlayers() throws Exception {
        endedSession(2, "The Twist", Visibility.GM_ONLY, 1);
        since(alice).andExpect(jsonPath("$.lastSession").value(nullValue()))
                .andExpect(jsonPath("$.since").isNotEmpty());
        since(gm).andExpect(jsonPath("$.lastSession.title").value("The Twist"));
    }

    @Test
    void handoutsLootAwardsAndJournals() throws Exception {
        endedSession(1, "The Mill", Visibility.PUBLIC, 1);
        jdbc.update("insert into handout (public_id, campaign_id, title, body, created_at) values ('Handout00001', ?, 'The map', 'x', now())",
                campaign.getId());
        jdbc.update("insert into handout (public_id, campaign_id, title, body, created_at) values ('Handout00002', ?, 'Bob''s letter', 'x', now())",
                campaign.getId());
        jdbc.update("insert into handout_reader (handout_id, campaign_id, user_id, shown_at) "
                + "select id, ?, ?, now() from handout where public_id = 'Handout00001'", campaign.getId(), alice.getId());
        jdbc.update("insert into handout_reader (handout_id, campaign_id, user_id, shown_at) "
                + "select id, ?, ?, now() from handout where public_id = 'Handout00002'", campaign.getId(), bob.getId());
        jdbc.update("insert into loot_log (campaign_id, text, created_at) values (?, 'gm added 120 Gold to the stash.', now())", campaign.getId());
        jdbc.update("insert into advancement_award (public_id, campaign_id, kind, reason, awarded_by, created_at) "
                + "values ('Award0000001', ?, 'XP', 'Ogre', 'gm', now())", campaign.getId());
        jdbc.update("insert into advancement_share (award_id, character_name, amount) "
                + "select id, 'Thorin', 300 from advancement_award where public_id = 'Award0000001'");
        journal(bob, "What we saw", true);
        journal(bob, "Bob's secret", false);
        journal(alice, "Alice's own", true);

        since(alice)
                .andExpect(jsonPath("$.changes[*].title", containsInAnyOrder(
                        "The map", "gm added 120 Gold to the stash.", "Thorin +300 XP", "What we saw")))
                .andExpect(jsonPath("$.changes[?(@.kind == 'AWARD')].detail").value("Ogre"))
                .andExpect(jsonPath("$.changes[?(@.kind == 'JOURNAL')].detail").value("bob"));
        // GMs made the handouts: they aren't news to them.
        since(gm).andExpect(jsonPath("$.changes[*].kind", not(hasItem("HANDOUT"))));
    }

    @Test
    void withoutAnEndedSession_theLastTwoWeeks_orAChosenTime() throws Exception {
        String recent = quest("Recent", Visibility.PUBLIC, 0);
        String older = quest("Ten days old", Visibility.PUBLIC, 10 * 24);
        quest("A month old", Visibility.PUBLIC, 30 * 24);

        since(alice).andExpect(jsonPath("$.lastSession").value(nullValue()))
                .andExpect(jsonPath("$.changes[*].id", containsInAnyOrder(recent, older)));
        String week = Instant.now().minus(7, ChronoUnit.DAYS).toString();
        send(alice, "?since=" + week).andExpect(jsonPath("$.changes[*].id", containsInAnyOrder(recent)));
        send(alice, "?since=" + Instant.now().minus(400, ChronoUnit.DAYS)).andExpect(status().isBadRequest());
        send(alice, "?since=yesterday").andExpect(status().isBadRequest());
        send(stranger, "").andExpect(status().isNotFound());
    }

    // --- Helpers ---

    private ResultActions since(User user) throws Exception {
        return send(user, "");
    }

    private ResultActions send(User user, String query) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(get("/api/v1/campaigns/" + campaign.getPublicId() + "/since-last-session" + query)
                .header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername())));
    }

    /** A logged session, played live and ended {@code hoursAgo}. */
    private String endedSession(int number, String title, Visibility visibility, int hoursAgo) {
        GameSession session = new GameSession();
        session.setCampaign(campaign);
        session.setSessionNumber(number);
        session.setTitle(title);
        session.setVisibility(visibility);
        em.persist(session);
        em.flush();
        LocalDateTime ended = LocalDateTime.now().minusHours(hoursAgo);
        jdbc.update("update game_session set created_at = ?, updated_at = ? where id = ?", ended.minusHours(4), ended.minusHours(4), session.getId());
        jdbc.update("insert into live_session (public_id, campaign_id, game_session_id, started_at, ended_at) values (?, ?, ?, ?, ?)",
                "Live" + session.getPublicId().substring(4), campaign.getId(), session.getId(), ended.minusHours(4), ended);
        return session.getPublicId();
    }

    /** Made and last changed {@code hoursAgo}. */
    private String quest(String title, Visibility visibility, int hoursAgo) {
        Quest quest = new Quest();
        quest.setCampaign(campaign);
        quest.setTitle(title);
        quest.setVisibility(visibility);
        em.persist(quest);
        em.flush();
        LocalDateTime at = LocalDateTime.now().minusHours(hoursAgo);
        jdbc.update("update quest set created_at = ?, updated_at = ? where id = ?", at, at, quest.getId());
        return quest.getPublicId();
    }

    private void npc(String name, Visibility visibility) {
        Npc npc = new Npc();
        npc.setCampaign(campaign);
        npc.setName(name);
        npc.setVisibility(visibility);
        em.persist(npc);
        em.flush();
    }

    private void journal(User author, String title, boolean shared) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("insert into journal_entry (public_id, campaign_id, author_id, title, body, shared, created_at, updated_at) "
                + "values (?, ?, ?, ?, '', ?, ?, ?)", String.format("Journal%05d", ++journals), campaign.getId(), author.getId(), title, shared, now, now);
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
