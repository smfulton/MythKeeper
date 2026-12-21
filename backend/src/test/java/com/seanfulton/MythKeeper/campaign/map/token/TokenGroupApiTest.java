package com.seanfulton.MythKeeper.campaign.map.token;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Enemy groups over HTTP and against PostgreSQL. Rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TokenGroupApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;

    private User gm;
    private User player;
    private Campaign campaign;
    private CampaignMap map;

    @BeforeEach
    void setUp() throws Exception {
        gm = user("gm");
        player = user("player");
        campaign = new Campaign();
        campaign.setName("Groups");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        map = new CampaignMap();
        map.setCampaign(campaign);
        map.setName("Cave");
        map.setStorageKey("token-group-test-" + System.nanoTime());
        map.setContentType("image/png");
        map.setSizeBytes(1);
        map.setWidth(1000);
        map.setHeight(1000);
        map.setCreatedBy(gm);
        em.persist(map);
        em.flush();
        send(gm, post(base() + "/live"), "{}").andExpect(status().isCreated());
        send(gm, put(base() + "/live/map"), "{'mapId': '" + map.getPublicId() + "'}").andExpect(status().isOk());
    }

    @Test
    void fiftyAtOnce_makeOneGroup_whichPlayersDontSee() throws Exception {
        add("Darkling", 50).andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(50))
                .andExpect(jsonPath("$[49].name").value("Darkling 50"))
                .andExpect(jsonPath("$[0].groupName").value("Darkling"));
        add("Darkling", 51).andExpect(status().isBadRequest());
        add("Boss", 1).andExpect(status().isCreated()).andExpect(jsonPath("$[0].groupId").isEmpty());

        tokens(player).andExpect(jsonPath("$.length()").value(51))
                .andExpect(jsonPath("$[0].groupId").isEmpty())
                .andExpect(jsonPath("$[0].groupName").isEmpty());
    }

    @Test
    void groupingOnTheMap_movesTokensOutOfTheirGroup_andUngroupingKeepsThem() throws Exception {
        List<String> first = ids(add("Goblin", 3));
        List<String> second = ids(add("Goblin", 2));
        String body = "{'tokenIds': ['" + first.get(2) + "', '" + second.get(0) + "', '" + second.get(1) + "']}";
        String group = JsonPath.read(send(gm, post(groups()), body).andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].groupName").value("Goblin"))
                .andReturn().getResponse().getContentAsString(), "$[0].groupId");

        // The old second group is empty now, and gone.
        assertEquals(2L, em.createQuery("select count(g) from TokenGroup g where g.map = :map", Long.class)
                .setParameter("map", map).getSingleResult());

        send(gm, patch(groups() + "/" + group), "{'name': 'Flankers', 'hidden': true, 'locked': true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].hidden").value(true))
                .andExpect(jsonPath("$[2].locked").value(true))
                .andExpect(jsonPath("$[1].groupName").value("Flankers"));
        tokens(player).andExpect(jsonPath("$.length()").value(2));

        send(gm, delete(groups() + "/" + group), "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].groupId").isEmpty())
                .andExpect(jsonPath("$[0].hidden").value(true));
        tokens(gm).andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void undoingARemoval_putsTheTokenBackInItsGroup() throws Exception {
        String token = ids(add("Rat", 2)).get(0);
        String group = JsonPath.read(tokens(gm).andReturn().getResponse().getContentAsString(), "$[0].groupId");
        mvc.perform(as(gm, delete(base() + "/maps/" + map.getPublicId() + "/tokens/" + token))).andExpect(status().isNoContent());
        send(gm, post(base() + "/maps/" + map.getPublicId() + "/tokens/restore"), "{'kind': 'ENEMY', 'number': 1, 'name': 'Rat 1',"
                + " 'x': 0.5, 'y': 0.5, 'creatureSize': 'MEDIUM', 'size': 1, 'rotation': 0, 'hidden': false, 'locked': false,"
                + " 'groupId': '" + group + "'}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groupId").value(group));
    }

    @Test
    void onlyEnemies_andOnlyTheGm() throws Exception {
        List<String> rats = ids(add("Rat", 2));
        send(player, post(groups()), "{'tokenIds': ['" + rats.get(0) + "']}").andExpect(status().isForbidden());
        send(gm, post(groups()), "{'tokenIds': []}").andExpect(status().isBadRequest());
        send(gm, post(groups()), "{'tokenIds': ['nothing12345']}").andExpect(status().isNotFound());
        send(gm, post(groups()), "{'tokenIds': ['" + rats.get(0) + "'], 'name': ' '}").andExpect(status().isCreated());
        String ogre = ids(add("Ogre", 1)).get(0);
        send(gm, post(groups()), "{'tokenIds': ['" + ogre + "', '" + rats.get(1) + "']}")
                .andExpect(jsonPath("$[0].groupName").value("Rat & Ogre"));
    }

    // --- Helpers ---

    private ResultActions add(String name, int count) throws Exception {
        return send(gm, post(base() + "/maps/" + map.getPublicId() + "/tokens"),
                "{'kind': 'ENEMY', 'name': '" + name + "', 'count': " + count + ", 'x': 0.5, 'y': 0.5}");
    }

    private static List<String> ids(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$[*].id");
    }

    private ResultActions tokens(User user) throws Exception {
        return mvc.perform(as(user, get(base() + "/maps/" + map.getPublicId() + "/tokens"))).andExpect(status().isOk());
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId();
    }

    private String groups() {
        return base() + "/maps/" + map.getPublicId() + "/token-groups";
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'))));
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
