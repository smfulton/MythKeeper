package com.seanfulton.MythKeeper.campaign.journal;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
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
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Members' journals over HTTP and against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class JournalApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User alice;
    private User bob;
    private User stranger;
    private Campaign campaign;
    private Campaign other;
    private String session;
    private String hiddenSession;
    private String otherSession;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        alice = user("alice");
        bob = user("bob");
        stranger = user("stranger");
        campaign = campaign("The Hollow King", gm);
        member(campaign, alice, CampaignRole.PLAYER);
        member(campaign, bob, CampaignRole.PLAYER);
        other = campaign("Elsewhere", stranger);
        member(other, alice, CampaignRole.PLAYER);
        session = session(campaign, 1, "The Mill", Visibility.PUBLIC);
        hiddenSession = session(campaign, 2, "The Twist", Visibility.GM_ONLY);
        otherSession = session(other, 1, "Elsewhere", Visibility.PUBLIC);
    }

    @Test
    void privateEntries_areOnlyTheAuthors_evenForGms() throws Exception {
        write(alice, "My fears", "The mill scared me", false, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.author").value("alice"));
        write(alice, "What we saw", "A ghost", true, session);

        journal(alice).andExpect(jsonPath("$[*].title", contains("What we saw", "My fears")));
        for (User reader : List.of(gm, bob)) {
            journal(reader).andExpect(jsonPath("$[*].title", contains("What we saw")))
                    .andExpect(jsonPath("$[0].mine").value(false))
                    .andExpect(jsonPath("$[0].session.number").value(1))
                    .andExpect(jsonPath("$[0].session.title").value("The Mill"));
        }
        send(stranger, get(url("")), "").andExpect(status().isNotFound());
        mvc.perform(get(url(""))).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheAuthor_changesOrDeletes_andOthersFindNothing() throws Exception {
        String secret = id(write(alice, "Secret", "x", false, null));
        String shared = id(write(alice, "Shared", "y", true, null));

        for (String entry : List.of(secret, shared)) {
            send(gm, put(url("/" + entry)), body("Mine now", "z", true, null)).andExpect(status().isNotFound());
            send(bob, delete(url("/" + entry)), "").andExpect(status().isNotFound());
        }
        // Not through another campaign either.
        send(alice, put("/api/v1/campaigns/" + other.getPublicId() + "/journal/" + secret), body("A", "b", false, null))
                .andExpect(status().isNotFound());

        send(alice, put(url("/" + secret)), body("Not secret", "now shared", true, session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shared").value(true))
                .andExpect(jsonPath("$.session.id").value(session));
        journal(bob).andExpect(jsonPath("$", hasSize(2)));
        send(alice, delete(url("/" + shared)), "").andExpect(status().isNoContent());
        journal(bob).andExpect(jsonPath("$[*].title", contains("Not secret")));
    }

    @Test
    void sessions_mustBeOnesTheAuthorSees() throws Exception {
        write(alice, "Peek", "", false, hiddenSession).andExpect(status().isNotFound());
        write(alice, "Away", "", false, otherSession).andExpect(status().isNotFound());
        // A GM may link a hidden one; players then don't see the link.
        write(gm, "Plans", "", true, hiddenSession).andExpect(status().isCreated())
                .andExpect(jsonPath("$.session.title").value("The Twist"));
        journal(bob).andExpect(jsonPath("$[0].title").value("Plans"))
                .andExpect(jsonPath("$[0].session").value(nullValue()));
    }

    @Test
    void validation() throws Exception {
        write(alice, " ", "x", false, null).andExpect(status().isBadRequest());
        write(alice, "x".repeat(151), "x", false, null).andExpect(status().isBadRequest());
        write(alice, "  Trimmed  ", null, false, null).andExpect(jsonPath("$.title").value("Trimmed"))
                .andExpect(jsonPath("$.body").value(""));
    }

    @Test
    void onlySharedChanges_tellTheTable() throws Exception {
        String secret = id(write(alice, "Secret", "x", false, null));
        send(alice, put(url("/" + secret)), body("Secret", "still", false, null));
        send(alice, delete(url("/" + secret)), "");
        assertEquals(0, journalEvents());

        String shared = id(write(alice, "Shared", "y", true, null));
        send(alice, put(url("/" + shared)), body("Private again", "y", false, null));
        assertEquals(2, journalEvents()); // shared, and made private
    }

    // --- Helpers ---

    private long journalEvents() {
        return events.stream(LiveDelivery.class).filter(sent -> sent.event().type() == Type.JOURNAL_CHANGED && sent.toTable()).count();
    }

    private ResultActions journal(User user) throws Exception {
        return send(user, get(url("")), "").andExpect(status().isOk());
    }

    private ResultActions write(User user, String title, String text, boolean shared, String sessionId) throws Exception {
        return send(user, post(url("")), body(title, text, shared, sessionId));
    }

    private static String id(ResultActions answer) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String body(String title, String text, boolean shared, String sessionId) {
        return "{\"title\":\"" + title + "\"" + (text == null ? "" : ",\"body\":\"" + text + "\"") + ",\"shared\":" + shared
                + (sessionId == null ? "" : ",\"sessionId\":\"" + sessionId + "\"") + "}";
    }

    private String url(String path) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/journal" + path;
    }

    /** Each request starts without what an earlier one loaded, as in the running app. */
    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String session(Campaign where, int number, String title, Visibility visibility) {
        GameSession created = new GameSession();
        created.setCampaign(where);
        created.setSessionNumber(number);
        created.setTitle(title);
        created.setVisibility(visibility);
        created.setCreatedBy(where.getOwner());
        em.persist(created);
        em.flush();
        return created.getPublicId();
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
