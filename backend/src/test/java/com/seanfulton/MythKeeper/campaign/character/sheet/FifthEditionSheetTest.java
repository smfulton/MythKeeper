package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The 5th Edition preset as V24 left it, and choosing a character's template. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FifthEditionSheetTest {

    private static final JsonMapper MAPPER = new JsonMapper();

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateService service;
    @Autowired private SheetTemplateRepository repository;

    private SheetTemplate basic;
    private SheetTemplate fifth;
    private User gm;
    private User player;
    private User other;
    private Campaign campaign;
    private PlayerCharacter hero;

    @BeforeEach
    void setUp() {
        basic = service.basic();
        fifth = repository.findByTemplateKey("fifth-edition").orElseThrow();
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Presets");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);

        hero = new PlayerCharacter();
        hero.setCampaign(campaign);
        hero.setName("Nyx");
        hero.setRace("Elf");
        hero.setLevel(5);
        hero.setSheetTemplate(basic);
        hero.changeOwner(player);
        em.persist(hero);
        em.flush();
    }

    /** The page runs the same cases, in fifthEdition.test.ts. */
    @Test
    void worksOutTheSharedCases() throws Exception {
        CompiledTemplate template = service.compiled(fifth);
        JsonNode shared;
        try (var in = getClass().getResourceAsStream("/sheet/fifth-edition-cases.json")) {
            shared = MAPPER.readTree(in);
        }
        for (JsonNode test : shared.get("cases")) {
            Map<String, Object> given = MAPPER.convertValue(test.get("values"), new TypeReference<>() {});
            Map<String, Object> values = SheetValues.read(template, given);
            assertEquals(given.keySet(), values.keySet(), "Refused in " + test.get("name"));
            Map<String, Double> computed = template.compute(values);
            test.get("computed").properties().forEach(expected -> {
                JsonNode number = expected.getValue();
                assertEquals(number.isNull() ? null : Double.valueOf(number.asDouble()), computed.get(expected.getKey()),
                        test.get("name") + ": " + expected.getKey());
            });
        }
    }

    @Test
    void whatCanBeRolled() {
        CompiledTemplate template = service.compiled(fifth);
        Map<String, Object> rogue = Map.of("level", 5L, "dex", 18L, "str", 8L, "stealth", "expertise", "initiative_bonus", 2L);
        Map.of("str", "1d20-1", "dex_save", "1d20+4", "stealth", "1d20+10", "initiative", "1d20+6", "death_successes", "1d20")
                .forEach((field, dice) -> assertEquals(dice,
                        template.dice(template.fields().get(field).roll(), rogue, Map.of()), field));
        // No spellcasting ability, no spell attack.
        assertNull(template.dice(template.fields().get("spell_attack").roll(), rogue, Map.of()));
        assertEquals("1d20+6", template.initiative(rogue));
        assertEquals(33, template.fields().values().stream().filter(field -> field.roll() != null).count());
        assertEquals(20, template.definition().rolls().advantage());
        assertEquals(20, template.definition().rolls().critical().from());

        Map<String, Object> bow = Map.of("name", "Bow", "to_hit", 7L, "damage", "1d8+4", "type", "Piercing");
        var columns = template.fields().get("attacks").columns();
        assertEquals("Bow · Attack", template.rollLabel(columns.get(1), bow));
        assertEquals("Bow · Damage · Piercing", template.rollLabel(columns.get(2), bow));
    }

    @Test
    void members_seeTheTemplates_basicFirst() throws Exception {
        String url = "/api/v1/campaigns/" + campaign.getPublicId() + "/sheet-templates";
        mvc.perform(as(other, get(url))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(basic.getPublicId()))
                .andExpect(jsonPath("$[0].name").value("Basic"))
                .andExpect(jsonPath("$[1].id").value(fifth.getPublicId()))
                .andExpect(jsonPath("$[1].name").value("5th Edition fantasy"));
        mvc.perform(as(user("stranger"), get(url))).andExpect(status().isNotFound());
    }

    @Test
    void aNewCharacter_hasTheChosenTemplate() throws Exception {
        create("{\"name\": \"Bo\", \"level\": 3, \"sheetTemplateId\": \"" + fifth.getPublicId() + "\"}")
                .andExpect(status().isCreated());
        create("{\"name\": \"Cy\"}").andExpect(status().isCreated());
        create("{\"name\": \"Di\", \"sheetTemplateId\": \"nothing\"}").andExpect(status().isNotFound());
        assertEquals("Bo fifth-edition, Cy basic, Nyx basic", jdbc.queryForObject(
                "SELECT string_agg(c.name || ' ' || t.template_key, ', ' ORDER BY c.name) FROM player_character c "
                        + "JOIN sheet_template t ON t.id = c.sheet_template_id WHERE c.campaign_id = ?",
                String.class, campaign.getId()));
    }

    @Test
    void switching_putsTheValuesAway_andBringsThemBack() throws Exception {
        change(player, fifth).andExpect(status().isOk())
                .andExpect(jsonPath("$.template.name").value("5th Edition fantasy"))
                .andExpect(jsonPath("$.values.race").value("Elf"))
                .andExpect(jsonPath("$.values.level").value(5))
                .andExpect(jsonPath("$.computed.prof").value(3.0))
                .andExpect(jsonPath("$.summary").value("Level 5 · Elf"));
        save(player, fifth, "{\"dex\": 18, \"class\": \"Rogue\"}").andExpect(status().isOk());
        // The same one again changes nothing.
        change(player, fifth).andExpect(status().isOk()).andExpect(jsonPath("$.values.dex").value(18));

        change(gm, basic).andExpect(status().isOk())
                .andExpect(jsonPath("$.values.class").value("Rogue"))
                .andExpect(jsonPath("$.values.dex").doesNotExist());
        // A page still open on the old template can't write into this one.
        save(player, fifth, "{\"dex\": 3}").andExpect(status().isConflict());

        change(player, fifth).andExpect(status().isOk())
                .andExpect(jsonPath("$.values.dex").value(18))
                .andExpect(jsonPath("$.computed.dex_mod").value(4.0));
        em.flush();
        em.refresh(hero);
        assertEquals(MAPPER.readTree("{\"basic\": {}}"), MAPPER.readTree(hero.getOtherSheetValues()));
    }

    @Test
    void onlyThoseWhoMayEdit_switch() throws Exception {
        change(other, fifth).andExpect(status().isForbidden());
        hero.changeOwner(null);
        em.flush();
        change(player, fifth).andExpect(status().isForbidden());
        change(gm, fifth).andExpect(status().isOk());
        mvc.perform(as(gm, put(url() + "/template").contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherPlayer_seesTheProfileSubclassAndConditions() throws Exception {
        change(player, fifth);
        save(player, fifth, """
                {"subclass": "Thief", "dex": 18, "alignment": "Neutral", "hp": {"current": 3, "max": 30},
                 "conditions": [{"name": "Prone", "rounds": 2}]}""").andExpect(status().isOk());
        mvc.perform(as(other, get(url()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.partial").value(true))
                .andExpect(jsonPath("$.values.length()").value(4)) // and race and level
                .andExpect(jsonPath("$.values.subclass").value("Thief"))
                .andExpect(jsonPath("$.values.conditions[0].name").value("Prone"))
                .andExpect(jsonPath("$.computed.length()").value(0));
    }

    @Test
    void migration_givesOldCharactersNoOtherValues() {
        jdbc.execute("CREATE SCHEMA preset_migration_test");
        jdbc.execute("SET LOCAL search_path TO preset_migration_test");
        jdbc.execute("CREATE TABLE sheet_template (LIKE public.sheet_template INCLUDING ALL)");
        jdbc.execute("CREATE TABLE player_character (id BIGINT, sheet_values JSONB)");
        jdbc.execute("INSERT INTO player_character VALUES (1, '{\"a\": 1}')");

        ScriptUtils.executeSqlScript(DataSourceUtils.getConnection(dataSource), // this transaction's
                new ClassPathResource("db/migration/V23__fifth_edition_sheet.sql"));

        assertEquals("{\"a\": 1} {}", jdbc.queryForObject(
                "SELECT sheet_values::text || ' ' || other_sheet_values::text FROM player_character", String.class));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.execute("UPDATE player_character SET other_sheet_values = '[]'"));
    }

    // --- Helpers ---

    private ResultActions change(User user, SheetTemplate template) throws Exception {
        return mvc.perform(as(user, put(url() + "/template").contentType(MediaType.APPLICATION_JSON)
                .content("{\"templateId\": \"" + template.getPublicId() + "\"}")));
    }

    private ResultActions save(User user, SheetTemplate template, String values) throws Exception {
        return mvc.perform(as(user, patch(url()).contentType(MediaType.APPLICATION_JSON).content(
                "{\"templateId\": \"" + template.getPublicId() + "\", \"templateVersion\": " + template.getVersion()
                        + ", \"values\": " + values + "}")));
    }

    private ResultActions create(String body) throws Exception {
        return mvc.perform(as(gm, post("/api/v1/campaigns/" + campaign.getPublicId() + "/characters")
                .contentType(MediaType.APPLICATION_JSON).content(body)));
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
