package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Rolling from a sheet, over HTTP and against PostgreSQL. Each test's data is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SheetRollApiTest {

    private static final JsonMapper MAPPER = new JsonMapper();

    private static final String SWORD = "{'name': 'Sword', 'hit': 7, 'damage': '1d8 + 4'}";
    private static final String CLUB = "{'name': 'Club', 'hit': 2, 'damage': 'a lot'}";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;

    private User gm;
    private User player;
    private User other;
    private Campaign campaign;
    private SheetTemplate template;
    private PlayerCharacter hero;

    @BeforeEach
    void setUp() throws Exception {
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Rolls");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);

        template = new SheetTemplate();
        template.setTemplateKey("sheet-roll-test");
        template.setName("Test");
        // From 11 half of the attacks are critical hits, so both kinds turn up.
        template.setDefinition(json("""
                {'sections': [{'key': 's', 'label': 'S', 'fields': [
                    {'key': 'dex', 'type': 'ABILITY', 'label': 'Dexterity', 'modifier': 'floor((@dex - 10) / 2)',
                     'public': true, 'roll': {'dice': '1d20 + @dex_mod', 'label': 'Dexterity check'}},
                    {'key': 'luck', 'type': 'NUMBER', 'label': 'Luck'},
                    {'key': 'attacks', 'type': 'LIST', 'label': 'Attacks', 'columns': [
                        {'key': 'name', 'type': 'TEXT', 'label': 'Name'},
                        {'key': 'hit', 'type': 'NUMBER', 'label': 'To hit',
                         'roll': {'dice': '1d20 + @row.hit', 'label': '{name} · Attack', 'damage': 'damage'}},
                        {'key': 'damage', 'type': 'TEXT', 'label': 'Damage',
                         'roll': {'dice': '@row.damage', 'label': '{name} · Damage'}}]}]}],
                 'rolls': {'advantage': 20, 'critical': {'from': 11, 'damage': 'DOUBLE_DICE'}}}"""));
        em.persist(template);

        hero = new PlayerCharacter();
        hero.setCampaign(campaign);
        hero.setName("Nyx");
        hero.setLevel(5);
        hero.setSheetTemplate(template);
        hero.setSheetValues(json("{'dex': 18, 'attacks': [" + CLUB + ", " + SWORD + "]}"));
        hero.changeOwner(player);
        em.persist(hero);
        em.flush();
        mvc.perform(as(gm, post(live()).contentType(MediaType.APPLICATION_JSON).content("{}"))).andExpect(status().isCreated());
    }

    @Test
    void playerAndGm_rollAsTheCharacter() throws Exception {
        for (User user : new User[] {player, gm}) {
            roll(user, "'field': 'dex'").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.critical").value(false))
                    .andExpect(jsonPath("$.message.kind").value("ROLL"))
                    .andExpect(jsonPath("$.message.audience").value("TABLE"))
                    .andExpect(jsonPath("$.message.text").value("Dexterity check"))
                    .andExpect(jsonPath("$.message.rollExpression").value("1d20+4"))
                    .andExpect(jsonPath("$.message.speakerName").value("Nyx"))
                    .andExpect(jsonPath("$.message.speakerKind").value("CHARACTER"))
                    .andExpect(jsonPath("$.message.authorUsername").value(user.getUsername()));
        }
    }

    @Test
    void otherPlayers_cantRoll_notEvenAPublicValueOrAnUnclaimedCharacter() throws Exception {
        roll(other, "'field': 'dex'").andExpect(status().isForbidden());
        hero.changeOwner(null);
        em.flush();
        roll(other, "'field': 'dex'").andExpect(status().isForbidden());
        roll(player, "'field': 'dex'").andExpect(status().isForbidden());
        roll(gm, "'field': 'dex'").andExpect(status().isCreated());
        User stranger = user("stranger");
        roll(stranger, "'field': 'dex'").andExpect(status().isNotFound());
    }

    @Test
    void theMode_saysWhoReadsIt() throws Exception {
        roll(player, "'field': 'dex', 'mode': 'GM'").andExpect(jsonPath("$.message.audience").value("GM"));
        roll(player, "'field': 'dex', 'mode': 'SELF'").andExpect(jsonPath("$.message.audience").value("AUTHOR"));
        assertEquals(2, rollsSeenBy(player));
        assertEquals(1, rollsSeenBy(gm));
        assertEquals(0, rollsSeenBy(other));
    }

    @Test
    void advantage_rollsTheDieTwice() throws Exception {
        roll(player, "'field': 'dex', 'edge': 'ADVANTAGE'").andExpect(jsonPath("$.message.rollExpression").value("2d20kh1+4"));
        roll(player, "'field': 'dex', 'edge': 'DISADVANTAGE'").andExpect(jsonPath("$.message.rollExpression").value("2d20kl1+4"));
        roll(player, attack("damage", SWORD) + ", 'edge': 'ADVANTAGE'")
                .andExpect(jsonPath("$.message.rollExpression").value("1d8+4"));
    }

    @Test
    void attacks_sayWhetherTheyAreCritical() throws Exception {
        for (int i = 0; i < 20; i++) {
            String body = roll(player, attack("hit", SWORD) + ", 'edge': 'ADVANTAGE'").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.message.text").value("Sword · Attack"))
                    .andExpect(jsonPath("$.message.rollExpression").value("2d20kh1+7"))
                    .andReturn().getResponse().getContentAsString();
            JsonNode answer = MAPPER.readTree(body);
            assertEquals(answer.at("/message/rollTotal").asInt() - 7 >= 11, answer.get("critical").asBoolean(), body);
        }
    }

    @Test
    void damage_ofACriticalHit_doublesTheDice() throws Exception {
        roll(player, attack("damage", SWORD)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.message.text").value("Sword · Damage"))
                .andExpect(jsonPath("$.message.rollExpression").value("1d8+4"));
        roll(player, attack("damage", SWORD) + ", 'critical': true").andExpect(status().isCreated())
                .andExpect(jsonPath("$.critical").value(false))
                .andExpect(jsonPath("$.message.text").value("Sword · Damage · Critical hit"))
                .andExpect(jsonPath("$.message.rollExpression").value("2d8+4"));
        roll(player, attack("hit", SWORD) + ", 'critical': true").andExpect(status().isBadRequest());
        roll(player, "'field': 'dex', 'critical': true").andExpect(status().isBadRequest());
        roll(player, attack("damage", CLUB)).andExpect(status().isBadRequest());
    }

    @Test
    void withoutItsRules_theSheetHasNoAdvantageOrCriticals() throws Exception {
        template.setDefinition(template.getDefinition().replaceFirst("\"rolls\": .*}}", "\"rolls\": null}"));
        template.setVersion(2);
        em.flush();
        String attack = attack("hit", SWORD);
        for (int i = 0; i < 10; i++) {
            roll(player, attack).andExpect(status().isCreated()).andExpect(jsonPath("$.critical").value(false));
        }
        roll(player, attack + ", 'edge': 'ADVANTAGE'").andExpect(status().isBadRequest());
        roll(player, attack + ", 'edge': 'NONE'").andExpect(status().isCreated());
        roll(player, attack("damage", SWORD) + ", 'critical': true").andExpect(status().isBadRequest());
    }

    @Test
    void onlyASavedRowIsRolled() throws Exception {
        // Better than what is saved, already changed by someone else, or gone.
        roll(player, attack("hit", "{'name': 'Sword', 'hit': 70, 'damage': '1d8 + 4'}")).andExpect(status().isConflict());
        roll(player, attack("damage", "{'name': 'Sword', 'hit': 7, 'damage': '9d8'}")).andExpect(status().isConflict());
        roll(player, attack("hit", "{}")).andExpect(status().isConflict());
        roll(player, "'field': 'attacks', 'column': 'hit'").andExpect(status().isBadRequest());
        assertEquals(0, rollsSeenBy(player));

        hero.setSheetValues(json("{'attacks': [" + SWORD + "]}"));
        em.flush();
        roll(player, attack("hit", SWORD)).andExpect(status().isCreated());
        roll(player, attack("hit", CLUB)).andExpect(status().isConflict());
    }

    @Test
    void whatTheTemplateDoesntRoll_isRefused() throws Exception {
        for (String what : new String[] {"'field': 'luck'", "'field': 'nothing'", "'field': 'dex', 'column': 'hit'",
                "'field': 'attacks'", attack("name", SWORD), attack("nothing", SWORD), "'column': 'hit'",
                "'field': 'dex', 'mode': 'WHISPER'"}) {
            roll(player, what).andExpect(status().isBadRequest());
        }
        template.setVersion(2);
        em.flush();
        mvc.perform(as(player, post(url()).contentType(MediaType.APPLICATION_JSON).content(json(
                "{'templateId': '" + template.getPublicId() + "', 'templateVersion': 1, 'field': 'dex'}"))))
                .andExpect(status().isConflict());
    }

    @Test
    void withoutALiveSession_nothingIsRolled() throws Exception {
        mvc.perform(as(gm, post(live() + "/end"))).andExpect(status().isNoContent());
        roll(player, "'field': 'dex'").andExpect(status().isConflict());
        roll(other, "'field': 'dex'").andExpect(status().isForbidden());
    }

    // --- Helpers ---

    private static String attack(String column, String row) {
        return "'field': 'attacks', 'column': '" + column + "', 'row': " + row;
    }

    private ResultActions roll(User user, String what) throws Exception {
        return mvc.perform(as(user, post(url()).contentType(MediaType.APPLICATION_JSON).content(json(
                "{'templateId': '" + template.getPublicId() + "', 'templateVersion': " + template.getVersion() + ", " + what + "}"))));
    }

    private long rollsSeenBy(User user) throws Exception {
        String body = mvc.perform(as(user, get(live()))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long count = 0;
        for (JsonNode message : MAPPER.readTree(body).get("messages")) {
            count += "ROLL".equals(message.get("kind").asString()) ? 1 : 0;
        }
        return count;
    }

    private static String json(String text) {
        return text.replace('\'', '"');
    }

    private String live() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/live";
    }

    private String url() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/characters/" + hero.getPublicId() + "/sheet/rolls";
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
