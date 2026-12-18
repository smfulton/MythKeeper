package com.seanfulton.MythKeeper.campaign.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.location.entity.LocationType;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.search.dto.SearchResultKind;
import com.seanfulton.MythKeeper.campaign.search.repository.CampaignSearchRepository;
import com.seanfulton.MythKeeper.campaign.search.repository.CampaignSearchRepository.Hit;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * Runs the real search SQL against PostgreSQL (the same database the context-load test uses).
 * Each test's data is rolled back.
 */
@SpringBootTest
@Transactional
class CampaignSearchRepositoryTest {

    @Autowired
    private CampaignSearchRepository repository;

    @Autowired
    private EntityManager em;

    @Autowired
    private SheetTemplateService sheetTemplates;

    private Campaign campaign;

    private Campaign otherCampaign;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setUsername("search_test_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName("Searcher");
        em.persist(user);

        campaign = campaign("Lost Mines", user);
        otherCampaign = campaign("Elsewhere", user);

        GameSession session = new GameSession();
        session.setCampaign(campaign);
        session.setSessionNumber(1);
        session.setTitle("A Goblin Ambush");
        session.setSummary("The party fought goblins on the Triboar Trail.");
        session.setGmNotes("Klarg leads the cave.");
        em.persist(session);

        npc(campaign, "Glasstaff", "Leader of the Redbrands", Visibility.GM_ONLY);
        npc(campaign, "Toblen Stonehill", "Runs the inn. Knows about the redbrands.", Visibility.PUBLIC);
        npc(otherCampaign, "Redbrand Elsewhere", "Not in this campaign.", Visibility.PUBLIC);

        Location manor = new Location();
        manor.setCampaign(campaign);
        manor.setName("Tresendar Manor");
        manor.setType(LocationType.BUILDING);
        manor.setDescription("Ruined manor on the hill.");
        manor.setGmNotes("Hideout under the cellars.");
        manor.setVisibility(Visibility.PUBLIC);
        em.persist(manor);

        Quest quest = new Quest();
        quest.setCampaign(campaign);
        quest.setTitle("Find Gundren");
        quest.setReward("50% off_100 gold");
        quest.setVisibility(Visibility.PUBLIC);
        em.persist(quest);

        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setOwner(user);
        character.setSheetTemplate(sheetTemplates.basic());
        character.setName("Thorin");
        character.setRace("Dwarf");
        character.setClassName("Fighter");
        character.setLevel(3);
        em.persist(character);

        em.flush();
    }

    @Test
    void stemming_pluralFindsSingular_andGmNotesOnlyForGm() {
        assertEquals(List.of("Session 1: A Goblin Ambush"), titles(search("goblins", false)));

        assertTrue(search("klarg", false).isEmpty(), "players must not search GM notes");
        assertEquals(List.of("Session 1: A Goblin Ambush"), titles(search("klarg", true)));
    }

    @Test
    void partialWord_matches_andTitleMatchesRankFirst() {
        // "redbrand" is only part of the word "Redbrands" in both descriptions.
        assertEquals(List.of("Glasstaff", "Toblen Stonehill"), titles(search("redbrand", true)).stream().sorted().toList(),
                "other campaign's NPC must not appear");

        // A title match ranks above a description match.
        assertEquals("Toblen Stonehill", search("stonehill", true).get(0).title());
        assertEquals(List.of("Glasstaff"), titles(search("glass", true)));

        // An exact title beats a title that only starts with or contains the words.
        npc(campaign, "Manor Guard", "Watches the gate.", Visibility.PUBLIC);
        npc(campaign, "Old Manor", "A ghost.", Visibility.PUBLIC);
        em.flush();
        List<String> manor = titles(search("manor", true));
        assertEquals("Manor Guard", manor.get(0), "a title starting with the query comes first");
        assertEquals(List.of("Old Manor", "Tresendar Manor"), manor.subList(1, 3).stream().sorted().toList());
        assertEquals("Old Manor", search("old manor", true).get(0).title());
    }

    @Test
    void gmOnlyRows_areHiddenFromPlayers() {
        assertTrue(search("glasstaff", false).isEmpty());
        assertEquals(List.of("Toblen Stonehill"), titles(search("redbrands", false)));
    }

    @Test
    void everyWordMustMatch() {
        assertEquals(List.of("Tresendar Manor"), titles(search("ruined manor", false)));
        assertTrue(search("ruined goblin", false).isEmpty());
        assertTrue(search("hideout", false).isEmpty(), "GM notes of a public place stay hidden");
        assertEquals(List.of("Tresendar Manor"), titles(search("hideout", true)));
    }

    @Test
    void likeWildcards_areLiteral_andCharactersAreSearchable() {
        assertEquals(List.of("Find Gundren"), titles(search("off_100", false)));
        assertTrue(search("gol%", false).isEmpty(), "% must not act as a wildcard (would match \"gold\")");
        assertTrue(search("thor_n", false).isEmpty(), "_ must not act as a wildcard (would match \"Thorin\")");

        Hit thorin = search("dwarf", false).get(0);
        assertEquals(SearchResultKind.CHARACTER, thorin.kind());
        assertEquals("Level 3 Dwarf Fighter", thorin.detail());
    }

    @Test
    void stopWordsOnly_stillWorkByPlainText() {
        assertFalse(search("the", false).isEmpty());
    }

    private List<Hit> search(String query, boolean gm) {
        return repository.search(campaign.getId(), query, List.of(query.split(" ")), gm, 30);
    }

    private static List<String> titles(List<Hit> hits) {
        return hits.stream().map(Hit::title).toList();
    }

    private Campaign campaign(String name, User owner) {
        Campaign campaign = new Campaign();
        campaign.setName(name);
        campaign.setOwner(owner);
        em.persist(campaign);
        return campaign;
    }

    private void npc(Campaign campaign, String name, String description, Visibility visibility) {
        Npc npc = new Npc();
        npc.setCampaign(campaign);
        npc.setName(name);
        npc.setDescription(description);
        npc.setVisibility(visibility);
        em.persist(npc);
    }
}
