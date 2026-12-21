package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Play tracking over HTTP and against PostgreSQL, on the 5th Edition sheet. Each test's data is rolled
 * back. No live session is running unless a test starts one.
 */
@SpringBootTest(properties = "app.rate-limits.chat=0") // one test rolls 30 times in a row
@AutoConfigureMockMvc
@Transactional
class SheetPlayApiTest {

    private static final JsonMapper MAPPER = new JsonMapper();

    private static final String PRONE = "{'name': 'Prone', 'rounds': 2}";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateRepository templates;

    private User gm;
    private User player;
    private User other;
    private Campaign campaign;
    private SheetTemplate template;
    private PlayerCharacter hero;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Play");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);
        template = templates.findByTemplateKey("fifth-edition").orElseThrow();

        hero = new PlayerCharacter();
        hero.setCampaign(campaign);
        hero.setName("Nyx");
        hero.setLevel(5);
        hero.setSheetTemplate(template);
        hero.changeOwner(player);
        em.persist(hero);
        stored("{'hp': {'current': 20, 'max': 40}, 'temp_hp': 5, 'con': 14, 'hit_dice': {'current': 2}, 'hit_die': 'd8',"
                + " 'slots_1': {'current': 1, 'max': 4}, 'concentration': 'Bless', 'conditions': [" + PRONE + "], 'old': 'kept',"
                + " 'features': [{'name': 'Surge', 'left': 0, 'max': 1, 'recovers': 'Short rest'}]}");
    }

    // --- Counting ---

    @Test
    void playerAndGm_count_withoutALiveSession() throws Exception {
        play(player, "'field': 'hp', 'action': 'CHANGE', 'amount': -7").andExpect(status().isOk())
                .andExpect(jsonPath("$.values.hp.current").value(18))
                .andExpect(jsonPath("$.values.hp.max").value(40))
                .andExpect(jsonPath("$.values.temp_hp").value(0))
                .andExpect(jsonPath("$.editable").value(true));
        play(gm, "'field': 'hp', 'action': 'CHANGE', 'amount': 100").andExpect(jsonPath("$.values.hp.current").value(40));
        play(gm, "'field': 'exhaustion', 'action': 'CHANGE', 'amount': 2").andExpect(jsonPath("$.values.exhaustion").value(2));
        em.refresh(hero);
        assertEquals("kept", MAPPER.readTree(hero.getSheetValues()).get("old").asString());
    }

    @Test
    void otherPlayers_cant_evenWhatTheySee() throws Exception {
        String prone = "'field': 'conditions', 'action': 'REMOVE_ROW', 'row': " + PRONE;
        play(other, prone).andExpect(status().isForbidden());
        rest(other, "short", "[]").andExpect(status().isForbidden());
        mvc.perform(as(other, get(url() + "/rests/short"))).andExpect(status().isForbidden());
        roll(other, "'field': 'hit_dice'").andExpect(status().isForbidden());
        play(user("stranger"), prone).andExpect(status().isNotFound());

        // They see conditions change, and nothing of rests or hit points.
        play(player, prone).andExpect(status().isOk()).andExpect(jsonPath("$.values.conditions").doesNotExist());
        mvc.perform(as(other, get(url()))).andExpect(jsonPath("$.values.conditions").doesNotExist())
                .andExpect(jsonPath("$.values.hp").doesNotExist())
                .andExpect(jsonPath("$.template.definition.rests").doesNotExist());

        hero.changeOwner(null);
        em.flush();
        play(player, "'field': 'hp', 'action': 'CHANGE', 'amount': 1").andExpect(status().isForbidden());
        play(gm, "'field': 'hp', 'action': 'CHANGE', 'amount': 1").andExpect(status().isOk());
    }

    @Test
    void theLastOne_isUsedOnce() throws Exception {
        String slot = "'field': 'slots_1', 'action': 'CHANGE', 'amount': -1";
        play(player, slot).andExpect(status().isOk()).andExpect(jsonPath("$.values.slots_1.current").value(0));
        play(gm, slot).andExpect(status().isConflict());
        play(gm, "'field': 'features', 'column': 'left', 'action': 'CHANGE', 'amount': -1,"
                + " 'row': {'name': 'Surge', 'left': 0, 'max': 1, 'recovers': 'Short rest'}").andExpect(status().isConflict());
    }

    @Test
    void setting_needsWhatWasShown() throws Exception {
        play(player, "'field': 'concentration', 'action': 'SET', 'value': 'Fly', 'shown': 'Web'").andExpect(status().isConflict());
        play(player, "'field': 'concentration', 'action': 'SET', 'value': 'Fly', 'shown': 'Bless'").andExpect(status().isOk())
                .andExpect(jsonPath("$.values.concentration").value("Fly"));
        play(player, "'field': 'concentration', 'action': 'SET', 'value': null, 'shown': 'Fly'")
                .andExpect(jsonPath("$.values.concentration").doesNotExist());
        play(player, "'field': 'temp_hp', 'action': 'SET', 'value': 8, 'shown': 4").andExpect(status().isConflict());
        play(player, "'field': 'temp_hp', 'action': 'SET', 'value': 8, 'shown': 5").andExpect(jsonPath("$.values.temp_hp").value(8));
        play(player, "'field': 'temp_hp', 'action': 'SET', 'value': -1, 'shown': 8").andExpect(status().isBadRequest());
        // Both ticked it: nothing to argue about.
        play(player, "'field': 'inspiration', 'action': 'SET', 'value': true").andExpect(jsonPath("$.values.inspiration").value(true));
        play(gm, "'field': 'inspiration', 'action': 'SET', 'value': true").andExpect(status().isOk());
    }

    @Test
    void rows_areFoundByWhatTheyHeld() throws Exception {
        play(gm, "'field': 'conditions', 'action': 'ADD_ROW', 'row': {'name': 'Poisoned'}").andExpect(status().isOk())
                .andExpect(jsonPath("$.values.conditions.length()").value(2));
        play(gm, "'field': 'conditions', 'column': 'rounds', 'action': 'CHANGE', 'amount': -1, 'row': " + PRONE)
                .andExpect(jsonPath("$.values.conditions[0].rounds").value(1));
        play(player, "'field': 'conditions', 'column': 'rounds', 'action': 'CHANGE', 'amount': -1, 'row': " + PRONE)
                .andExpect(status().isConflict());
        play(player, "'field': 'conditions', 'action': 'REMOVE_ROW', 'row': " + PRONE).andExpect(status().isConflict());
        play(player, "'field': 'conditions', 'action': 'ADD_ROW', 'row': {'name': ' '}").andExpect(status().isBadRequest());
    }

    @Test
    void whatIsntForPlay_isRefused() throws Exception {
        for (String what : new String[] {
                "'field': 'con', 'action': 'CHANGE', 'amount': 1", "'field': 'level', 'action': 'SET', 'value': 20, 'shown': 5",
                "'field': 'nothing', 'action': 'CHANGE', 'amount': 1", "'field': 'ac', 'action': 'SET', 'value': 1",
                "'field': 'hp', 'action': 'SET', 'value': {'current': 1}", "'field': 'hp', 'action': 'CHANGE'",
                "'field': 'hp', 'action': 'CHANGE', 'amount': 1.5", "'field': 'hp', 'action': 'REMOVE_ROW', 'row': {}",
                "'field': 'hp', 'column': 'current', 'action': 'CHANGE', 'amount': 1", "'field': 'hp'",
                "'field': 'concentration', 'action': 'CHANGE', 'amount': 1",
                "'field': 'features', 'action': 'ADD_ROW', 'row': {'name': 'Wish'}",
                "'field': 'features', 'column': 'max', 'action': 'CHANGE', 'amount': 1, 'row': {'name': 'Surge'}",
                "'field': 'conditions', 'action': 'ADD_ROW'"}) {
            play(player, what).andExpect(status().isBadRequest());
        }
        mvc.perform(as(player, post(url() + "/play").contentType(MediaType.APPLICATION_JSON).content(json("{'templateId': '"
                + template.getPublicId() + "', 'templateVersion': 2, 'field': 'hp', 'action': 'CHANGE', 'amount': 1}"))))
                .andExpect(status().isConflict());
    }

    // --- Rests ---

    @Test
    void aRest_givesBackWhatWasShown() throws Exception {
        JsonNode shown = preview("long");
        assertEquals("Hit points", shown.at("/0/label").asString());
        assertEquals("[\"hp\",\"temp_hp\",\"hit_dice\",\"slots_1\",\"features\"]",
                MAPPER.writeValueAsString(shown.valueStream().map(change -> change.get("field").asString()).toList()));

        play(gm, "'field': 'hp', 'action': 'CHANGE', 'amount': 3").andExpect(status().isOk());
        rest(player, "long", shown.toString()).andExpect(status().isConflict());

        // Everything but the spell slots.
        rest(player, "long", preview("long") + ", 'skip': [3]").andExpect(status().isOk())
                .andExpect(jsonPath("$.values.hp.current").value(40))
                .andExpect(jsonPath("$.values.temp_hp").value(0))
                .andExpect(jsonPath("$.values.hit_dice.current").value(5))
                .andExpect(jsonPath("$.values.slots_1.current").value(1))
                .andExpect(jsonPath("$.values.features[0].left").value(1))
                .andExpect(jsonPath("$.values.concentration").value("Bless"));
        mvc.perform(as(player, get(url() + "/rests/nap"))).andExpect(status().isNotFound());
        rest(player, "nap", "[]").andExpect(status().isNotFound());
    }

    // --- Rolls that change the sheet ---

    @Test
    void aHitDie_healsWithoutALiveSession_andIsToldInOne() throws Exception {
        JsonNode answer = MAPPER.readTree(roll(player, "'field': 'hit_dice'").andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").doesNotExist())
                .andExpect(jsonPath("$.label").value("Hit die"))
                .andExpect(jsonPath("$.roll.expression").value("1d8+2"))
                .andExpect(jsonPath("$.sheet.values.hit_dice.current").value(1))
                .andReturn().getResponse().getContentAsString());
        int healed = answer.at("/roll/total").asInt();
        assertEquals(20 + healed, answer.at("/sheet/values/hp/current").asInt());

        startLive();
        roll(player, "'field': 'hit_dice', 'die': 'd12'").andExpect(status().isBadRequest());
        roll(player, "'field': 'hit_dice', 'die': 'd8', 'mode': 'GM'").andExpect(status().isCreated())
                .andExpect(jsonPath("$.message.text").value("Hit die"))
                .andExpect(jsonPath("$.message.audience").value("GM"))
                .andExpect(jsonPath("$.sheet.values.hit_dice.current").value(0));
        roll(player, "'field': 'hit_dice'").andExpect(status().isConflict());
        stored("{'hit_dice': {'current': 2}, 'hit_die': 'd6, d10'}");
        roll(player, "'field': 'hit_dice'").andExpect(status().isBadRequest());
        stored("{'hit_dice': {'current': 2}}");
        roll(player, "'field': 'hit_dice'").andExpect(status().isBadRequest());
    }

    @Test
    void deathSaves_countThemselves_inALiveSession() throws Exception {
        String save = "'field': 'death_successes'";
        stored("{'hp': {'current': 0, 'max': 9}}");
        roll(player, save).andExpect(status().isConflict());
        startLive();
        for (int i = 0; i < 30; i++) {
            stored("{'hp': {'current': 0, 'max': 9}, 'death_successes': 1, 'death_failures': 1}");
            JsonNode answer = MAPPER.readTree(roll(player, save).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
            int die = answer.at("/roll/total").asInt();
            JsonNode values = answer.at("/sheet/values");
            String counted = values.path("death_successes").asInt(0) + " " + values.path("death_failures").asInt(0)
                    + " " + values.at("/hp/current").asInt();
            assertEquals(die == 20 ? "0 0 1" : die >= 10 ? "2 1 0" : die > 1 ? "1 2 0" : "1 3 0", counted, "rolled " + die);
            String text = die == 20 ? "Back up with 1 hit point" : die >= 10 ? "Success" : die > 1 ? "Failure" : "Third failure";
            assertEquals(text, answer.at("/roll/outcome").asString());
            // The chat tells it too.
            assertEquals(text, answer.at("/message/rollDetail/rolls/0/outcome").asString());
        }
        stored("{'hp': {'current': 1, 'max': 9}}");
        roll(player, save).andExpect(status().isConflict());
    }

    // --- Editing while someone plays ---

    @Test
    void editing_doesntOverwriteWhatChangedMeanwhile() throws Exception {
        String shown = "{'hp': {'current': 20, 'max': 40}, 'concentration': 'Bless'}";
        play(gm, "'field': 'hp', 'action': 'CHANGE', 'amount': -10").andExpect(jsonPath("$.values.hp.current").value(15));

        // A new maximum and the damage both stay.
        edit("{'hp': {'current': 20, 'max': 45}}", shown).andExpect(status().isOk())
                .andExpect(jsonPath("$.values.hp.current").value(15)).andExpect(jsonPath("$.values.hp.max").value(45));
        edit("{'hp': {'current': 30, 'max': 45}, 'concentration': 'Fly'}", shown).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Changed by someone else meanwhile: Hit points. Nothing is saved yet. Save again to keep yours."));
        play(gm, "'field': 'concentration', 'action': 'SET', 'value': null, 'shown': 'Bless'").andExpect(status().isOk());
        edit("{'concentration': 'Fly'}", shown).andExpect(status().isConflict());
        edit("{'concentration': 'Fly'}", "{}").andExpect(status().isOk());
        edit("{'concentration': 'Web'}", null).andExpect(status().isOk());
    }

    // --- Helpers ---

    private void stored(String values) {
        hero.setSheetValues(json(values));
        em.flush();
    }

    private void startLive() throws Exception {
        mvc.perform(as(gm, post("/api/v1/campaigns/" + campaign.getPublicId() + "/live")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))).andExpect(status().isCreated());
    }

    private JsonNode preview(String rest) throws Exception {
        return MAPPER.readTree(mvc.perform(as(player, get(url() + "/rests/" + rest))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("changes");
    }

    private ResultActions play(User user, String what) throws Exception {
        return send(user, post(url() + "/play"), what);
    }

    private ResultActions roll(User user, String what) throws Exception {
        return send(user, post(url() + "/rolls"), what);
    }

    private ResultActions rest(User user, String rest, String shown) throws Exception {
        return send(user, post(url() + "/rests/" + rest), "'shown': " + shown);
    }

    private ResultActions edit(String values, String shown) throws Exception {
        return send(player, patch(url()), "'values': " + values + (shown == null ? "" : ", 'shown': " + shown));
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String what) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(json(
                "{'templateId': '" + template.getPublicId() + "', 'templateVersion': " + template.getVersion() + ", " + what + "}"))));
    }

    private static String json(String text) {
        return text.replace('\'', '"');
    }

    private String url() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/characters/" + hero.getPublicId() + "/sheet";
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
