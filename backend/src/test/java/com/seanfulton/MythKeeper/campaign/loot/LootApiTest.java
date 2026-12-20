package com.seanfulton.MythKeeper.campaign.loot;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** The party's loot over HTTP and against PostgreSQL. Simultaneous changes are in LootDatabaseTest. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class LootApiTest {

    private static final String STASH = "{}";
    private static final String UNKNOWN = "zzzzzzzzzzzz";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateService sheetTemplates;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User dm;
    private User alice;
    private User bob;
    private User stranger;
    private Campaign campaign;
    private Campaign other;
    /** Played by alice, by bob and by nobody. */
    private String thorin;
    private String lyra;
    private String spare;
    private String elsewhere;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        dm = user("dm");
        alice = user("alice");
        bob = user("bob");
        stranger = user("stranger");
        campaign = campaign("The Hollow King", gm);
        member(campaign, dm, CampaignRole.DM);
        member(campaign, alice, CampaignRole.PLAYER);
        member(campaign, bob, CampaignRole.PLAYER);
        other = campaign("Elsewhere", stranger);
        member(other, alice, CampaignRole.PLAYER);
        thorin = character(campaign, "Thorin", alice);
        lyra = character(campaign, "Lyra", bob);
        spare = character(campaign, "Spare", null);
        elsewhere = character(other, "Elsa", alice);
    }

    // --- who sees what ---

    @Test
    void everyMemberSeesTheStashAndWhoCarriesWhat() throws Exception {
        String gold = currency("Gold");
        add(gm, STASH, "Rope", 2);
        add(alice, carried(thorin), "Torch", 5);
        money(gm, STASH, gold, 120).andExpect(status().isOk());

        for (User member : List.of(gm, dm, alice, bob)) {
            loot(member)
                    .andExpect(jsonPath("$.currencies[*].name", contains("Gold")))
                    .andExpect(jsonPath("$.stash.money[0].amount").value(120))
                    .andExpect(jsonPath("$.stash.items[*].name", contains("Rope")))
                    .andExpect(jsonPath("$.characters[*].name", contains("Lyra", "Spare", "Thorin")))
                    .andExpect(jsonPath("$.characters[2].items[0].quantity").value(5))
                    .andExpect(jsonPath("$.characters[2].playedBy").value("alice"))
                    .andExpect(jsonPath("$.log", hasSize(3)))
                    .andExpect(jsonPath("$.log[0].text").value("gm added 120 Gold to the stash."));
        }
        loot(alice).andExpect(jsonPath("$.characters[*].mine", contains(false, false, true)))
                .andExpect(jsonPath("$.characters[*].editable", contains(false, false, true)));
        loot(dm).andExpect(jsonPath("$.characters[*].editable", contains(true, true, true)));
    }

    @Test
    void aStranger_findsNothing() throws Exception {
        String rope = add(gm, STASH, "Rope", 2);
        send(stranger, get(url("")), "").andExpect(status().isNotFound());
        send(stranger, post(url("/items")), item(STASH, "X", 1)).andExpect(status().isNotFound());
        send(stranger, post(url("/items/" + rope + "/change")), change(STASH, -1)).andExpect(status().isNotFound());
        send(stranger, post(url("/currencies")), name("Gold")).andExpect(status().isNotFound());
        mvc.perform(get(url(""))).andExpect(status().isUnauthorized());
        // Through a campaign of their own it isn't there either.
        String theirs = "/api/v1/campaigns/" + other.getPublicId() + "/loot";
        send(stranger, post(theirs + "/items/" + rope + "/change"), change(STASH, -1)).andExpect(status().isNotFound());
        send(stranger, post(theirs + "/items"), item(carried(thorin), "X", 1)).andExpect(status().isNotFound());
        assertEquals(2, quantity(rope));
    }

    @Test
    void gmNotes_areOnlyForGms_alsoWhenAPlayerCarriesOrEditsTheItem() throws Exception {
        send(gm, post(url("/items")), "{\"holder\": {}, \"name\": \"Ring\", \"quantity\": 2, \"notes\": \"Warm\", \"gmNotes\": \"Cursed\"}")
                .andExpect(status().isOk());
        String ring = find(gm, "Ring");
        move(alice, ring, STASH, carried(thorin), 1).andExpect(status().isOk()).andExpect(content().string(not(containsString("Cursed"))));
        loot(alice).andExpect(content().string(not(containsString("Cursed"))));

        String taken = id(loot(gm), "$.characters[2].items[0].id");
        send(alice, put(url("/items/" + taken)), "{\"name\": \"Ring of fire\", \"notes\": \"\", \"gmNotes\": \"mine\"}")
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("Cursed"))));
        loot(gm).andExpect(jsonPath("$.characters[2].items[0].gmNotes").value("Cursed"))
                .andExpect(jsonPath("$.characters[2].items[0].name").value("Ring of fire"));

        // A change of the GM notes alone is nothing the players hear of.
        int before = log(alice).size();
        events.clear();
        send(gm, put(url("/items/" + ring)), "{\"name\": \"Ring\", \"notes\": \"Warm\", \"gmNotes\": \"Very cursed\"}").andExpect(status().isOk());
        assertOnlyGmsHeard();
        assertEquals(before, log(alice).size());
        loot(gm).andExpect(jsonPath("$.stash.items[0].gmNotes").value("Very cursed"));
    }

    // --- prepared treasure ---

    @Test
    void aTreasure_doesNotExistForPlayers() throws Exception {
        String gold = currency("Gold");
        events.clear();
        int lines = log(alice).size();
        String hoard = treasure("Dragon hoard");
        String crown = add(gm, prepared(hoard), "Crown", 1);
        money(dm, prepared(hoard), gold, 500).andExpect(status().isOk());
        send(gm, put(url("/items/" + crown)), name("Iron crown")).andExpect(status().isOk());

        assertOnlyGmsHeard();
        assertEquals(lines, log(alice).size());
        loot(alice).andExpect(jsonPath("$.treasures", empty()))
                .andExpect(jsonPath("$.stash.items", empty()))
                .andExpect(jsonPath("$.stash.money", empty()))
                .andExpect(content().string(not(containsString("rown"))))
                .andExpect(content().string(not(containsString("hoard"))));
        loot(dm).andExpect(jsonPath("$.treasures[0].name").value("Dragon hoard"))
                .andExpect(jsonPath("$.treasures[0].items[0].name").value("Iron crown"))
                .andExpect(jsonPath("$.treasures[0].money[0].amount").value(500));

        // Whatever a player tries, it answers the same as for something that was never there.
        assertSameAnswer(post(url("/items/" + crown + "/move")), post(url("/items/" + UNKNOWN + "/move")), move(prepared(hoard), STASH, 1), 404);
        assertSameAnswer(post(url("/items/" + crown + "/move")), post(url("/items/" + UNKNOWN + "/move")), move(STASH, carried(thorin), 1), 404);
        assertSameAnswer(post(url("/items/" + crown + "/change")), post(url("/items/" + UNKNOWN + "/change")), change(STASH, -1), 404);
        assertSameAnswer(put(url("/items/" + crown)), put(url("/items/" + UNKNOWN)), name("Mine"), 404);
        assertSameAnswer(post(url("/treasures/" + hoard + "/give-out")), post(url("/treasures/" + UNKNOWN + "/give-out")), "", 403);
        assertSameAnswer(delete(url("/treasures/" + hoard)), delete(url("/treasures/" + UNKNOWN)), "", 403);
        String real = send(alice, post(url("/money/move")), moveMoney(prepared(hoard), carried(thorin), gold, 1))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        String made = send(alice, post(url("/money/move")), moveMoney(prepared(UNKNOWN), carried(thorin), gold, 1))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        assertEquals(message(made), message(real));
        send(alice, post(url("/items")), item(prepared(hoard), "Dung", 1)).andExpect(status().isNotFound());
        loot(gm).andExpect(jsonPath("$.treasures[0].items", hasSize(1)));
        mvc.perform(get("/api/v1/campaigns/" + campaign.getPublicId() + "/search").param("q", "crown")
                .header("Authorization", bearer(alice))).andExpect(content().string(not(containsString("rown"))));
    }

    @Test
    void givingOut_movesAllOfItToTheStash_andNeverNamesTheTreasure() throws Exception {
        String gold = currency("Gold");
        money(gm, STASH, gold, 50);
        add(gm, STASH, "Potion", 1);
        String hoard = treasure("Vampire's grave");
        send(gm, post(url("/treasures/" + hoard + "/give-out")), "").andExpect(status().isConflict()); // nothing in it
        add(gm, prepared(hoard), "Potion", 2);
        add(gm, prepared(hoard), "Crown", 1);
        money(gm, prepared(hoard), gold, 200);
        events.clear();

        send(dm, post(url("/treasures/" + hoard + "/give-out")), "").andExpect(status().isOk()).andExpect(jsonPath("$.treasures", empty()));

        assertEquals(1, events.stream(LiveDelivery.class).filter(sent -> sent.event().type() == Type.LOOT_CHANGED && sent.toTable()).count());
        loot(alice).andExpect(jsonPath("$.stash.money[0].amount").value(250))
                .andExpect(jsonPath("$.stash.items[*].name", contains("Crown", "Potion")))
                .andExpect(jsonPath("$.stash.items[1].quantity").value(3)) // joined the one that was there
                .andExpect(jsonPath("$.log[0].text").value("The party found 200 Gold, Crown, 2 × Potion."))
                .andExpect(content().string(not(containsString("Vampire"))));
        send(gm, post(url("/treasures/" + hoard + "/give-out")), "").andExpect(status().isNotFound());
    }

    @Test
    void gmsGiveOneThingFromATreasure_andTakeThingsBackIntoIt() throws Exception {
        String hoard = treasure("Secret cache");
        String gem = add(gm, prepared(hoard), "Gem", 3);
        move(gm, gem, prepared(hoard), carried(spare), 1).andExpect(status().isOk());
        loot(alice).andExpect(jsonPath("$.characters[1].items[0].name").value("Gem"))
                .andExpect(jsonPath("$.log[0].text").value("gm gave Gem to Spare."));

        String rope = add(gm, STASH, "Rope", 1);
        move(gm, rope, STASH, prepared(hoard), 1).andExpect(status().isOk());
        loot(bob).andExpect(jsonPath("$.stash.items", empty()))
                .andExpect(jsonPath("$.log[0].text").value("gm removed Rope from the stash."))
                .andExpect(content().string(not(containsString("cache"))));
        send(gm, delete(url("/treasures/" + hoard)), "").andExpect(status().isOk());
        assertEquals(1, rows("loot_item")); // only Spare's gem
    }

    // --- players ---

    @Test
    void playersChangeTheStashAndTheirOwn_notWhatAnotherCarries() throws Exception {
        String gold = currency("Gold");
        money(alice, STASH, gold, 30).andExpect(status().isOk());
        String rope = add(alice, STASH, "Rope", 3);
        move(bob, rope, STASH, carried(lyra), 1).andExpect(status().isOk());
        String hers = id(loot(bob), "$.characters[0].items[0].id");

        // alice can't take from Lyra, add to her, spend for her or rename her rope; she can give her something.
        move(alice, hers, carried(lyra), carried(thorin), 1).andExpect(status().isForbidden());
        move(alice, hers, carried(lyra), STASH, 1).andExpect(status().isForbidden());
        send(alice, post(url("/items/" + hers + "/change")), change(carried(lyra), -1)).andExpect(status().isForbidden());
        send(alice, put(url("/items/" + hers)), name("String")).andExpect(status().isForbidden());
        send(alice, post(url("/items")), item(carried(lyra), "Stone", 1)).andExpect(status().isForbidden());
        money(alice, carried(lyra), gold, 5).andExpect(status().isForbidden());
        send(alice, post(url("/money/move")), moveMoney(carried(lyra), STASH, gold, 1)).andExpect(status().isForbidden());

        send(alice, post(url("/money/move")), moveMoney(STASH, carried(thorin), gold, 20)).andExpect(status().isOk());
        send(alice, post(url("/money/move")), moveMoney(carried(thorin), carried(lyra), gold, 5)).andExpect(status().isOk())
                .andExpect(jsonPath("$.log[0].text").value("alice moved 5 Gold from Thorin to Lyra."));
        money(alice, carried(thorin), gold, -16).andExpect(status().isConflict());
        money(alice, carried(thorin), gold, -15).andExpect(status().isOk()).andExpect(jsonPath("$.characters[2].money", empty()));

        // Nobody plays Spare, so only a GM could get it back.
        move(alice, rope, STASH, carried(spare), 1).andExpect(status().isForbidden());
        move(dm, rope, STASH, carried(spare), 1).andExpect(status().isOk());
    }

    @Test
    void currenciesAndTreasures_areForGms() throws Exception {
        String gold = currency("Gold");
        for (MockHttpServletRequestBuilder request : List.of(post(url("/currencies")), put(url("/currencies/" + gold)),
                delete(url("/currencies/" + gold)), post(url("/treasures")))) {
            send(alice, request, name("Silver")).andExpect(status().isForbidden());
        }
        send(dm, post(url("/currencies")), name(" gold ")).andExpect(status().isConflict());
        send(dm, post(url("/currencies")), name("x".repeat(31))).andExpect(status().isBadRequest());
        send(dm, put(url("/currencies/" + gold)), name("GOLD")).andExpect(status().isOk());
    }

    @Test
    void aCurrencyThatSomeoneHas_staysUntilItIsGone() throws Exception {
        String gold = currency("Gold");
        money(gm, carried(thorin), gold, 3);
        send(gm, delete(url("/currencies/" + gold)), "").andExpect(status().isConflict());
        money(gm, carried(thorin), gold, -3);
        send(gm, delete(url("/currencies/" + gold)), "").andExpect(status().isOk()).andExpect(jsonPath("$.currencies", empty()));
    }

    // --- items ---

    @Test
    void theSameThingJoins_otherNotesDoNot_andPartOfAStackMoves() throws Exception {
        String arrows = add(alice, STASH, "Arrow", 20);
        add(bob, STASH, " Arrow ", 5);
        send(alice, post(url("/items")), "{\"holder\": {}, \"name\": \"Arrow\", \"quantity\": 1, \"notes\": \"Silver\"}").andExpect(status().isOk());
        loot(alice).andExpect(jsonPath("$.stash.items[*].quantity", contains(25, 1)));

        move(alice, arrows, STASH, carried(thorin), 10).andExpect(status().isOk());
        move(alice, arrows, STASH, carried(thorin), 5).andExpect(status().isOk())
                .andExpect(jsonPath("$.stash.items[0].quantity").value(10))
                .andExpect(jsonPath("$.characters[2].items", hasSize(1)))
                .andExpect(jsonPath("$.characters[2].items[0].quantity").value(15));
        move(alice, arrows, STASH, carried(thorin), 11).andExpect(status().isConflict());
        move(alice, arrows, STASH, STASH, 1).andExpect(status().isBadRequest());
        // From a page that still shows it elsewhere.
        send(gm, post(url("/items/" + arrows + "/change")), change(carried(lyra), -1)).andExpect(status().isConflict());

        send(alice, post(url("/items/" + arrows + "/change")), change(STASH, 2)).andExpect(status().isOk());
        send(alice, post(url("/items/" + arrows + "/change")), change(STASH, -13)).andExpect(status().isConflict());
        send(alice, post(url("/items/" + arrows + "/change")), change(STASH, -12)).andExpect(status().isOk());
        send(alice, post(url("/items/" + arrows + "/change")), change(STASH, -1)).andExpect(status().isNotFound());
    }

    @Test
    void badRequests_areRefused() throws Exception {
        String gold = currency("Gold");
        String rope = add(gm, STASH, "Rope", 1);
        send(gm, post(url("/items")), item(STASH, " ", 1)).andExpect(status().isBadRequest());
        send(gm, post(url("/items")), item(STASH, "X", 0)).andExpect(status().isBadRequest());
        send(gm, post(url("/items")), "{\"name\": \"X\", \"quantity\": 1}").andExpect(status().isBadRequest());
        send(gm, post(url("/items/" + rope + "/change")), change(STASH, 0)).andExpect(status().isBadRequest());
        move(gm, rope, STASH, carried(thorin), -1).andExpect(status().isBadRequest());
        money(gm, STASH, gold, 0).andExpect(status().isBadRequest());
        money(gm, STASH, gold, 2_000_000_000L).andExpect(status().isBadRequest());
        money(gm, STASH, UNKNOWN, 1).andExpect(status().isNotFound());
        money(alice, carried(elsewhere), gold, 1).andExpect(status().isNotFound()); // hers, but in another campaign
        String hoard = treasure("Hoard");
        money(gm, "{\"characterId\": \"" + thorin + "\", \"treasureId\": \"" + hoard + "\"}", gold, 1).andExpect(status().isBadRequest());
    }

    // --- splitting ---

    @Test
    void aSplit_givesEveryoneTheSame_andTheRestStaysInTheStash() throws Exception {
        String gold = currency("Gold");
        String silver = currency("Silver");
        String gems = currency("Gems");
        money(gm, STASH, gold, 100);
        money(gm, STASH, silver, 7);
        money(gm, STASH, gems, 1);

        send(dm, post(url("/split")), split(List.of(thorin, lyra, spare), gold, 100, silver, 6, gems, 1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.characters[0].money[*].amount", contains(33, 2)))
                .andExpect(jsonPath("$.characters[1].money[*].amount", contains(33, 2)))
                .andExpect(jsonPath("$.characters[2].money[*].amount", contains(33, 2)))
                .andExpect(jsonPath("$.stash.money[*].amount", contains(1, 1, 1)))
                .andExpect(jsonPath("$.log[0].text").value(
                        "dm split the money: 33 Gold, 2 Silver each for Thorin, Lyra, Spare. Left in the stash: 1 Gold, 1 Gems."));
        assertEquals(100, total("Gold"));
        assertEquals(7, total("Silver"));
    }

    @Test
    void aSplitThatCannotBe_changesNothing() throws Exception {
        String gold = currency("Gold");
        money(gm, STASH, gold, 10);
        send(alice, post(url("/split")), split(List.of(thorin, lyra), gold, 11)).andExpect(status().isConflict());
        send(alice, post(url("/split")), split(List.of(thorin, lyra), gold, 1)).andExpect(status().isBadRequest());
        send(alice, post(url("/split")), split(List.of(thorin, thorin), gold, 10)).andExpect(status().isBadRequest());
        send(alice, post(url("/split")), split(List.of(thorin, lyra), gold, 4, gold, 4)).andExpect(status().isBadRequest());
        send(alice, post(url("/split")), split(List.of(thorin, spare), gold, 10)).andExpect(status().isForbidden());
        send(alice, post(url("/split")), split(List.of(), gold, 10)).andExpect(status().isBadRequest());
        send(alice, post(url("/split")), "{\"money\": [null], \"between\": [null]}").andExpect(status().isBadRequest());
    }

    // --- characters and members ---

    @Test
    void aDeletedCharactersThings_goBackToTheStash() throws Exception {
        String gold = currency("Gold");
        money(gm, STASH, gold, 10);
        money(gm, carried(thorin), gold, 5);
        add(gm, STASH, "Rope", 1);
        add(gm, carried(thorin), "Rope", 2);
        add(gm, carried(thorin), "Axe", 1);
        events.clear();

        send(gm, delete("/api/v1/campaigns/" + campaign.getPublicId() + "/characters/" + thorin), "").andExpect(status().isNoContent());
        em.flush();

        assertTrue(events.stream(LiveDelivery.class).anyMatch(sent -> sent.event().type() == Type.LOOT_CHANGED && sent.toTable()));
        loot(bob).andExpect(jsonPath("$.characters[*].name", contains("Lyra", "Spare")))
                .andExpect(jsonPath("$.stash.money[0].amount").value(15))
                .andExpect(jsonPath("$.stash.items[*].name", contains("Axe", "Rope")))
                .andExpect(jsonPath("$.stash.items[1].quantity").value(3))
                .andExpect(jsonPath("$.log[0].text").value("Thorin is gone. Back in the stash: 5 Gold, Axe, 2 × Rope."));
    }

    @Test
    void aReleasedOrLeftCharacter_keepsWhatItCarries_andItsOldPlayerCannotReachIt() throws Exception {
        String axe = add(alice, carried(thorin), "Axe", 1);
        send(alice, delete("/api/v1/campaigns/" + campaign.getPublicId() + "/members/" + alice.getUsername()), "")
                .andExpect(status().is2xxSuccessful());

        loot(gm).andExpect(jsonPath("$.characters[2].items[0].name").value("Axe"));
        send(alice, post(url("/items/" + axe + "/change")), change(carried(thorin), -1)).andExpect(status().isNotFound());

        send(gm, put("/api/v1/campaigns/" + campaign.getPublicId() + "/characters/" + thorin + "/owner"),
                "{\"username\": \"" + bob.getUsername() + "\"}").andExpect(status().isOk());
        move(bob, axe, carried(thorin), STASH, 1).andExpect(status().isOk());
    }

    @Test
    void deletingTheCampaign_deletesItsLoot() throws Exception {
        String gold = currency("Gold");
        money(gm, carried(thorin), gold, 5);
        add(gm, carried(thorin), "Axe", 1);
        add(gm, prepared(treasure("Hoard")), "Crown", 1);
        send(gm, delete("/api/v1/campaigns/" + campaign.getPublicId()), "").andExpect(status().is2xxSuccessful());
        for (String table : List.of("party_loot", "loot_item", "loot_money", "loot_currency", "loot_treasure", "loot_log")) {
            assertEquals(0, rows(table), table);
        }
    }

    @Test
    void theLogKeepsTheNewestHundred() throws Exception {
        for (int i = 1; i <= 103; i++) {
            add(gm, STASH, "Thing " + i, 1);
        }
        List<String> lines = log(alice);
        assertEquals(100, lines.size());
        assertEquals("gm added Thing 103 to the stash.", lines.getFirst());
        assertEquals(100, rows("loot_log"));
    }

    @Test
    void theItemLimit_doesNotCountWhatIsPrepared() throws Exception {
        String hoard = treasure("Hoard");
        String crown = add(gm, prepared(hoard), "Crown", 1);
        jdbc.update("""
                insert into loot_item (public_id, campaign_id, name, quantity)
                select 'L' || lpad(n::text, 11, '0'), ?, 'Thing ' || n, 1 from generate_series(1, 499) n
                """, campaign.getId());
        add(alice, STASH, "The last one", 1);
        send(alice, post(url("/items")), item(STASH, "One too many", 1)).andExpect(status().isConflict());
        move(gm, crown, prepared(hoard), STASH, 1).andExpect(status().isConflict());
        add(gm, prepared(hoard), "Sceptre", 1);
    }

    // --- helpers ---

    private void assertOnlyGmsHeard() {
        List<LiveDelivery> sent = events.stream(LiveDelivery.class).toList();
        assertFalse(sent.isEmpty());
        for (LiveDelivery delivery : sent) {
            assertFalse(delivery.toTable());
            assertEquals(Set.of(gm.getUsername(), dm.getUsername()), delivery.usernames());
        }
    }

    private void assertSameAnswer(MockHttpServletRequestBuilder real, MockHttpServletRequestBuilder unknown, String body, int status) throws Exception {
        String first = send(alice, real, body).andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
        String second = send(alice, unknown, body).andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
        assertEquals(message(second), message(first));
    }

    private static String message(String answer) {
        return JsonPath.read(answer, "$.message");
    }

    private String currency(String name) throws Exception {
        return last(send(gm, post(url("/currencies")), name(name)).andExpect(status().isOk()), "$.currencies[*].id");
    }

    private String treasure(String name) throws Exception {
        return last(send(gm, post(url("/treasures")), name(name)).andExpect(status().isOk()), "$.treasures[*].id");
    }

    /** Adds it and returns its id. */
    private String add(User user, String holder, String name, long quantity) throws Exception {
        send(user, post(url("/items")), item(holder, name, quantity)).andExpect(status().isOk());
        return find(gm, name.strip());
    }

    private String find(User user, String name) throws Exception {
        return last(loot(user), "$..items[?(@.name == '" + name + "')].id");
    }

    private ResultActions move(User user, String item, String from, String to, long quantity) throws Exception {
        return send(user, post(url("/items/" + item + "/move")), move(from, to, quantity));
    }

    private ResultActions money(User user, String holder, String currency, long change) throws Exception {
        return send(user, post(url("/money/change")),
                "{\"holder\": " + holder + ", \"currencyId\": \"" + currency + "\", \"change\": " + change + "}");
    }

    private ResultActions loot(User user) throws Exception {
        return send(user, get(url("")), "").andExpect(status().isOk());
    }

    private List<String> log(User user) throws Exception {
        return JsonPath.read(loot(user).andReturn().getResponse().getContentAsString(), "$.log[*].text");
    }

    private static String id(ResultActions answer, String path) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(), path);
    }

    private static String last(ResultActions answer, String path) throws Exception {
        List<String> found = JsonPath.read(answer.andReturn().getResponse().getContentAsString(), path);
        return found.getLast();
    }

    private static String name(String name) {
        return "{\"name\": \"" + name + "\"}";
    }

    private static String carried(String character) {
        return "{\"characterId\": \"" + character + "\"}";
    }

    private static String prepared(String treasure) {
        return "{\"treasureId\": \"" + treasure + "\"}";
    }

    private static String item(String holder, String name, long quantity) {
        return "{\"holder\": " + holder + ", \"name\": \"" + name + "\", \"quantity\": " + quantity + "}";
    }

    private static String change(String holder, long change) {
        return "{\"holder\": " + holder + ", \"change\": " + change + "}";
    }

    private static String move(String from, String to, long quantity) {
        return "{\"from\": " + from + ", \"to\": " + to + ", \"quantity\": " + quantity + "}";
    }

    private static String moveMoney(String from, String to, String currency, long amount) {
        return "{\"from\": " + from + ", \"to\": " + to + ", \"currencyId\": \"" + currency + "\", \"amount\": " + amount + "}";
    }

    /** {@code money}: a currency and an amount, and so on. */
    private static String split(List<String> characters, Object... money) {
        StringBuilder amounts = new StringBuilder();
        for (int i = 0; i < money.length; i += 2) {
            amounts.append(i == 0 ? "" : ", ").append("{\"currencyId\": \"").append(money[i]).append("\", \"amount\": ").append(money[i + 1]).append("}");
        }
        return "{\"money\": [" + amounts + "], \"between\": ["
                + characters.stream().map(LootApiTest::carried).collect(Collectors.joining(", ")) + "]}";
    }

    private long quantity(String item) {
        return jdbc.queryForObject("select quantity from loot_item where public_id = ?", Long.class, item);
    }

    private long total(String currency) {
        return jdbc.queryForObject(
                "select sum(amount) from loot_money m join loot_currency c on c.id = m.currency_id where c.name = ?", Long.class, currency);
    }

    private long rows(String table) {
        em.flush();
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private String url(String path) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/loot" + path;
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getUsername());
    }

    /** Each request starts without what an earlier one loaded, as in the running app. */
    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.header("Authorization", bearer(user)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Campaign campaign(String name, User owner) {
        Campaign created = new Campaign();
        created.setName(name);
        created.setOwner(owner);
        em.persist(created);
        member(created, owner, CampaignRole.OWNER);
        return created;
    }

    private void member(Campaign where, User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(where.getId(), user.getId()));
        member.setCampaign(em.getReference(Campaign.class, where.getId()));
        member.setUser(em.getReference(User.class, user.getId()));
        member.setRole(role);
        em.persist(member);
        em.flush();
    }

    private String character(Campaign where, String name, User player) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(where);
        character.setCreatedBy(where.getOwner());
        character.changeOwner(player);
        character.setSheetTemplate(sheetTemplates.basic());
        character.setName(name);
        em.persist(character);
        em.flush();
        return character.getPublicId();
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
}
