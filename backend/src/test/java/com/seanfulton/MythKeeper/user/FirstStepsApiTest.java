package com.seanfulton.MythKeeper.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** The checklist ticks itself off as a new GM and a new player do things. Against PostgreSQL, rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FirstStepsApiTest {

    private static final String STEPS = "/api/v1/users/me/first-steps";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;

    @Test
    void aNewGm_ticksEachStepByDoingIt() throws Exception {
        User gm = user("gm");
        assertNull(JsonPath.<Object>read(send(gm, get(STEPS), null), "$.gm"));

        String campaign = JsonPath.read(send(gm, post("/api/v1/campaigns"), "{'name': 'The Sunken Crown'}"), "$.id");
        assertEquals(campaign, JsonPath.read(send(gm, get(STEPS), null), "$.campaign.id"));
        assertEquals("CREATE_CAMPAIGN", done(gm));

        send(gm, post("/api/v1/campaigns/" + campaign + "/invites"), "{'role': 'PLAYER'}");
        assertEquals("CREATE_CAMPAIGN INVITE_PLAYERS", done(gm));

        map(campaign, gm);
        assertEquals("CREATE_CAMPAIGN INVITE_PLAYERS ADD_MAP", done(gm));

        send(gm, post("/api/v1/campaigns/" + campaign + "/live"), "{}");
        send(gm, post("/api/v1/campaigns/" + campaign + "/live/messages"), "{'text': 'No dice'}");
        assertEquals("CREATE_CAMPAIGN INVITE_PLAYERS ADD_MAP", done(gm));
        send(gm, post("/api/v1/campaigns/" + campaign + "/live/messages"), "{'text': '/roll 1d20'}");
        assertEquals("CREATE_CAMPAIGN INVITE_PLAYERS ADD_MAP RUN_SESSION", done(gm));
    }

    @Test
    void aNewPlayer_seesSessionZero_onlyWhereTheTableUsesIt() throws Exception {
        User gm = user("gm");
        User player = user("player");
        String base = "/api/v1/campaigns/" + JsonPath.read(send(gm, post("/api/v1/campaigns"), "{'name': 'The Sunken Crown'}"), "$.id");
        String code = JsonPath.read(send(gm, post(base + "/invites"), "{}"), "$.inviteCode");
        send(player, post("/api/v1/campaigns/join"), "{'inviteCode': '" + code + "'}");
        assertEquals(List.of("JOIN_CAMPAIGN", "GET_CHARACTER", "PICK_DICE", "ROLL_DICE"), JsonPath.read(send(player, get(STEPS), null), "$.steps[*].kind"));

        send(gm, put(base + "/session-zero"), "{'tone': 'Grim', 'version': 0}");
        assertEquals("JOIN_CAMPAIGN", done(player));
        assertEquals(5, JsonPath.<Integer>read(send(player, get(STEPS), null), "$.steps.length()"));
        send(player, post(base + "/session-zero/accept"), "{'version': 1}");
        send(player, put("/api/v1/users/me/dice"), "{'style': 'SOLID', 'color': '#aa0000', 'numbers': '#ffffff'}");
        assertEquals("JOIN_CAMPAIGN SESSION_ZERO PICK_DICE", done(player));

        send(gm, post(base + "/characters"), "{'name': 'Wren', 'ownerUsername': '" + player.getUsername() + "'}");
        em.createQuery("update PlayerCharacter p set p.owner = :player where p.name = 'Wren' and p.campaign.publicId = :id")
                .setParameter("player", player).setParameter("id", base.substring(base.lastIndexOf('/') + 1)).executeUpdate();
        assertEquals("JOIN_CAMPAIGN SESSION_ZERO GET_CHARACTER PICK_DICE", done(player));
    }

    @Test
    void skipped_itStaysAway_untilItIsBroughtBack() throws Exception {
        User user = user("new");
        assertEquals(true, JsonPath.read(send(user, put(STEPS), "{'hidden': true}"), "$.hidden"));
        assertEquals(true, JsonPath.read(send(user, get(STEPS), null), "$.hidden"));
        assertEquals(false, JsonPath.read(send(user, put(STEPS), "{'hidden': false}"), "$.hidden"));
        mvc.perform(get(STEPS)).andExpect(status().isUnauthorized());
    }

    /** The kinds that are done, in order. */
    private String done(User user) throws Exception {
        List<Map<String, Object>> steps = JsonPath.read(send(user, get(STEPS), null), "$.steps");
        return String.join(" ", steps.stream().filter(step -> (boolean) step.get("done")).map(step -> (String) step.get("kind")).toList());
    }

    private String send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'));
        }
        return mvc.perform(request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername())))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
    }

    private void map(String campaign, User gm) {
        CampaignMap map = new CampaignMap();
        map.setCampaign(em.createQuery("select c from Campaign c where c.publicId = :id", Campaign.class).setParameter("id", campaign).getSingleResult());
        map.setName("Cave");
        map.setStorageKey("steps-test-" + System.nanoTime());
        map.setContentType("image/png");
        map.setSizeBytes(1);
        map.setWidth(1000);
        map.setHeight(1000);
        map.setCreatedBy(gm);
        em.persist(map);
    }

    private User user(String name) {
        User user = new User();
        user.setUsername(name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        em.persist(user);
        em.flush();
        return user;
    }
}
