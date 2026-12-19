package com.seanfulton.MythKeeper.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.character.sheet.dto.SheetPlayRequest;
import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetPlayService;
import com.seanfulton.MythKeeper.campaign.service.CampaignMemberService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * The parts of claiming that depend on the database: row locks between simultaneous requests, and
 * the JPQL queries. Uses committed data (two connections must see it), removed after each test.
 */
@SpringBootTest
class CharacterClaimDatabaseTest {

    @Autowired private PlayerCharacterService service;
    @Autowired private PlayerCharacterRepository repository;
    @Autowired private CampaignMemberService memberService;
    @Autowired private EntityManager em;

    @Autowired
    private SheetTemplateService sheetTemplates;
    @Autowired private SheetPlayService playService;
    @Autowired private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private User gm;
    private User ana;
    private User ben;
    private Campaign campaign;
    private Long thorin;
    private Long lyra;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            gm = user("gm");
            ana = user("ana");
            ben = user("ben");
            campaign = TestData.campaign(null, gm);
            em.persist(campaign);
            member(gm, CampaignRole.OWNER);
            member(ana, CampaignRole.PLAYER);
            member(ben, CampaignRole.PLAYER);
            thorin = character("Thorin");
            lyra = character("Lyra");
        });
    }

    @AfterEach
    void cleanUp() {
        tx.executeWithoutResult(status -> {
            em.createNativeQuery("delete from campaign where id = :id").setParameter("id", campaign.getId()).executeUpdate();
            em.createNativeQuery("delete from app_user where id in (:ids)")
                    .setParameter("ids", List.of(gm.getId(), ana.getId(), ben.getId())).executeUpdate();
        });
    }

    @Test
    void twoPlayersClaimingTheSameCharacter_exactlyOneGetsIt() throws Exception {
        List<String> results = atOnce(() -> claim(thorin, ana), () -> claim(thorin, ben));

        assertEquals(1, results.stream().filter("ok"::equals).count(), results.toString());
        assertTrue(results.stream().anyMatch(result -> result.contains("already claimed by")), results.toString());
    }

    @Test
    void onePlayerClaimingTwoCharactersAtOnce_cantPassTheLimit() throws Exception {
        List<String> results = atOnce(() -> claim(thorin, ana), () -> claim(lyra, ana));

        assertEquals(1, results.stream().filter("ok"::equals).count(), results.toString());
        assertEquals(1, repository.countTakenBy(campaign, ana));
    }

    @Test
    void leavingTheCampaign_releasesTheCharacter() {
        assertEquals("ok", claim(thorin, ana));

        memberService.removeMember(campaign.getId(), ana.getUsername(), ana);

        tx.executeWithoutResult(status -> assertNull(repository.findById(thorin).orElseThrow().getOwner()));
    }

    @Test
    void campaignsToPickIn_onlyWhileAPlayerHasNoneAndOneIsFree() {
        assertEquals(1, repository.findCampaignsToPickIn(ana).size());
        assertEquals(0, repository.findCampaignsToPickIn(gm).size());

        claim(thorin, ana);
        assertEquals(0, repository.findCampaignsToPickIn(ana).size());

        service.reserve(lyra, ana.getUsername(), campaign, gm, CampaignRole.OWNER);
        assertEquals(0, repository.findCampaignsToPickIn(ben).size()); // the only free one isn't for ben
    }

    /** Not a claim, but the same kind of test: nobody's hit may be lost. */
    @Test
    void twoHitsAtOnce_bothCount() throws Exception {
        tx.executeWithoutResult(status -> {
            PlayerCharacter character = repository.findById(thorin).orElseThrow();
            character.setSheetTemplate(sheetTemplates.choices().stream()
                    .filter(template -> template.getTemplateKey().equals("fifth-edition")).findFirst().orElseThrow());
            character.setSheetValues("{\"hp\": {\"current\": 100, \"max\": 100}}");
        });
        for (int i = 0; i < 10; i++) {
            assertEquals(List.of("ok", "ok"), atOnce(() -> hit(thorin, 2), () -> hit(thorin, 3)));
        }
        tx.executeWithoutResult(status -> assertEquals(Map.of("current", 50L, "max", 100L),
                sheetTemplates.values(repository.findById(thorin).orElseThrow()).get("hp")));
    }

    private String hit(Long characterId, double damage) {
        SheetTemplate template = sheetTemplates.choices().stream()
                .filter(choice -> choice.getTemplateKey().equals("fifth-edition")).findFirst().orElseThrow();
        playService.play(characterId, new SheetPlayRequest(template.getPublicId(), template.getVersion(), "hp",
                SheetPlayRequest.Action.CHANGE, null, null, -damage, null, null), new CampaignAccess(campaign, CampaignRole.OWNER), gm);
        return "ok";
    }

    private String claim(Long characterId, User user) {
        try {
            service.claim(characterId, campaign, user, CampaignRole.PLAYER);
            return "ok";
        } catch (ConflictException exception) {
            return exception.getMessage();
        }
    }

    private static List<String> atOnce(Callable<String> first, Callable<String> second) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<String>> futures = new ArrayList<>();
            for (Callable<String> task : List.of(first, second)) {
                futures.add(pool.submit(() -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return task.call();
                }));
            }
            return List.of(futures.get(0).get(20, TimeUnit.SECONDS), futures.get(1).get(20, TimeUnit.SECONDS));
        }
    }

    private User user(String name) {
        User user = new User();
        user.setUsername("claim_test_" + name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        em.persist(user);
        return user;
    }

    private void member(User user, CampaignRole role) {
        CampaignMember member = TestData.member(campaign, user, role);
        member.setId(new CampaignMemberId(campaign.getId(), user.getId()));
        em.persist(member);
    }

    private Long character(String name) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setCreatedBy(gm);
        character.setSheetTemplate(sheetTemplates.basic());
        character.setName(name);
        em.persist(character);
        return character.getId();
    }
}
