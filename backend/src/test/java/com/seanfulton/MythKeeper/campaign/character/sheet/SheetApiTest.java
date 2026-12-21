package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** Who sees and changes a sheet, over HTTP and against PostgreSQL. Each test's data is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SheetApiTest {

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
    void setUp() {
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Sheets");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);

        template = new SheetTemplate();
        template.setTemplateKey("sheet-api-test");
        template.setName("Test");
        template.setDefinition(SheetTemplateTest.sharedCases().get("template").toString());
        em.persist(template);

        hero = new PlayerCharacter();
        hero.setCampaign(campaign);
        hero.setName("Nyx");
        hero.setRace("Elf");
        hero.setLevel(5);
        hero.setDescription("Tall");
        hero.setSheetTemplate(template);
        hero.setSheetValues("{\"dex\": 18, \"luck\": {\"current\": 1, \"max\": 3}, \"notes\": \"Secretly a spy\", \"old\": \"kept\"}");
        hero.changeOwner(player);
        em.persist(hero);
        em.flush();
    }

    @Test
    void playerAndGm_seeAndEditEverything() throws Exception {
        for (User user : new User[] {player, gm}) {
            mvc.perform(as(user, get(url()))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.editable").value(true))
                    .andExpect(jsonPath("$.partial").value(false))
                    .andExpect(jsonPath("$.values.notes").value("Secretly a spy"))
                    .andExpect(jsonPath("$.values.old").doesNotExist())
                    .andExpect(jsonPath("$.computed.dex_mod").value(4.0))
                    .andExpect(jsonPath("$.template.definition.sections.length()").value(4))
                    .andExpect(jsonPath("$.summary").value("Level 5 · Elf · AC 12"));
            save(user, "{\"dex\": 16}").andExpect(status().isOk())
                    .andExpect(jsonPath("$.computed.dex_mod").value(3.0));
            save(user, "{\"dex\": 18}").andExpect(status().isOk());
        }
    }

    @Test
    void anotherPlayer_seesOnlyThePublicPart_andCantEdit() throws Exception {
        String body = mvc.perform(as(other, get(url()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.editable").value(false))
                .andExpect(jsonPath("$.partial").value(true))
                .andExpect(jsonPath("$.values.race").value("Elf"))
                .andExpect(jsonPath("$.values.luck.max").value(3))
                .andExpect(jsonPath("$.computed.armor").value(12.0))
                .andExpect(jsonPath("$.computed.length()").value(1))
                .andExpect(jsonPath("$.template.definition.sections.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        for (String hidden : new String[] {"spy", "notes", "stealth", "hp_max", "old"}) {
            assertEquals(-1, body.indexOf(hidden), hidden);
        }
        save(other, "{\"pronouns\": \"he/him\"}").andExpect(status().isForbidden());
    }

    @Test
    void unclaimed_isShownWholeToEveryMember_butOnlyTheGmEditsIt() throws Exception {
        hero.changeOwner(null);
        em.flush();
        mvc.perform(as(other, get(url()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.editable").value(false))
                .andExpect(jsonPath("$.partial").value(false))
                .andExpect(jsonPath("$.values.notes").value("Secretly a spy"));
        save(other, "{\"dex\": 3}").andExpect(status().isForbidden());
        save(gm, "{\"dex\": 3}").andExpect(status().isOk());
    }

    @Test
    void strangers_findNothing() throws Exception {
        User stranger = user("stranger");
        em.flush();
        mvc.perform(as(stranger, get(url()))).andExpect(status().isNotFound());
        save(stranger, "{}").andExpect(status().isNotFound());
        mvc.perform(get(url())).andExpect(status().isUnauthorized());
    }

    @Test
    void saving_changesOnlyTheGivenFields() throws Exception {
        save(player, "{\"class\": \"Rogue\", \"level\": 9, \"notes\": null, \"stealth\": \"expert\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.values.class").value("Rogue"))
                .andExpect(jsonPath("$.values.race").value("Elf"))
                .andExpect(jsonPath("$.values.notes").doesNotExist())
                .andExpect(jsonPath("$.values.dex").value(18))
                .andExpect(jsonPath("$.computed.stealth").value(12.0));
        em.flush();
        em.refresh(hero);
        // The profile is in the character's own columns, where the edit form and search use it.
        assertEquals("Rogue", hero.getClassName());
        assertEquals(9, hero.getLevel());
        assertEquals(false, hero.getSheetValues().contains("Rogue"));
        assertEquals(true, hero.getSheetValues().contains("kept"));
    }

    @Test
    void theLevel_isSavedOverWhatThePageShowed() throws Exception {
        int level = hero.getLevel();
        mvc.perform(as(player, patch(url()).contentType(MediaType.APPLICATION_JSON).content(
                "{\"templateId\": \"" + template.getPublicId() + "\", \"templateVersion\": 1, \"values\": {\"level\": 9},"
                        + " \"shown\": {\"level\": " + level + "}}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.values.level").value(9));
    }

    @Test
    void oneWrongValue_savesNothing() throws Exception {
        String before = hero.getSheetValues();
        for (String values : new String[] {"{\"str\": 12, \"dex\": 99}", "{\"str\": 12, \"nothing\": 1}",
                "{\"str\": 12, \"old\": 1}", "{\"str\": 12, \"armor\": 20}", "{\"str\": 12, \"level\": null}"}) {
            save(player, values).andExpect(status().isBadRequest());
        }
        assertEquals(before, hero.getSheetValues());
        mvc.perform(as(player, patch(url()).contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void templateChanges_keepTheCharacterWorking_andOldPagesCantSave() throws Exception {
        template.setDefinition("""
                {"sections": [{"key": "s", "label": "S", "fields": [
                    {"key": "dex", "type": "TEXT", "label": "Dexterity"},
                    {"key": "notes", "type": "LONG_TEXT", "label": "Notes"},
                    {"key": "fame", "type": "NUMBER", "label": "Fame"}]}]}""");
        template.setVersion(2);
        em.flush();

        mvc.perform(as(player, get(url()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.template.version").value(2))
                .andExpect(jsonPath("$.values.notes").value("Secretly a spy"))
                .andExpect(jsonPath("$.values.length()").value(1))
                .andExpect(jsonPath("$.summary").isEmpty());
        save(player, "{\"notes\": \"x\"}").andExpect(status().isConflict());
        template.setVersion(3);
        em.flush();
        mvc.perform(as(player, patch(url()).contentType(MediaType.APPLICATION_JSON).content(
                "{\"templateId\": \"" + template.getPublicId() + "\", \"templateVersion\": 3, \"values\": {\"fame\": 2}}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.values.fame").value(2));
    }

    @Test
    void newCharacters_startWithTheBasicTemplate_andTheListHasSummaries() throws Exception {
        mvc.perform(as(gm, get("/api/v1/campaigns/" + campaign.getPublicId() + "/characters"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].summary").value("Level 5 · Elf · AC 12"));

        // The quick edit form changes the same race the sheet shows.
        mvc.perform(as(player, put(url().replace("/sheet", "")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Nyx\", \"race\": \"Gnome\", \"level\": 5}"))).andExpect(status().isOk());
        mvc.perform(as(player, get(url()))).andExpect(jsonPath("$.values.race").value("Gnome"))
                .andExpect(jsonPath("$.values.dex").value(18));

        mvc.perform(as(gm, post("/api/v1/campaigns/" + campaign.getPublicId() + "/characters")
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Bo\", \"race\": \"Orc\"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.summary").value("Level 1 · Orc"));
    }

    // --- Helpers ---

    private ResultActions save(User user, String values) throws Exception {
        return mvc.perform(as(user, patch(url()).contentType(MediaType.APPLICATION_JSON).content(
                "{\"templateId\": \"" + template.getPublicId() + "\", \"templateVersion\": 1, \"values\": " + values + "}")));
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
    }}
