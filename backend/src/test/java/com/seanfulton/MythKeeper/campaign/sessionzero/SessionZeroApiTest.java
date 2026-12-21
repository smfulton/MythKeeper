package com.seanfulton.MythKeeper.campaign.sessionzero;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Session zero over HTTP and against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class SessionZeroApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User alice;
    private User stranger;
    private Campaign campaign;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        alice = user("alice");
        stranger = user("stranger");
        campaign = new Campaign();
        campaign.setName("The Hollow King");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(alice, CampaignRole.PLAYER);
    }

    @Test
    void beforeAnythingIsWritten() throws Exception {
        send(gm, get(url("")), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.tone").isEmpty())
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[1].displayName").value("alice"))
                .andExpect(jsonPath("$.members[1].acceptedVersion").isEmpty());
        send(alice, get(url("")), null).andExpect(jsonPath("$.members").isEmpty());
        send(alice, post(url("/accept")), "{\"version\": 0}").andExpect(status().isConflict());
        send(stranger, get(url("")), null).andExpect(status().isNotFound());
    }

    @Test
    void theTableAccepts_andIsAskedAgainAfterAChange() throws Exception {
        send(alice, put(url("")), write("Grim", 0, null)).andExpect(status().isForbidden());
        send(gm, put(url("")), write("Grim but hopeful", 0, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.tone").value("Grim but hopeful"))
                .andExpect(jsonPath("$.houseRules").value("Flanking gives advantage"))
                .andExpect(jsonPath("$.updatedBy").value("gm"));
        assertTrue(events.stream(LiveDelivery.class).anyMatch(sent -> sent.event().type() == Type.SESSION_ZERO_CHANGED && sent.toTable()));
        // Written from an older copy: refused.
        send(gm, put(url("")), write("Other", 0, null)).andExpect(status().isConflict());

        send(alice, post(url("/accept")), "{\"version\": 1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myAcceptedVersion").value(1))
                .andExpect(jsonPath("$.myAcceptedAt").isNotEmpty());
        send(gm, get(url("")), null).andExpect(jsonPath("$.members[1].acceptedVersion").value(1));

        // The same text again changes nothing.
        send(gm, put(url("")), write("Grim but hopeful", 1, null)).andExpect(jsonPath("$.version").value(1));
        // A real change asks again; a small one doesn't.
        send(gm, put(url("")), write("Grim, rarely hopeful", 1, null)).andExpect(jsonPath("$.version").value(2));
        send(gm, put(url("")), write("Grim, rarely hopeful.", 2, false)).andExpect(jsonPath("$.version").value(2));
        send(alice, get(url("")), null)
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.myAcceptedVersion").value(1));
        send(alice, post(url("/accept")), "{\"version\": 1}").andExpect(status().isConflict());
        send(alice, post(url("/accept")), "{\"version\": 2}").andExpect(jsonPath("$.myAcceptedVersion").value(2));
    }

    @Test
    void duplicatesAndExportsKeepIt_withoutAnswers() throws Exception {
        send(gm, put(url("")), write("Grim", 0, null));
        send(alice, post(url("/accept")), "{\"version\": 1}");
        String copy = JsonPath.read(send(gm, post(url("/duplicate")), "{}").andReturn().getResponse().getContentAsString(), "$.id");
        send(gm, get("/api/v1/campaigns/" + copy + "/session-zero"), null)
                .andExpect(jsonPath("$.tone").value("Grim"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.myAcceptedVersion").isEmpty());
        send(gm, get(url("/export")), null).andExpect(jsonPath("$.sessionZero.houseRules").value("Flanking gives advantage"));
    }

    // --- Helpers ---

    private static String write(String tone, int version, Boolean askAgain) {
        return "{\"tone\": \"" + tone + "\", \"houseRules\": \"  Flanking gives advantage \", \"expectations\": \"\", \"version\": " + version
                + (askAgain == null ? "" : ", \"askAgain\": " + askAgain) + "}";
    }

    private String url(String path) {
        return path.equals("/duplicate") || path.equals("/export")
                ? "/api/v1/campaigns/" + campaign.getPublicId() + path
                : "/api/v1/campaigns/" + campaign.getPublicId() + "/session-zero" + path;
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        em.flush();
        em.clear();
        request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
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
