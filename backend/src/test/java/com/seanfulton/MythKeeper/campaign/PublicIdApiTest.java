package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.common.publicid.PublicIds;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Public ids over HTTP, against PostgreSQL. Each test's data is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PublicIdApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private JwtService jwtService;

    private User gm;
    private User player;
    private User stranger;
    private Campaign campaign;
    private Npc secret;
    private Location inn;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        player = user("player");
        stranger = user("stranger");

        campaign = new Campaign();
        campaign.setName("Public ids");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);

        inn = new Location();
        inn.setCampaign(campaign);
        inn.setName("The Inn");
        inn.setType(LocationType.BUILDING);
        inn.setVisibility(Visibility.PUBLIC);
        em.persist(inn);

        secret = new Npc();
        secret.setCampaign(campaign);
        secret.setName("The Spider");
        secret.setVisibility(Visibility.GM_ONLY);
        secret.setLocation(inn);
        em.persist(secret);
        em.flush();
    }

    @Test
    void responses_carryPublicIds() throws Exception {
        mvc.perform(as(gm, get(url("/npcs/" + secret.getPublicId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(secret.getPublicId()))
                .andExpect(jsonPath("$.campaignId").value(campaign.getPublicId()))
                .andExpect(jsonPath("$.locationId").value(inn.getPublicId()));
    }

    @Test
    void someoneElsesCampaign_looksExactlyLikeAMissingOne() throws Exception {
        String missing = PublicIds.newId();
        for (String path : new String[] {"", "/npcs", "/npcs/" + secret.getPublicId(), "/npcs/" + PublicIds.newId(),
                "/members", "/invites", "/live", "/maps", "/characters", "/characters/settings", "/search?q=spider"}) {
            MockHttpServletResponse theirs = response(stranger, "/api/v1/campaigns/" + campaign.getPublicId() + path);
            MockHttpServletResponse none = response(stranger, "/api/v1/campaigns/" + missing + path);

            assertEquals(404, theirs.getStatus(), path);
            assertEquals(404, none.getStatus(), path);
            assertTrue(theirs.getContentAsString().contains("Campaign not found"), path);
            assertEquals(none.getContentAsString(), theirs.getContentAsString(), path);
        }
    }

    @Test
    void gmOnlyItem_looksMissingToAPlayer() throws Exception {
        MockHttpServletResponse hidden = response(player, url("/npcs/" + secret.getPublicId()));
        MockHttpServletResponse none = response(player, url("/npcs/" + PublicIds.newId()));

        assertEquals(404, hidden.getStatus());
        assertEquals(none.getContentAsString(), hidden.getContentAsString());
    }

    @Test
    void databaseNumbers_findNothing() throws Exception {
        assertEquals(404, response(gm, "/api/v1/campaigns/" + campaign.getId()).getStatus());
        assertEquals(404, response(gm, url("/npcs/" + secret.getId())).getStatus());

        mvc.perform(as(gm, npcAt(inn.getId().toString()))).andExpect(status().isBadRequest());
        mvc.perform(as(gm, npcAt("\"" + inn.getId() + "\""))).andExpect(status().isBadRequest());
    }

    @Test
    void requestBodies_takePublicIds() throws Exception {
        mvc.perform(as(gm, npcAt("\"" + inn.getPublicId() + "\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.locationId").value(inn.getPublicId()));
        mvc.perform(as(gm, npcAt("null"))).andExpect(status().isCreated());
    }

    @Test
    void responses_haveSecurityHeaders() throws Exception {
        mvc.perform(as(gm, get(url(""))))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"));
        String docs = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        assertTrue(docs.contains("campaignId"));
        assertFalse(docs.contains("int64\"},\"name\":\"campaignId"), "ids are documented as text");
    }

    private MockHttpServletRequestBuilder npcAt(String locationId) {
        return post(url("/npcs")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Toblen\", \"locationId\": " + locationId + "}");
    }

    private String url(String path) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + path;
    }

    private MockHttpServletResponse response(User user, String url) throws Exception {
        return mvc.perform(as(user, get(url))).andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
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

    private void member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(campaign.getId(), user.getId()));
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        em.persist(member);
    }
}
