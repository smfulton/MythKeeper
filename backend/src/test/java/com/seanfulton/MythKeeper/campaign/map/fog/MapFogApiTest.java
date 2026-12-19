package com.seanfulton.MythKeeper.campaign.map.fog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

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

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * Fog of war over HTTP and against PostgreSQL: every way a player could learn of something in it.
 * The left half of the map is revealed. Rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class MapFogApiTest {

    private static final double LIT = 0.25;
    private static final double DARK = 0.75;

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateRepository templates;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User player;
    private User other;
    private Campaign campaign;
    private CampaignMap map;
    private PlayerCharacter hero;
    private MapToken heroToken;
    private MapToken friendToken;
    private MapToken goblin;

    @BeforeEach
    void setUp() throws Exception {
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Fog");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);
        hero = character("Nyx", player);

        map = new CampaignMap();
        map.setCampaign(campaign);
        map.setName("Cave");
        map.setStorageKey("fog-test-" + System.nanoTime());
        map.setContentType("image/png");
        map.setSizeBytes(1);
        map.setWidth(1000);
        map.setHeight(500);
        map.setCreatedBy(gm);
        map.setNextPcNumber(3);
        map.setNextEnemyNumber(2);
        em.persist(map);
        heroToken = token(TokenKind.PC, 1, DARK);
        heroToken.setCharacter(hero);
        em.persist(heroToken);
        friendToken = token(TokenKind.PC, 2, LIT);
        friendToken.setCharacter(character("Friend", other));
        em.persist(friendToken);
        goblin = token(TokenKind.ENEMY, 1, DARK);
        goblin.setName("Goblin");
        em.persist(goblin);
        em.flush();

        send(gm, post(base() + "/live"), "{}").andExpect(status().isCreated());
        show();
        fog("{'enabled': true}").andExpect(status().isOk());
        revealLeft();
        events.clear();
    }

    // --- The fog itself ---

    @Test
    void aMapStartsWithoutFog_andItComesWithTheMapItself() throws Exception {
        fog("{'enabled': false}").andExpect(jsonPath("$.enabled").value(false)).andExpect(jsonPath("$.revealed").doesNotExist());
        codes(other).andExpect(jsonPath("$[*].code", containsInAnyOrder("P1", "P2", "E1")));

        fog("{'enabled': true}").andExpect(jsonPath("$.revealed").isNotEmpty()); // kept
        long version = map.getFogVersion();
        mvc.perform(as(player, get(base() + "/live"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.session.activeMap.fog.enabled").value(true))
                .andExpect(jsonPath("$.session.activeMap.fog.version").value(version));
        mvc.perform(as(gm, get(base() + "/maps"))).andExpect(jsonPath("$[0].fog.cols").value(512));
    }

    @Test
    void onlyGms_changeIt() throws Exception {
        send(player, put(mapUrl() + "/fog"), "{'enabled': false}").andExpect(status().isForbidden());
        send(player, post(mapUrl() + "/fog/fill"), "{'reveal': true}").andExpect(status().isForbidden());
        send(player, post(mapUrl() + "/fog/paint"), rectangle(true, 0, 1)).andExpect(status().isForbidden());
    }

    @Test
    void impossibleAreas_areRefused() throws Exception {
        for (String body : List.of("{'reveal': true, 'shape': 'RECTANGLE', 'points': [{'x': 0, 'y': 0}]}",
                "{'reveal': true, 'shape': 'BRUSH', 'points': [{'x': 0, 'y': 0}]}",
                "{'reveal': true, 'shape': 'BRUSH', 'radius': 0.1, 'points': []}",
                "{'reveal': true, 'shape': 'BRUSH', 'radius': 0.1, 'points': [null]}",
                "{'reveal': true, 'shape': 'BRUSH', 'radius': 0.1, 'points': [{'x': 2, 'y': 0}]}")) {
            paint(body).andExpect(status().isBadRequest());
        }
        fog("{'enabled': false}");
        paint(rectangle(true, 0, 1)).andExpect(status().isConflict());
    }

    @Test
    void changes_reachTheTable_orOnlyTheGms_whileTheMapIsntShown() throws Exception {
        paint(rectangle(false, 0, 0.1)).andExpect(status().isOk());
        assertTrue(last(Type.FOG_CHANGED).toTable());
        assertEquals(map.getFogVersion(), last(Type.FOG_CHANGED).event().fog().version());

        send(gm, put(base() + "/live/map"), "{'mapId': null}").andExpect(status().isOk());
        events.clear();
        send(gm, post(mapUrl() + "/fog/fill"), "{'reveal': true}").andExpect(status().isOk());
        assertEquals(Set.of(gm.getUsername()), last(Type.FOG_CHANGED).usernames());
        assertTrue(eventsTo(player).isEmpty());
    }

    // --- Tokens ---

    @Test
    void players_getTheTokensInTheLight_andTheirOwn() throws Exception {
        codes(gm).andExpect(jsonPath("$[*].code", containsInAnyOrder("P1", "P2", "E1")));
        codes(player).andExpect(jsonPath("$[*].code", contains("P1", "P2")));
        codes(other).andExpect(jsonPath("$[*].code", contains("P2")));
    }

    @Test
    void revealingAndHiding_bringsAndTakesTokens() throws Exception {
        send(gm, post(mapUrl() + "/fog/fill"), "{'reveal': true}").andExpect(status().isOk());
        assertEquals(List.of("E1"), tokensSent(player, Type.TOKEN_ADDED));
        assertEquals(List.of("P1", "E1"), tokensSent(other, Type.TOKEN_ADDED));
        assertTrue(eventsTo(gm).isEmpty(), "nothing changes for the GM's tokens");

        events.clear();
        send(gm, post(mapUrl() + "/fog/fill"), "{'reveal': false}").andExpect(status().isOk());
        assertEquals(Set.of(friendToken.getPublicId(), goblin.getPublicId()), Set.copyOf(removedFor(player)));
        assertEquals(Set.of(heroToken.getPublicId(), goblin.getPublicId()), Set.copyOf(removedFor(other)));
    }

    @Test
    void aTokenHiddenByTheGm_staysHiddenInTheLight() throws Exception {
        goblin.setHidden(true);
        em.flush();
        send(gm, post(mapUrl() + "/fog/fill"), "{'reveal': true}").andExpect(status().isOk());
        assertTrue(tokensSent(player, Type.TOKEN_ADDED).isEmpty());
    }

    @Test
    void walkingInAndOut_arrivesAsRemovedAndAdded() throws Exception {
        move(gm, goblin, LIT).andExpect(status().isOk());
        assertEquals(List.of("E1"), tokensSent(player, Type.TOKEN_ADDED));
        events.clear();
        move(gm, goblin, 0.3).andExpect(status().isOk());
        assertEquals(List.of("E1"), tokensSent(player, Type.TOKEN_MOVED));
        events.clear();
        move(gm, goblin, DARK).andExpect(status().isOk());
        assertEquals(List.of(goblin.getPublicId()), removedFor(player));
        assertEquals(1, eventsTo(player).size());
        events.clear();

        move(gm, goblin, 0.8).andExpect(status().isOk());
        send(gm, patch(tokenUrl(goblin)), "{'name': 'Boss', 'hp': 3, 'maxHp': 9}").andExpect(status().isOk());
        mvc.perform(as(gm, delete(tokenUrl(goblin))));
        send(gm, post(mapUrl() + "/tokens"), "{'kind': 'ENEMY', 'name': 'Ogre', 'x': 0.9, 'y': 0.5}").andExpect(status().isCreated());
        assertTrue(eventsTo(player).isEmpty(), "what happens in the fog stays there");
    }

    @Test
    void aPlayer_walksTheirOwnTokenInTheFog_andOthersOnlySeeItInTheLight() throws Exception {
        move(player, heroToken, 0.9).andExpect(status().isOk());
        assertEquals(List.of("P1"), tokensSent(player, Type.TOKEN_MOVED));
        assertTrue(eventsTo(other).isEmpty());
        move(player, heroToken, LIT).andExpect(status().isOk());
        assertEquals(List.of("P1"), tokensSent(other, Type.TOKEN_ADDED));
    }

    @Test
    void askingForATokenInTheFog_looksLikeItDoesntExist() throws Exception {
        move(player, goblin, LIT).andExpect(status().isNotFound());
        send(player, patch(tokenUrl(goblin)), "{'conditions': []}").andExpect(status().isNotFound());
        roll(player, goblin).andExpect(status().isNotFound());
    }

    @Test
    void anotherPlayer_takesOverTheTokenInTheFog() throws Exception {
        map.setCombatRound(1);
        map.setTurnToken(heroToken);
        heroToken.setInitiative(10);
        em.flush();
        send(gm, post(base() + "/characters/" + hero.getPublicId() + "/release"), "{}").andExpect(status().isOk());
        assertEquals(List.of(heroToken.getPublicId()), removedFor(player));
        assertNull(lastTo(player, Type.COMBAT_CHANGED).combat().turnTokenId());
        assertTrue(removedFor(other).isEmpty());
        codes(player).andExpect(jsonPath("$[*].code", not(hasItem("P1"))));
    }

    // --- Combat and chat ---

    @Test
    void whoseTurnItIs_isToldOnlyToThoseWhoSeeThem() throws Exception {
        roll(gm, heroToken, goblin, friendToken).andExpect(status().isOk());
        assertEquals(List.of("P1", "P2"), tokensSent(player, Type.TOKEN_UPDATED));
        assertEquals(List.of("P2"), tokensSent(other, Type.TOKEN_UPDATED));
        List<String> said = chat();
        assertTrue(said.stream().anyMatch(line -> line.startsWith("Friend rolled")));
        assertFalse(said.stream().anyMatch(line -> line.contains("Nyx") || line.contains("Goblin")));

        map.setCombatRound(1);
        map.setTurnToken(goblin);
        em.flush();
        combat(gm).andExpect(jsonPath("$.turnTokenId").value(goblin.getPublicId()));
        combat(player).andExpect(jsonPath("$.turnTokenId").doesNotExist()).andExpect(jsonPath("$.round").value(1));

        // Coming into the light tells whose turn it is; going back takes it away.
        move(gm, goblin, LIT);
        assertEquals(goblin.getPublicId(), lastTo(player, Type.COMBAT_CHANGED).combat().turnTokenId());
        send(gm, post(mapUrl() + "/fog/fill"), "{'reveal': false}");
        assertNull(lastTo(player, Type.COMBAT_CHANGED).combat().turnTokenId());
        assertEquals(goblin.getPublicId(), lastTo(gm, Type.COMBAT_CHANGED).combat().turnTokenId());

        map.setTurnToken(heroToken);
        em.flush();
        combat(player).andExpect(jsonPath("$.turnTokenId").value(heroToken.getPublicId()));
        combat(other).andExpect(jsonPath("$.turnTokenId").doesNotExist());
        send(player, post(mapUrl() + "/combat/next"), "{}").andExpect(status().isOk());
    }

    // --- Pings and measuring ---

    @Test
    void whatTheGmPointsAtInTheFog_staysWithTheGms() throws Exception {
        ping(gm, DARK);
        assertEquals(Set.of(gm.getUsername()), last(Type.PING).usernames());
        assertEquals(true, last(Type.PING).event().signal().gmOnly());
        ping(gm, LIT);
        assertTrue(last(Type.PING).toTable());
        assertNull(last(Type.PING).event().signal().gmOnly());
        ping(player, DARK);
        assertTrue(last(Type.PING).toTable(), "a player only knows of darkness there");
    }

    @Test
    void whatTheGmMeasuresFromOrToTheFog_staysWithTheGms() throws Exception {
        measure(gm, DARK, LIT);
        assertFalse(last(Type.MEASURE).toTable());
        measure(gm, LIT, 1.5);
        assertFalse(last(Type.MEASURE).toTable(), "past the edge of the dark side");
        measure(gm, LIT, 0.3);
        assertTrue(last(Type.MEASURE).toTable());
        measure(player, LIT, DARK);
        assertTrue(last(Type.MEASURE).toTable());
    }

    // --- Helpers ---

    private void show() throws Exception {
        send(gm, put(base() + "/live/map"), "{'mapId': '" + map.getPublicId() + "'}").andExpect(status().isOk());
    }

    private void revealLeft() throws Exception {
        paint(rectangle(true, 0, 0.5)).andExpect(status().isOk());
    }

    private static String rectangle(boolean reveal, double left, double right) {
        return "{'reveal': " + reveal + ", 'shape': 'RECTANGLE', 'points': [{'x': " + left + ", 'y': 0}, {'x': " + right + ", 'y': 1}]}";
    }

    private ResultActions fog(String body) throws Exception {
        return send(gm, put(mapUrl() + "/fog"), body);
    }

    private ResultActions paint(String body) throws Exception {
        return send(gm, post(mapUrl() + "/fog/paint"), body);
    }

    private ResultActions codes(User user) throws Exception {
        return mvc.perform(as(user, get(mapUrl() + "/tokens"))).andExpect(status().isOk());
    }

    private ResultActions combat(User user) throws Exception {
        return mvc.perform(as(user, get(mapUrl() + "/combat"))).andExpect(status().isOk());
    }

    private ResultActions move(User user, MapToken which, double x) throws Exception {
        return send(user, put(mapUrl() + "/tokens/positions"),
                "{'moves': [{'id': '" + which.getPublicId() + "', 'x': " + x + ", 'y': 0.5}]}");
    }

    private ResultActions roll(User user, MapToken... which) throws Exception {
        String ids = String.join(", ", Arrays.stream(which).map(token -> "'" + token.getPublicId() + "'").toList());
        return send(user, post(mapUrl() + "/combat/roll"), "{'tokenIds': [" + ids + "], 'dice': '1d20'}");
    }

    private void ping(User user, double x) throws Exception {
        send(user, post(base() + "/live/ping"), "{'mapId': '" + map.getPublicId() + "', 'x': " + x + ", 'y': 0.5}")
                .andExpect(status().is2xxSuccessful());
    }

    private void measure(User user, double from, double to) throws Exception {
        send(user, post(base() + "/live/measure"), "{'mapId': '" + map.getPublicId() + "', 'shape': 'RULER', 'x': " + from
                + ", 'y': 0.5, 'toX': " + to + ", 'toY': 0.5}").andExpect(status().is2xxSuccessful());
    }

    private LiveDelivery last(Type type) {
        return events.stream(LiveDelivery.class).filter(delivery -> delivery.event().type() == type).toList().getLast();
    }

    /** What this user got alone, not with the whole table. */
    private List<LiveEvent> eventsTo(User user) {
        return events.stream(LiveDelivery.class)
                .filter(delivery -> !delivery.toTable() && delivery.usernames().contains(user.getUsername()))
                .map(LiveDelivery::event).toList();
    }

    private LiveEvent lastTo(User user, Type type) {
        return eventsTo(user).stream().filter(event -> event.type() == type).toList().getLast();
    }

    private List<String> tokensSent(User user, Type type) {
        return eventsTo(user).stream().filter(event -> event.type() == type)
                .flatMap(event -> event.tokens().stream()).map(token -> token.code()).sorted(
                        Comparator.comparing((String code) -> code.startsWith("P") ? 0 : 1).thenComparing(code -> code)).toList();
    }

    private List<String> removedFor(User user) {
        return eventsTo(user).stream().filter(event -> event.type() == Type.TOKEN_REMOVED)
                .flatMap(event -> event.removedTokenIds().stream()).toList();
    }

    private List<String> chat() {
        return events.stream(LiveDelivery.class).filter(delivery -> delivery.event().type() == Type.MESSAGE)
                .map(delivery -> delivery.event().message().text()).toList();
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId();
    }

    private String mapUrl() {
        return base() + "/maps/" + map.getPublicId();
    }

    private String tokenUrl(MapToken which) {
        return mapUrl() + "/tokens/" + which.getPublicId();
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(json(body))));
    }

    private PlayerCharacter character(String name, User owner) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setName(name);
        character.setLevel(5);
        character.setSheetTemplate(templates.findByTemplateKey("basic").orElseThrow());
        character.changeOwner(owner);
        em.persist(character);
        return character;
    }

    private MapToken token(TokenKind kind, int number, double x) {
        MapToken created = new MapToken();
        created.setMap(map);
        created.setKind(kind);
        created.setNumber(number);
        created.setX(x);
        created.setY(0.5);
        return created;
    }

    private static String json(String text) {
        return text.replace('\'', '"');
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
