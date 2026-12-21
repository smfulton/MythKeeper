package com.seanfulton.MythKeeper.campaign.map.token;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    @Test
    void aFireball_halfToThoseWhoSaved_andHealingUpToMax() throws Exception {
        List<String> ids = ids(add("Goblin", 3)); // 7 HP each
        String none = ids(send(gm, post(tokensUrl()), "{'kind': 'ENEMY', 'name': 'Statue', 'x': 0.5, 'y': 0.5}")).get(0);
        String all = "['" + ids.get(0) + "', '" + ids.get(1) + "', '" + ids.get(2) + "', '" + none + "']";
        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + ", 'damage': 5, 'halfIds': ['" + ids.get(1) + "']}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3)) // the statue has no HP
                .andExpect(jsonPath("$[0].hp").value(2))
                .andExpect(jsonPath("$[1].hp").value(5))
                .andExpect(jsonPath("$[2].hp").value(2));
        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + ", 'damage': 9}")
                .andExpect(jsonPath("$[0].hp").value(0)).andExpect(jsonPath("$[0].health").value("DOWN"));
        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': ['" + ids.get(0) + "'], 'heal': 50}")
                .andExpect(jsonPath("$[0].hp").value(7));

        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + ", 'addConditions': ['Frightened (2)', 'Prone']}")
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].conditions", contains("Frightened (2)", "Prone")));
        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + ", 'addConditions': ['frightened'], 'removeConditions': ['Prone']}")
                .andExpect(jsonPath("$[0].conditions", contains("Frightened (2)")));

        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + "}").andExpect(status().isBadRequest());
        send(gm, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + ", 'damage': 1, 'heal': 1}").andExpect(status().isBadRequest());
        send(player, post(tokensUrl() + "/bulk"), "{'tokenIds': " + all + ", 'damage': 1}").andExpect(status().isForbidden());
    }

    @Test
    void hpFromDice_isRolledForEach() throws Exception {
        String body = send(gm, post(tokensUrl()), "{'kind': 'ENEMY', 'name': 'Orc', 'count': 20, 'x': 0.5, 'y': 0.5, 'hpDice': '2d8+2'}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        List<Integer> hp = JsonPath.read(body, "$[*].maxHp");
        assertEquals(hp, JsonPath.read(body, "$[*].hp"));
        assertTrue(hp.stream().allMatch(value -> value >= 4 && value <= 18));
        assertTrue(hp.stream().distinct().count() > 1);
        send(gm, post(tokensUrl()), "{'kind': 'ENEMY', 'name': 'Orc', 'x': 0.5, 'y': 0.5, 'hpDice': '2d8+'}").andExpect(status().isBadRequest());
    }

    @Test
    void playersSeeTheirOwnName_andTheGroupsColour() throws Exception {
        String body = send(gm, post(tokensUrl()), "{'kind': 'ENEMY', 'name': 'Darkling', 'count': 2, 'x': 0.5, 'y': 0.5, 'playerName': 'Shadow'}")
                .andExpect(jsonPath("$[1].name").value("Darkling 2"))
                .andExpect(jsonPath("$[1].playerName").value("Shadow 2"))
                .andExpect(jsonPath("$[0].groupColor").value("amber"))
                .andReturn().getResponse().getContentAsString();
        String group = JsonPath.read(body, "$[0].groupId");
        tokens(player).andExpect(jsonPath("$[1].name").value("Shadow 2"))
                .andExpect(jsonPath("$[1].playerName").isEmpty())
                .andExpect(jsonPath("$[1].groupColor").value("amber"));
        add("Rat", 2).andExpect(jsonPath("$[0].groupColor").value("cyan"));

        send(gm, patch(groups() + "/" + group), "{'playerName': 'Hooded figure', 'color': 'pink'}")
                .andExpect(jsonPath("$[0].playerName").value("Hooded figure 1"))
                .andExpect(jsonPath("$[0].groupColor").value("pink"));
        send(gm, patch(groups() + "/" + group), "{'color': 'plaid'}").andExpect(status().isBadRequest());
        send(gm, patch(groups() + "/" + group), "{'playerName': '', 'color': ''}")
                .andExpect(jsonPath("$[0].playerName").isEmpty())
                .andExpect(jsonPath("$[0].groupColor").isEmpty());
        tokens(player).andExpect(jsonPath("$[0].name").value("Darkling 1"));
    }

    @Test
    void aGroup_rollsOnce_andTakesOneTurn() throws Exception {
        List<String> darklings = ids(add("Darkling", 3));
        String ogre = ids(add("Ogre", 1)).get(0);
        String all = "['" + darklings.get(0) + "', '" + darklings.get(1) + "', '" + darklings.get(2) + "', '" + ogre + "']";
        String rolled = send(gm, post(combat() + "/roll"), "{'tokenIds': " + all + "}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> initiative = JsonPath.read(rolled, "$[?(@.name =~ /Darkling.*/)].initiative");
        assertEquals(1, initiative.stream().distinct().count());

        // Set them apart so the order is known: the Darklings first, then the Ogre.
        for (String id : darklings) {
            send(gm, patch(tokensUrl() + "/" + id), "{'initiative': 15, 'conditions': ['Frightened (1)']}").andExpect(status().isOk());
        }
        send(gm, patch(tokensUrl() + "/" + ogre), "{'initiative': 5}").andExpect(status().isOk());
        send(gm, post(combat() + "/start"), "{}").andExpect(jsonPath("$.turnTokenId").value(darklings.get(0)));
        send(gm, post(combat() + "/next"), "{}").andExpect(jsonPath("$.turnTokenId").value(ogre));
        tokens(gm).andExpect(jsonPath("$[2].conditions", empty())); // all three counted down
        send(gm, post(combat() + "/next"), "{}").andExpect(jsonPath("$.turnTokenId").value(darklings.get(0)))
                .andExpect(jsonPath("$.round").value(2));
        send(gm, post(combat() + "/previous"), "{}").andExpect(jsonPath("$.turnTokenId").value(ogre));
        send(gm, post(combat() + "/previous"), "{}").andExpect(jsonPath("$.turnTokenId").value(darklings.get(0)));

        // One of them on its own initiative takes its own turn.
        send(gm, patch(tokensUrl() + "/" + darklings.get(2)), "{'initiative': 10}").andExpect(status().isOk());
        send(gm, post(combat() + "/next"), "{}").andExpect(jsonPath("$.turnTokenId").value(darklings.get(2)));
    }

    // --- Helpers ---

    private String tokensUrl() {
        return base() + "/maps/" + map.getPublicId() + "/tokens";
    }

    private String combat() {
        return base() + "/maps/" + map.getPublicId() + "/combat";
    }

    private ResultActions add(String name, int count) throws Exception {
        return send(gm, post(base() + "/maps/" + map.getPublicId() + "/tokens"),
                "{'kind': 'ENEMY', 'name': '" + name + "', 'count': " + count + ", 'x': 0.5, 'y': 0.5, 'maxHp': 7}");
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
