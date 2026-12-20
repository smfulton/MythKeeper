package com.seanfulton.MythKeeper.campaign.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.service.PlayerCharacterService;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.loot.dto.*;
import com.seanfulton.MythKeeper.campaign.loot.service.LootService;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * Several people changing the loot at the same moment: nothing may be doubled or lost. Uses committed
 * data (two connections must see it), removed after each test.
 */
@SpringBootTest
class LootDatabaseTest {

    private static final int ROUNDS = 8;

    @Autowired private LootService service;
    @Autowired private PlayerCharacterService characterService;
    @Autowired private SheetTemplateService sheetTemplates;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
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
            campaign = new Campaign();
            campaign.setName("Loot race");
            campaign.setOwner(gm);
            em.persist(campaign);
            member(gm, CampaignRole.OWNER);
            member(ana, CampaignRole.PLAYER);
            member(ben, CampaignRole.PLAYER);
            thorin = character("Thorin", ana);
            lyra = character("Lyra", ben);
        });
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from campaign where id = ?", campaign.getId());
        jdbc.update("delete from app_user where id in (?, ?, ?)", gm.getId(), ana.getId(), ben.getId());
    }

    @Test
    void theFirstChangesOfACampaign_atOnce() throws Exception {
        assertEquals(List.of("ok", "ok"), atOnce(() -> add("Rope", 1, ana), () -> add("Rope", 1, ben)));
        assertEquals(2, quantity("Rope"));
        assertEquals(1, jdbc.queryForObject("select count(*) from loot_item where campaign_id = ?", Long.class, campaign.getId()));
    }

    @Test
    void twoPlayersTakingTheSameItem_exactlyOneGetsIt() throws Exception {
        for (int i = 0; i < ROUNDS; i++) {
            String name = "Sword " + i;
            add(name, 1, gm);
            Long sword = itemId(name);
            assertEquals(1, count(atOnce(() -> take(sword, 1, ana, thorin), () -> take(sword, 1, ben, lyra))));
            assertEquals(1, quantity(name));
        }
    }

    @Test
    void takingPartOfAStackAtOnce_neverMakesMoreOfIt() throws Exception {
        for (int i = 0; i < ROUNDS; i++) {
            String name = "Arrow " + i;
            add(name, 10, gm);
            Long arrows = itemId(name);
            assertEquals(1, count(atOnce(() -> take(arrows, 7, ana, thorin), () -> take(arrows, 7, ben, lyra))));
            assertEquals(10, quantity(name));
        }
    }

    @Test
    void theSameCoins_areSpentOnce() throws Exception {
        Long gold = currency();
        for (int i = 0; i < ROUNDS; i++) {
            pay(gold, 10, gm);
            assertEquals(1, count(atOnce(() -> pay(gold, -10, ana), () -> pay(gold, -10, ben))));
            assertEquals(0, total());
        }
    }

    @Test
    void splittingTwice_andSpendingMeanwhile_addsUp() throws Exception {
        Long gold = currency();
        long expected = 0;
        for (int i = 0; i < ROUNDS; i++) {
            long before = stash();
            pay(gold, 101, gm);
            expected += 101;
            long all = before + 101;
            assertEquals(1, count(atOnce(() -> split(gold, all, ana), () -> split(gold, all, ben))));
            assertEquals(expected, total());
            assertEquals(all % 2, stash());

            pay(gold, 50, gm);
            expected += 50;
            long now = stash();
            List<String> results = atOnce(() -> split(gold, now, gm), () -> pay(gold, -5, ben));
            expected -= "ok".equals(results.get(1)) ? 5 : 0;
            assertEquals(expected, total());
        }
    }

    @Test
    void givingToACharacterThatIsBeingDeleted_losesNothing() throws Exception {
        for (int i = 0; i < ROUNDS; i++) {
            String name = "Gem " + i;
            add(name, 1, gm);
            Long gem = itemId(name);
            Long[] doomed = new Long[1];
            tx.executeWithoutResult(status -> doomed[0] = character("Doomed", ana));
            List<String> results = atOnce(() -> take(gem, 1, gm, doomed[0]), () -> {
                characterService.deleteCharacter(doomed[0], campaign, gm, CampaignRole.OWNER);
                return "ok";
            });
            assertEquals("ok", results.get(1), results.toString());
            // Given first and come back, or the character was already gone: either way it is in the stash.
            assertEquals(1, quantity(name));
            assertEquals(0, jdbc.queryForObject(
                    "select count(*) from loot_item where name = ? and character_id is not null", Long.class, name));
        }
    }

    // --- what they do ---

    private interface Action {
        void run();
    }

    private static String outcome(Action action) {
        try {
            action.run();
            return "ok";
        } catch (ConflictException | NotFoundException exception) {
            return exception.getMessage();
        }
    }

    private String add(String name, long quantity, User user) {
        return outcome(() -> service.addItem(new AddLootItemRequest(LootHolder.STASH, name, quantity, null, null), access(user), user));
    }

    private String take(Long item, long quantity, User user, Long character) {
        return outcome(() -> service.moveItem(item,
                new MoveLootItemRequest(LootHolder.STASH, new LootHolder(character, null), quantity), access(user), user));
    }

    private String pay(Long currency, long change, User user) {
        return outcome(() -> service.changeMoney(new ChangeLootMoneyRequest(LootHolder.STASH, currency, change), access(user), user));
    }

    private String split(Long currency, long amount, User user) {
        return outcome(() -> service.split(new SplitLootRequest(List.of(new SplitLootRequest.Amount(currency, amount)),
                List.of(new SplitLootRequest.Share(thorin), new SplitLootRequest.Share(lyra))), access(user), user));
    }

    private Long currency() {
        service.addCurrency(new LootNameRequest("Gold"), access(gm), gm);
        return jdbc.queryForObject("select id from loot_currency where campaign_id = ?", Long.class, campaign.getId());
    }

    private CampaignAccess access(User user) {
        return new CampaignAccess(campaign, user == gm ? CampaignRole.OWNER : CampaignRole.PLAYER);
    }

    private static long count(List<String> results) {
        return results.stream().filter("ok"::equals).count();
    }

    private static List<String> atOnce(java.util.concurrent.Callable<String> first, java.util.concurrent.Callable<String> second) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<String>> futures = new ArrayList<>();
            for (var task : List.of(first, second)) {
                futures.add(pool.submit(() -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return task.call();
                }));
            }
            return List.of(futures.get(0).get(20, TimeUnit.SECONDS), futures.get(1).get(20, TimeUnit.SECONDS));
        }
    }

    // --- what there is ---

    private Long itemId(String name) {
        return jdbc.queryForObject("select id from loot_item where campaign_id = ? and name = ?", Long.class, campaign.getId(), name);
    }

    private long quantity(String name) {
        return jdbc.queryForObject("select coalesce(sum(quantity), 0) from loot_item where campaign_id = ? and name = ?",
                Long.class, campaign.getId(), name);
    }

    private long total() {
        return jdbc.queryForObject("select coalesce(sum(amount), 0) from loot_money where campaign_id = ?", Long.class, campaign.getId());
    }

    private long stash() {
        return jdbc.queryForObject("select coalesce(sum(amount), 0) from loot_money where campaign_id = ? and character_id is null",
                Long.class, campaign.getId());
    }

    private User user(String name) {
        User user = new User();
        user.setUsername("loot_test_" + name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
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

    private Long character(String name, User player) {
        PlayerCharacter character = new PlayerCharacter();
        character.setCampaign(campaign);
        character.setCreatedBy(gm);
        character.changeOwner(player);
        character.setSheetTemplate(sheetTemplates.basic());
        character.setName(name);
        em.persist(character);
        return character.getId();
    }
}
