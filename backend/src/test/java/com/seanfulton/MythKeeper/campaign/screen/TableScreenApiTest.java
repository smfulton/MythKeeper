package com.seanfulton.MythKeeper.campaign.screen;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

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
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.screen.entity.TableScreen;
import com.seanfulton.MythKeeper.campaign.screen.service.ScreenClosedEvent;
import com.seanfulton.MythKeeper.campaign.screen.service.ScreenView;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** The table screen over HTTP and against PostgreSQL: who switches it, and that nothing secret reaches it. Rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class TableScreenApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User player;
    private Campaign campaign;
    private CampaignMap map;

    @BeforeEach
    void setUp() throws Exception {
        gm = user("gm");
        player = user("player");
        campaign = new Campaign();
        campaign.setName("The Sunken Crown");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        map = new CampaignMap();
        map.setCampaign(campaign);
        map.setName("Cave");
        map.setStorageKey("screen-test-" + System.nanoTime());
        map.setContentType("image/png");
        map.setSizeBytes(1);
        map.setWidth(1000);
        map.setHeight(1000);
        map.setCreatedBy(gm);
        em.persist(map);
        em.flush();
    }

    private void goLive() throws Exception {
        send(gm, post(base() + "/live"), "{}").andExpect(status().isCreated());
        send(gm, put(base() + "/live/map"), "{'mapId': '" + map.getPublicId() + "'}").andExpect(status().isOk());
    }

    @Test
    void onlyGms_seeTheLink_andTheSwitches() throws Exception {
        mvc.perform(as(gm, get(screen()))).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(nullValue()));
        send(gm, put(screen() + "/settings"), "{'dice': false}").andExpect(status().isConflict());
        newLink();
        mvc.perform(as(player, get(screen()))).andExpect(status().isForbidden());
        mvc.perform(as(player, post(screen()))).andExpect(status().isForbidden());
        mvc.perform(as(player, delete(screen()))).andExpect(status().isForbidden());
        send(player, put(screen() + "/settings"), "{'curtain': true}").andExpect(status().isForbidden());
        send(player, put(screen() + "/handout"), "{}").andExpect(status().isForbidden());

        send(gm, put(screen() + "/settings"), "{'dice': false}").andExpect(status().isOk())
                .andExpect(jsonPath("$.dice").value(false)).andExpect(jsonPath("$.initiative").value(true));
    }

    @Test
    void theLink_worksWithoutSigningIn_untilANewOneOrSwitchedOff() throws Exception {
        String first = newLink();
        assertEquals(24, first.length());
        watch(first).andExpect(status().isOk()).andExpect(jsonPath("$.campaignName").value("The Sunken Crown"))
                .andExpect(jsonPath("$.live").value(false)).andExpect(jsonPath("$.map").value(nullValue()));

        String second = newLink();
        assertNotEquals(first, second);
        watch(first).andExpect(status().isUnauthorized());
        assertTrue(events.stream(ScreenClosedEvent.class).anyMatch(event -> event.reader().equals(TableScreen.readerOf(campaign))));
        watch(second).andExpect(status().isOk());

        mvc.perform(as(gm, delete(screen()))).andExpect(status().isNoContent());
        watch(second).andExpect(status().isUnauthorized());
        watch("").andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/screen")).andExpect(status().isUnauthorized());
        mvc.perform(as(gm, get("/api/v1/screen"))).andExpect(status().isUnauthorized());
    }

    @Test
    void theCode_opensNothingElse() throws Exception {
        String code = newLink();
        for (String path : List.of("", "/live", "/maps", "/screen", "/handouts")) {
            mvc.perform(get(base() + path).header("Authorization", "Screen " + code)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void whoIsNoLongerAGm_cannotWatchOn() throws Exception {
        User dm = user("dm");
        member(dm, CampaignRole.DM);
        String code = newLink();
        em.flush();
        mvc.perform(as(gm, delete(base() + "/members/" + player.getUsername()))).andExpect(status().is2xxSuccessful());
        watch(code).andExpect(status().isOk()); // a player never knew it
        mvc.perform(as(gm, delete(base() + "/members/" + dm.getUsername()))).andExpect(status().is2xxSuccessful());
        watch(code).andExpect(status().isUnauthorized());
    }

    @Test
    void hiddenTokens_areNeverSent() throws Exception {
        goLive();
        String code = newLink();
        String goblin = enemy("Goblin", false);
        events.clear();
        String lurker = enemy("Lurker", true);
        assertTrue(seen().isEmpty());
        watch(code).andExpect(jsonPath("$.tokens[*].id", contains(goblin)))
                .andExpect(jsonPath("$.tokens[0].hp").value(nullValue()))
                .andExpect(content().string(not(containsString("Lurker"))));

        // Whose turn it is stays secret too.
        send(gm, patch(tokens() + "/" + lurker), "{'initiative': 20}").andExpect(status().isOk());
        send(gm, patch(tokens() + "/" + goblin), "{'initiative': 10}").andExpect(status().isOk());
        send(gm, post(base() + "/maps/" + map.getPublicId() + "/combat/start"), "{}").andExpect(status().isOk());
        watch(code).andExpect(jsonPath("$.combat.round").value(1)).andExpect(jsonPath("$.combat.turnTokenId").value(nullValue()));
        assertFalse(seen().toString().contains(lurker));

        send(gm, patch(tokens() + "/" + lurker), "{'hidden': false}").andExpect(status().isOk());
        assertTrue(seen().stream().anyMatch(event -> event.type() == Type.TOKEN_ADDED && event.tokens().getFirst().id().equals(lurker)));
    }

    @Test
    void theFog_hidesTokens_andOtherMapsAreMissing() throws Exception {
        String code = newLink();
        String image = "/api/v1/screen/maps/" + map.getPublicId() + "/image";
        mvc.perform(get(image).header("Authorization", "Screen " + code)).andExpect(status().isNotFound());
        goLive();
        enemy("Goblin", false);
        send(gm, put(base() + "/maps/" + map.getPublicId() + "/fog"), "{'enabled': true}").andExpect(status().isOk());
        watch(code).andExpect(jsonPath("$.map.fog.enabled").value(true)).andExpect(jsonPath("$.tokens", empty()));
        assertTrue(seen().stream().anyMatch(event -> event.type() == Type.TOKEN_REMOVED));
    }

    @Test
    void onlyPublicRolls_reachIt_withoutUsernames() throws Exception {
        goLive();
        newLink();
        events.clear();
        for (String text : List.of("hello there", "/gmroll 1d20", "/selfroll 1d20", "/pubnote we met [[1d4]] bards", "/w " + gm.getUsername() + " psst [[1d6]]")) {
            say(text);
        }
        assertTrue(seen().isEmpty(), seen().toString());

        say("/roll 1d20+3 Stealth");
        say("I swing [[1d20]]");
        List<LiveEvent> rolls = seen();
        assertEquals(List.of(Type.MESSAGE, Type.MESSAGE), rolls.stream().map(LiveEvent::type).toList());
        assertEquals("Stealth", rolls.getFirst().message().text());
        assertFalse(rolls.toString().contains(player.getUsername()), rolls.toString());
    }

    @Test
    void aRoll_comesWithTheDiceOfWhoRolled() throws Exception {
        newLink();
        goLive();
        String dice = "/api/v1/users/me/dice";
        mvc.perform(as(player, get("/api/v1/users/me"))).andExpect(jsonPath("$.dice").value(nullValue()));
        for (String wrong : List.of("{'style': 'SOLID', 'color': 'red', 'numbers': '#ffffff'}", "{'style': 'SOLID', 'color': '#ffffff'}",
                "{'style': 'CHEESE', 'color': '#ffffff', 'numbers': '#ffffff'}", "{'style': 'SOLID', 'color': '#ffffff;', 'numbers': '#ffffff'}")) {
            send(player, put(dice), wrong).andExpect(status().isBadRequest());
        }
        send(player, put(dice), "{'style': 'EMBER', 'color': '#FF8800', 'numbers': '#ffffff'}").andExpect(status().isOk())
                .andExpect(jsonPath("$.dice.style").value("EMBER")).andExpect(jsonPath("$.dice.color").value("#ff8800"));

        say("/roll 1d20");
        say("No dice here");
        List<LiveEvent> messages = events.stream(LiveDelivery.class).map(LiveDelivery::event).filter(event -> event.type() == Type.MESSAGE).toList();
        assertTrue(messages.stream().filter(event -> event.message().rollDetail() != null)
                .allMatch(event -> event.message().dice().color().equals("#ff8800") && event.message().withoutUsernames().dice() != null));
        assertTrue(messages.stream().anyMatch(event -> event.message().rollDetail() == null && event.message().dice() == null));
    }

    @Test
    void anInviteLink_saysWhoInvites_beforeSigningIn_andNothingElse() throws Exception {
        String code = JsonPath.read(send(gm, post(base() + "/invites"), "{'role': 'PLAYER'}").andReturn().getResponse().getContentAsString(), "$.inviteCode");
        String body = "{\"inviteCode\": \"" + code.toLowerCase() + "\"}";
        mvc.perform(post("/api/v1/invitations").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk())
                .andExpect(jsonPath("$.campaignName").value("The Sunken Crown")).andExpect(jsonPath("$.invitedBy").value(gm.getDisplayName()))
                .andExpect(jsonPath("$.asGm").value(false)).andExpect(jsonPath("$.campaignId").value(nullValue()))
                .andExpect(content().string(not(containsString(gm.getUsername() + "\""))));
        send(player, post("/api/v1/invitations"), "{'inviteCode': '" + code + "'}").andExpect(jsonPath("$.campaignId").value(campaign.getPublicId()));

        em.createQuery("update CampaignInvite i set i.expiresAt = :past where i.inviteCode = :code")
                .setParameter("past", java.time.LocalDateTime.now().minusMinutes(1)).setParameter("code", code).executeUpdate();
        em.clear();
        String expired = mvc.perform(post("/api/v1/invitations").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        mvc.perform(post("/api/v1/invitations").contentType(MediaType.APPLICATION_JSON).content("{\"inviteCode\": \"NOTACODE22\"}"))
                .andExpect(status().isNotFound()).andExpect(content().string(expired));
    }

    @Test
    void theRoom_seesAnInviteForADay_untilItIsPutAwayOrRevoked() throws Exception {
        String longLived = JsonPath.read(send(gm, post(base() + "/invites"), "{'expiresInDays': 30}").andReturn().getResponse().getContentAsString(), "$.inviteCode");
        String screen = newLink();
        watch(screen).andExpect(jsonPath("$.inviteCode").value(nullValue()));
        send(player, put(screen() + "/invite"), "{'shown': true}").andExpect(status().isForbidden());
        send(gm, put(screen() + "/invite"), "{'shown': true}").andExpect(status().isOk()).andExpect(jsonPath("$.invite").value(true));
        String shown = JsonPath.read(watch(screen).andReturn().getResponse().getContentAsString(), "$.inviteCode");
        assertNotEquals(longLived, shown);

        // The same one again, not another every time.
        send(gm, put(screen() + "/invite"), "{'shown': false}").andExpect(jsonPath("$.invite").value(false));
        watch(screen).andExpect(jsonPath("$.inviteCode").value(nullValue()));
        send(gm, put(screen() + "/invite"), "{'shown': true}");
        watch(screen).andExpect(jsonPath("$.inviteCode").value(shown));

        List<String> ids = JsonPath.read(mvc.perform(as(gm, get(base() + "/invites"))).andReturn().getResponse().getContentAsString(),
                "$[?(@.inviteCode == '" + shown + "')].id");
        mvc.perform(as(gm, delete(base() + "/invites/" + ids.get(0)))).andExpect(status().isNoContent());
        em.flush();
        em.clear();
        watch(screen).andExpect(status().isOk()).andExpect(jsonPath("$.inviteCode").value(nullValue()));
    }

    @Test
    void theXCard_isNeverSent() {
        assertEquals(Optional.empty(), ScreenView.of(LiveEvent.xCard("campaign", "tap")));
    }

    @Test
    void aHandout_showsOnlyWhileTheGmsWantIt() throws Exception {
        String code = newLink();
        String answer = mvc.perform(as(gm, multipart(base() + "/handouts").param("title", "Letter").param("body", "Come alone.")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(answer, "$.id");
        watch(code).andExpect(jsonPath("$.handout").value(nullValue()));

        send(gm, put(screen() + "/handout"), "{'handoutId': '" + id + "'}").andExpect(jsonPath("$.handoutId").value(id));
        watch(code).andExpect(jsonPath("$.handout.body").value("Come alone."));
        mvc.perform(as(player, get(base() + "/handouts"))).andExpect(jsonPath("$", empty())); // nobody was given it
        em.flush();
        em.clear(); // as in a request of its own
        events.clear();
        mvc.perform(as(gm, delete(base() + "/handouts/" + id))).andExpect(status().isNoContent());
        em.flush();
        em.clear();
        assertEquals(List.of(Type.SCREEN_CHANGED), seen().stream().map(LiveEvent::type).toList());
        watch(code).andExpect(status().isOk()).andExpect(jsonPath("$.handout").value(nullValue()));
        send(gm, put(screen() + "/handout"), "{'handoutId': '" + id + "'}").andExpect(status().isNotFound());
    }

    @Test
    void noUsername_canBeAScreens() {
        assertTrue(TableScreen.READER.length() > 100); // the longest username
    }

    // --- Helpers ---

    /** What a connected screen would have got, in order. */
    private List<LiveEvent> seen() {
        return events.stream(LiveDelivery.class)
                .filter(delivery -> delivery.toTable() || delivery.usernames().contains(TableScreen.readerOf(campaign)))
                .flatMap(delivery -> ScreenView.of(delivery.event()).stream()).toList();
    }

    private String newLink() throws Exception {
        return JsonPath.read(mvc.perform(as(gm, post(screen()))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.code");
    }

    private ResultActions watch(String code) throws Exception {
        return mvc.perform(get("/api/v1/screen").header("Authorization", "Screen " + code));
    }

    private void say(String text) throws Exception {
        send(player, post(base() + "/live/messages"), "{'text': '" + text + "'}").andExpect(status().isCreated());
    }

    private String enemy(String name, boolean hidden) throws Exception {
        return JsonPath.read(send(gm, post(tokens()), "{'kind': 'ENEMY', 'name': '" + name + "', 'count': 1, 'x': 0.5, 'y': 0.5, 'maxHp': 7, 'hidden': " + hidden + "}")
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId();
    }

    private String screen() {
        return base() + "/screen";
    }

    private String tokens() {
        return base() + "/maps/" + map.getPublicId() + "/tokens";
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'))));
    }

    private <B extends AbstractMockHttpServletRequestBuilder<B>> B as(User user, B request) {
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
