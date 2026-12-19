package com.seanfulton.MythKeeper.campaign.map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse.Health;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Tokens and the party view with sheets behind them, over HTTP and against PostgreSQL. Rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class TokenLinkApiTest {

    private static final String SHEET = "{'hp': {'current': 15, 'max': 40}, 'temp_hp': 5, 'dex': 14, 'alignment': 'Secret',"
            + " 'conditions': [{'name': 'Prone', 'notes': 'mud'}, {'name': 'Poisoned', 'rounds': 2}, {'name': 'Dazed', 'rounds': 1}]}";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateRepository templates;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User player;
    private User other;
    private Campaign campaign;
    private SheetTemplate fifth;
    private SheetTemplate basic;
    private PlayerCharacter hero;
    private PlayerCharacter plain;
    private CampaignMap map;
    private MapToken token;
    private MapToken plainToken;

    @BeforeEach
    void setUp() throws Exception {
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Link");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);
        fifth = templates.findByTemplateKey("fifth-edition").orElseThrow();
        basic = templates.findByTemplateKey("basic").orElseThrow();
        hero = character("Nyx", fifth, player);
        hero.setSheetValues(json(SHEET));
        plain = character("Plain", basic, other);

        map = new CampaignMap();
        map.setCampaign(campaign);
        map.setName("Cave");
        map.setStorageKey("token-link-test-" + System.nanoTime());
        map.setContentType("image/png");
        map.setSizeBytes(1);
        map.setWidth(1000);
        map.setHeight(500);
        map.setCreatedBy(gm);
        map.setNextPcNumber(3);
        em.persist(map);
        token = token(hero, 1);
        token.setHp(1); // left from before the link
        token.setMaxHp(2);
        token.setConditionList(List.of("Stale"));
        plainToken = token(plain, 2);
        plainToken.setHp(8);
        plainToken.setMaxHp(10);
        plainToken.setConditionList(List.of("Asleep"));
        em.flush();

        send(gm, post(base() + "/live"), "{}").andExpect(status().isCreated());
        send(gm, put(base() + "/live/map"), "{'mapId': '" + map.getPublicId() + "'}").andExpect(status().isOk());
        events.clear();
    }

    @Test
    void aToken_showsItsSheet_andNumbersOnlyToThoseWhoMayChangeThem() throws Exception {
        for (User user : List.of(gm, player)) {
            tokens(user).andExpect(jsonPath("$[0].hp").value(15)).andExpect(jsonPath("$[0].maxHp").value(40))
                    .andExpect(jsonPath("$[0].health").value("BLOODIED"))
                    .andExpect(jsonPath("$[0].conditions", contains("Prone", "Poisoned (2)", "Dazed (1)")));
        }
        tokens(other).andExpect(jsonPath("$[0].hp").doesNotExist()).andExpect(jsonPath("$[0].maxHp").doesNotExist())
                .andExpect(jsonPath("$[0].health").value("BLOODIED"))
                .andExpect(jsonPath("$[0].conditions", contains("Prone", "Poisoned (2)", "Dazed (1)")));

        hero.setSheetValues(json("{'hp': {'max': 40}}"));
        em.flush();
        tokens(gm).andExpect(jsonPath("$[0].hp").doesNotExist()).andExpect(jsonPath("$[0].health").doesNotExist())
                .andExpect(jsonPath("$[0].conditions", empty()));
    }

    @Test
    void countingOnTheSheet_reachesTheMap_asEachMaySeeIt() throws Exception {
        long version = token.getVersion();
        play(player, hero, "'field': 'hp', 'action': 'CHANGE', 'amount': -20").andExpect(status().isOk());

        assertEquals(0, sentTo(gm).hp());
        assertEquals(40, sentTo(player).maxHp());
        assertNull(sentTo(other).hp());
        assertNull(sentTo(other).maxHp());
        assertEquals(Health.DOWN, sentTo(other).health());
        assertTrue(sentTo(gm).version() > version);

        play(other, hero, "'field': 'hp', 'action': 'CHANGE', 'amount': 5").andExpect(status().isForbidden());
    }

    @Test
    void aHiddenToken_tellsPlayersNothing() throws Exception {
        token.setHidden(true);
        em.flush();
        play(gm, hero, "'field': 'hp', 'action': 'CHANGE', 'amount': -1").andExpect(status().isOk());
        assertEquals(15, sentTo(gm).hp(), "the temporary ones went first");
        assertTrue(allSentTo(player).isEmpty());
        assertTrue(allSentTo(other).isEmpty());
    }

    @Test
    void editingTheSheet_orTheCharacter_reachesTheMapToo() throws Exception {
        send(player, patch(sheet(hero)), "{" + template(hero) + ", 'values': {'hp': {'current': 30, 'max': 50}}}").andExpect(status().isOk());
        assertEquals(50, sentTo(gm).maxHp());
        events.clear();
        send(player, put(base() + "/characters/" + hero.getPublicId()), "{'name': 'Nyx the Grey', 'level': 4}").andExpect(status().isOk());
        assertEquals("Nyx the Grey", sentTo(other).name());
    }

    @Test
    void aTokenWithASheet_cantBeGivenItsOwnValues_othersCan() throws Exception {
        for (String change : List.of("'hp': 3", "'maxHp': 3", "'clearHp': true", "'conditions': []")) {
            send(gm, patch(tokenUrl(token)), "{" + change + "}").andExpect(status().isBadRequest());
        }
        send(gm, patch(tokenUrl(token)), "{'locked': true}").andExpect(status().isOk()).andExpect(jsonPath("$.hp").value(15));
        send(gm, patch(tokenUrl(plainToken)), "{'hp': 3, 'conditions': ['Prone (2)']}").andExpect(status().isOk())
                .andExpect(jsonPath("$.hp").value(3)).andExpect(jsonPath("$.conditions", contains("Prone (2)")));
        send(other, patch(tokenUrl(plainToken)), "{'conditions': []}").andExpect(status().isOk());
    }

    @Test
    void anotherTemplate_bringsTheTokensOwnValuesBack() throws Exception {
        changeTemplate(hero, basic);
        assertEquals(1, sentTo(gm).hp());
        assertEquals(List.of("Stale"), sentTo(gm).conditions());
        events.clear();
        changeTemplate(hero, fifth);
        assertEquals(15, sentTo(gm).hp());
        assertEquals(List.of("Prone", "Poisoned (2)", "Dazed (1)"), sentTo(other).conditions());
    }

    @Test
    void conditionsTheSheetKeepsPrivate_stayPrivateOnTheMap() throws Exception {
        // Not by changing the stored template: other tests read that.
        SheetTemplate secretive = new SheetTemplate();
        secretive.setTemplateKey("secretive-" + System.nanoTime());
        secretive.setName("Secretive");
        secretive.setVersion(1);
        secretive.setCreatedAt(java.time.LocalDateTime.now());
        secretive.setUpdatedAt(java.time.LocalDateTime.now());
        secretive.setDefinition(json("{'sections': [{'key': 's', 'label': 'S', 'fields': [{'key': 'woes', 'type': 'LIST', 'label': 'Woes', 'play': true,"
                + " 'columns': [{'key': 'woe', 'type': 'TEXT', 'label': 'Woe'}]}]}], 'roles': {'conditions': {'list': 'woes', 'name': 'woe'}}}"));
        em.persist(secretive);
        hero.setSheetTemplate(secretive);
        hero.setSheetValues(json("{'woes': [{'woe': 'Cursed'}]}"));
        em.flush();

        tokens(player).andExpect(jsonPath("$[0].conditions", contains("Cursed")));
        tokens(gm).andExpect(jsonPath("$[0].conditions", contains("Cursed"))).andExpect(jsonPath("$[0].hp").value(1));
        tokens(other).andExpect(jsonPath("$[0].conditions", empty()));
    }

    @Test
    void endingTheTurn_countsDownOnTheSheet() throws Exception {
        token.setInitiative(20);
        plainToken.setInitiative(10);
        em.flush();
        send(gm, post(mapUrl() + "/combat/start"), "{}").andExpect(status().isOk());
        events.clear();
        send(player, post(mapUrl() + "/combat/next"), "{'turnTokenId': '" + token.getPublicId() + "'}").andExpect(status().isOk());

        assertEquals(List.of("Prone", "Poisoned (1)"), sentTo(other).conditions());
        mvc.perform(as(player, get(sheet(hero)))).andExpect(jsonPath("$.values.conditions", hasSize(2)))
                .andExpect(jsonPath("$.values.conditions[0].notes").value("mud"))
                .andExpect(jsonPath("$.values.conditions[1].rounds").value(1));
        assertEquals(List.of("Stale"), token.conditionList(), "its own are left alone");
    }

    @Test
    void theParty_isEveryCharacterForTheGm_andTheirOwnForAPlayer() throws Exception {
        party(gm).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].characterName").value("Nyx"))
                .andExpect(jsonPath("$[0].defense.label").value("Armor class"))
                .andExpect(jsonPath("$[0].defense.value").value(12.0))
                .andExpect(jsonPath("$[0].hp.current").value(15.0))
                .andExpect(jsonPath("$[0].hp.buffer.value").value(5.0))
                .andExpect(jsonPath("$[0].hp.field.amounts.lose").value("Damage"))
                .andExpect(jsonPath("$[0].conditions.name").value("name"))
                .andExpect(jsonPath("$[0].conditions.rows", hasSize(3)))
                .andExpect(jsonPath("$[0].rests[*].key", contains("short", "long")))
                .andExpect(jsonPath("$[0].summary").value("Level 5"))
                .andExpect(jsonPath("$[1].characterName").value("Plain"))
                .andExpect(jsonPath("$[1].hp").doesNotExist())
                .andExpect(jsonPath("$[1].defense").doesNotExist())
                .andExpect(jsonPath("$[1].summary").value("Level 5"));
        party(player).andExpect(jsonPath("$[*].characterName", contains("Nyx")));
        party(other).andExpect(jsonPath("$[*].characterName", contains("Plain")));
        party(user("stranger")).andExpect(status().isNotFound());

        // Any member sees the whole sheet of an unclaimed one, but only the GM may change it.
        hero.changeOwner(null);
        em.flush();
        party(player).andExpect(jsonPath("$", empty()));
    }

    @Test
    void undoingARemoval_doesntBringOldValuesBack() throws Exception {
        map.setNextPcNumber(3);
        mvc.perform(as(gm, org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(tokenUrl(token))))
                .andExpect(status().is2xxSuccessful());
        play(gm, hero, "'field': 'hp', 'action': 'CHANGE', 'amount': 5").andExpect(status().isOk());
        send(gm, post(mapUrl() + "/tokens/restore"), "{'kind': 'PC', 'number': 1, 'characterId': '" + hero.getPublicId()
                + "', 'x': 0.5, 'y': 0.5, 'creatureSize': 'MEDIUM', 'size': 1, 'rotation': 0, 'hidden': false, 'locked': false,"
                + " 'hp': 15, 'maxHp': 40, 'conditions': ['Prone']}").andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.hp").value(20)).andExpect(jsonPath("$.conditions", hasSize(3)));
        assertFalse(allSentTo(other).isEmpty());
    }

    // --- Helpers ---

    /** The hero's token in the last event this user got. */
    private MapTokenResponse sentTo(User user) {
        return allSentTo(user).getLast();
    }

    private List<MapTokenResponse> allSentTo(User user) {
        return events.stream(LiveDelivery.class)
                .filter(delivery -> !delivery.toTable() && delivery.usernames().contains(user.getUsername()))
                .filter(delivery -> delivery.event().tokens() != null)
                .flatMap(delivery -> delivery.event().tokens().stream())
                .filter(sent -> hero.getPublicId().equals(sent.characterId()))
                .toList();
    }

    private ResultActions tokens(User user) throws Exception {
        return mvc.perform(as(user, get(mapUrl() + "/tokens"))).andExpect(status().isOk());
    }

    private ResultActions party(User user) throws Exception {
        return mvc.perform(as(user, get(base() + "/characters/party")));
    }

    private ResultActions play(User user, PlayerCharacter character, String what) throws Exception {
        return send(user, post(sheet(character) + "/play"), "{" + template(character) + ", " + what + "}");
    }

    private void changeTemplate(PlayerCharacter character, SheetTemplate to) throws Exception {
        send(player, put(sheet(character) + "/template"), "{'templateId': '" + to.getPublicId() + "'}").andExpect(status().isOk());
    }

    private static String template(PlayerCharacter character) {
        return "'templateId': '" + character.getSheetTemplate().getPublicId()
                + "', 'templateVersion': " + character.getSheetTemplate().getVersion();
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

    private String sheet(PlayerCharacter character) {
        return base() + "/characters/" + character.getPublicId() + "/sheet";
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(json(body))));
    }

    private PlayerCharacter character(String name, SheetTemplate template, User owner) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setName(name);
        character.setLevel(5);
        character.setSheetTemplate(template);
        character.changeOwner(owner);
        em.persist(character);
        return character;
    }

    private MapToken token(PlayerCharacter character, int number) {
        MapToken created = new MapToken();
        created.setMap(map);
        created.setKind(TokenKind.PC);
        created.setNumber(number);
        created.setCharacter(character);
        created.setX(0.5);
        created.setY(0.5);
        em.persist(created);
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
