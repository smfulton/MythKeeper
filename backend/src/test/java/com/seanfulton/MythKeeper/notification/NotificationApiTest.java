package com.seanfulton.MythKeeper.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.common.mail.Mailer;
import com.seanfulton.MythKeeper.notification.service.NotificationJobs;
import com.seanfulton.MythKeeper.notification.service.NotificationQueue;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Who hears of what, over HTTP and against PostgreSQL. Notifications are made after the commit, so this uses
 * committed data and removes it afterwards. The minute's job is called by hand, with a clock that can be set.
 */
@SpringBootTest(properties = {"app.notifications.interval=PT10H", "app.frontend-url=https://table.example/"})
@AutoConfigureMockMvc
class NotificationApiTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.HOURS);
    private static final Instant NEXT_WEEK = NOW.plus(Duration.ofDays(7));

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;
    @Autowired private JsonMapper json;
    @Autowired private SheetTemplateRepository templates;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private NotificationQueue queue;
    @Autowired private NotificationJobs jobs;
    @Autowired private SettableClock clock;
    @MockitoBean private Mailer mailer;
    @MockitoSpyBean private SimpMessagingTemplate messaging;

    private TransactionTemplate tx;
    private final List<Long> userIds = new ArrayList<>();
    private User gm;
    private User dm;
    private User alice;
    private User bob;
    private Campaign campaign;

    static class SettableClock extends Clock {

        private volatile Instant now = NOW;

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @TestConfiguration
    static class ClockConfig {

        @Bean
        @Primary
        SettableClock settableClock() {
            return new SettableClock();
        }
    }

    @BeforeEach
    void setUp() {
        clock.now = NOW;
        when(mailer.isEnabled()).thenReturn(true);
        tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            gm = user("Greta");
            dm = user("Dora");
            alice = user("Alice");
            bob = user("Bob");
            campaign = new Campaign();
            campaign.setName("The Hollow King");
            campaign.setOwner(gm);
            em.persist(campaign);
            member(gm, CampaignRole.OWNER);
            member(dm, CampaignRole.DM);
            member(alice, CampaignRole.PLAYER);
            member(bob, CampaignRole.PLAYER);
        });
    }

    @AfterEach
    void cleanUp() {
        queue.await();
        jdbc.update("delete from campaign where id = ?", campaign.getId());
        userIds.forEach(id -> jdbc.update("delete from app_user where id = ?", id));
    }

    // --- the schedule ---

    @Test
    void aPlannedSession_reachesEveryoneButWhoPlannedIt() throws Exception {
        plan(gm, NEXT_WEEK);

        for (User member : List.of(dm, alice, bob)) {
            assertEquals(List.of("SESSION_PLANNED"), kinds(member));
        }
        assertEquals(List.of(), kinds(gm));
        list(alice)
                .andExpect(jsonPath("$.unread").value(1))
                .andExpect(jsonPath("$.notifications[0].title").value("Game night"))
                .andExpect(jsonPath("$.notifications[0].startsAt").value(NEXT_WEEK.toString()))
                .andExpect(jsonPath("$.notifications[0].campaignName").value("The Hollow King"))
                .andExpect(jsonPath("$.notifications[0].read").value(false));
        assertSignals(alice, 1);
        assertSignals(gm, 0);
    }

    @Test
    void movingAndCancelling_replaceWhatWasSaidBefore_otherChangesSayNothing() throws Exception {
        String id = plan(gm, NEXT_WEEK);
        Instant later = NEXT_WEEK.plus(Duration.ofDays(1));

        send(gm, put(schedule() + "/sessions/" + id), session("The gate", NEXT_WEEK)).andExpect(status().isOk());
        list(alice).andExpect(jsonPath("$.notifications[0].kind").value("SESSION_PLANNED"))
                .andExpect(jsonPath("$.notifications[0].title").value("The gate"));

        send(gm, put(schedule() + "/sessions/" + id), session("The gate", later)).andExpect(status().isOk());
        assertEquals(List.of("SESSION_MOVED"), kinds(alice));
        list(alice).andExpect(jsonPath("$.notifications[0].startsAt").value(later.toString()));

        send(gm, delete(schedule() + "/sessions/" + id), "").andExpect(status().isNoContent());
        assertEquals(List.of("SESSION_CANCELLED"), kinds(alice));
        list(alice).andExpect(jsonPath("$.notifications[0].title").value("The gate"))
                .andExpect(jsonPath("$.notifications[0].startsAt").value(later.toString()));
    }

    @Test
    void aPoll_isAnnounced_andGoesWhenADateIsPicked() throws Exception {
        Map<String, Object> poll = read(send(dm, post(schedule() + "/polls"), "{'title': 'When?', 'durationMinutes': 240, 'dates': ['"
                + NEXT_WEEK + "', '" + NEXT_WEEK.plus(Duration.ofDays(1)) + "']}").andExpect(status().isCreated()));
        assertEquals(List.of("POLL_OPENED"), kinds(alice));
        assertEquals(List.of("POLL_OPENED"), kinds(gm));

        Object option = ((Map<?, ?>) ((List<?>) poll.get("options")).getFirst()).get("id");
        send(dm, post(schedule() + "/polls/" + poll.get("id") + "/options/" + option + "/pick"), "").andExpect(status().isCreated());
        assertEquals(List.of("SESSION_PLANNED"), kinds(alice));
        assertEquals(List.of(), kinds(dm));
    }

    // --- reminders ---

    @Test
    void theReminder_comesOnceADayBefore_alsoForWhoPlannedIt_butNotForWhoCantCome() throws Exception {
        String id = plan(gm, NEXT_WEEK);
        send(bob, put(schedule() + "/sessions/" + id + "/answer"), "{'answer': 'NO', 'startsAt': '" + NEXT_WEEK + "'}").andExpect(status().isOk());

        clock.now = NEXT_WEEK.minus(Duration.ofHours(24)).minusSeconds(1);
        jobs.everyMinute();
        assertEquals(List.of(), kinds(gm));

        clock.now = NEXT_WEEK.minus(Duration.ofHours(24));
        jobs.everyMinute();
        clock.now = clock.now.plusSeconds(60);
        jobs.everyMinute(); // also what happens after a restart: the mark is in the database
        assertEquals(List.of("SESSION_REMINDER"), kinds(gm));
        assertEquals(List.of("SESSION_REMINDER", "SESSION_PLANNED"), kinds(alice));
        assertEquals(List.of("SESSION_PLANNED"), kinds(bob));
    }

    @Test
    void aMovedSession_isRemindedOfForItsNewDate_aCancelledOneNever() throws Exception {
        String id = plan(gm, NEXT_WEEK);
        clock.now = NEXT_WEEK.minus(Duration.ofHours(20));
        jobs.everyMinute();
        assertEquals(List.of("SESSION_REMINDER"), kinds(gm));

        Instant later = NEXT_WEEK.plus(Duration.ofDays(7));
        send(gm, put(schedule() + "/sessions/" + id), session("Game night", later)).andExpect(status().isOk());
        assertEquals(List.of(), kinds(gm)); // the old reminder named a date that no longer holds
        jobs.everyMinute();
        assertEquals(List.of(), kinds(gm));

        clock.now = later.minus(Duration.ofHours(24));
        jobs.everyMinute();
        assertEquals(List.of("SESSION_REMINDER"), kinds(gm));

        String cancelled = plan(gm, later.plus(Duration.ofDays(7)));
        send(gm, delete(schedule() + "/sessions/" + cancelled), "").andExpect(status().isNoContent());
        clock.now = later.plus(Duration.ofDays(6));
        jobs.everyMinute();
        assertEquals(List.of(), kinds(gm)); // and the first session is over
    }

    @Test
    void planningForTonight_remindsAnHourBefore_andAServerThatWasDownTooLong_saysNothing() throws Exception {
        Instant tonight = NOW.plus(Duration.ofHours(5));
        plan(gm, tonight);
        jobs.everyMinute();
        assertEquals(List.of(), kinds(gm));
        clock.now = tonight.minus(Duration.ofHours(1));
        jobs.everyMinute();
        assertEquals(List.of("SESSION_REMINDER"), kinds(gm));

        Instant next = tonight.plus(Duration.ofDays(3));
        plan(gm, next);
        clock.now = next.plusSeconds(1);
        jobs.everyMinute();
        assertEquals(List.of(), kinds(gm));
    }

    // --- handouts ---

    @Test
    void aHandout_reachesOnlyThePlayersWhoAreNewToIt_andIsGoneWhenItIsTakenBack() throws Exception {
        String id = handout("A torn letter");
        for (User member : List.of(gm, dm, alice, bob)) {
            assertEquals(List.of(), kinds(member));
        }

        show(id, "{'everyone': false, 'usernames': ['" + alice.getUsername() + "']}");
        assertEquals(List.of("HANDOUT_SHOWN"), kinds(alice));
        list(alice).andExpect(jsonPath("$.notifications[0].title").value("A torn letter"));
        for (User member : List.of(gm, dm, bob)) {
            assertEquals(List.of(), kinds(member));
        }
        assertSignals(bob, 0);

        show(id, "{'everyone': true}");
        assertEquals(List.of("HANDOUT_SHOWN"), kinds(alice)); // not again
        assertEquals(List.of("HANDOUT_SHOWN"), kinds(bob));

        show(id, "{'everyone': false, 'usernames': ['" + bob.getUsername() + "']}");
        list(alice).andExpect(jsonPath("$.unread").value(0)).andExpect(jsonPath("$.notifications").isEmpty());

        // Even if its row were still there, it would not be shown.
        jdbc.update("update notification set user_id = ? where user_id = ?", alice.getId(), bob.getId());
        assertEquals(List.of(), kinds(alice));

        send(gm, delete(base() + "/handouts/" + id), "").andExpect(status().is2xxSuccessful());
        assertEquals(0, rows());
    }

    // --- chat ---

    @Test
    void aMention_reachesWhoIsNamed_byAnyOfTheirNames() throws Exception {
        character("Nyx the Grey", alice);
        live();
        for (String line : List.of("@" + alice.getUsername() + " look", "hey @alice!", "@Nyx, run", "@\\\"nyx the grey\\\" run", "/me waves at @Nyx the Grey")) {
            say(bob, line);
            assertEquals(List.of("MENTIONED"), kinds(alice), line);
            list(alice).andExpect(jsonPath("$.notifications[0].who").value("Bob"));
            jdbc.update("delete from notification");
        }
        say(bob, "mail alice@alice.example, @nyxie, @nobody and @bob");
        for (User member : List.of(gm, dm, alice, bob)) {
            assertEquals(List.of(), kinds(member));
        }
        say(bob, "@gm may I?");
        assertEquals(List.of("MENTIONED"), kinds(gm));
        assertEquals(List.of("MENTIONED"), kinds(dm));
        assertEquals(List.of(), kinds(alice));
        list(gm).andExpect(jsonPath("$.notifications[0].text").value("@gm may I?"));
    }

    @Test
    void aMentionInALineThatIsNotForThem_staysSecret() throws Exception {
        live();
        say(gm, "/dmnote @alice is the traitor, @dora knows");
        say(gm, "/note @alice and @dora");
        say(bob, "/w gm @alice cheats");
        say(gm, "/gmroll 1d20 does @alice notice");
        say(bob, "/w dora watch @alice");

        assertEquals(List.of(), kinds(alice));
        assertEquals(List.of("WHISPERED", "MENTIONED"), kinds(dm)); // the whisper, and the note for GMs
        assertSignals(alice, 0);

        // A DM who becomes a player loses what was only for GMs.
        jdbc.update("update campaign_member set role = 'PLAYER' where user_id = ?", dm.getId());
        assertEquals(List.of("WHISPERED"), kinds(dm));
    }

    @Test
    void aMentionGoesWithItsSession_whenThatIsHiddenLater() throws Exception {
        live();
        say(gm, "@alice and @dora, look");
        send(gm, post(base() + "/live/end"), "").andExpect(status().is2xxSuccessful());
        list(alice).andExpect(jsonPath("$.notifications[0].sessionId").isNotEmpty());

        jdbc.update("update game_session set visibility = 'GM_ONLY' where campaign_id = ?", campaign.getId());
        assertEquals(List.of(), kinds(alice));
        assertEquals(List.of("MENTIONED"), kinds(dm));
    }

    // --- turns ---

    @Test
    void yourTurn_reachesOnlyThePlayer_andOnlyWhileItLasts() throws Exception {
        CampaignMap map = map();
        MapToken first = token(map, character("Nyx", alice), 1, 20);
        MapToken second = token(map, character("Orm", bob), 2, 10);
        String combat = base() + "/maps/" + map.getPublicId() + "/combat";
        live();

        // Nobody learns of a combat on a map that isn't shown.
        send(gm, post(combat + "/start"), "").andExpect(status().isOk());
        assertEquals(List.of(), kinds(alice));
        send(gm, put(base() + "/live/map"), "{'mapId': '" + map.getPublicId() + "'}").andExpect(status().isOk());
        assertEquals(List.of("YOUR_TURN"), kinds(alice));
        list(alice).andExpect(jsonPath("$.notifications[0].title").value("Nyx"));
        assertEquals(List.of(), kinds(bob));
        assertEquals(List.of(), kinds(gm));

        send(alice, post(combat + "/next"), "{'turnTokenId': '" + first.getPublicId() + "'}").andExpect(status().isOk());
        assertEquals(List.of(), kinds(alice));
        assertEquals(List.of("YOUR_TURN"), kinds(bob));

        // Hidden: as if it weren't there. Shown again, it is.
        String token = base() + "/maps/" + map.getPublicId() + "/tokens/" + second.getPublicId();
        send(gm, patch(token), "{'hidden': true}").andExpect(status().isOk());
        assertEquals(List.of(), kinds(bob));
        send(gm, patch(token), "{'hidden': false}").andExpect(status().isOk());
        assertEquals(List.of("YOUR_TURN"), kinds(bob));

        send(gm, post(base() + "/live/end"), "").andExpect(status().is2xxSuccessful());
        assertEquals(List.of(), kinds(bob));
        assertEquals(0, rows());
    }

    // --- members ---

    @Test
    void joiningWithACode_reachesTheGms_andGoesWhenThatMemberLeaves() throws Exception {
        User eve = tx.execute(status -> user("Eve"));
        String code = (String) read(send(gm, post(base() + "/invites"), "{}").andExpect(status().is2xxSuccessful())).get("inviteCode");
        send(eve, post("/api/v1/campaigns/join"), "{'inviteCode': '" + code + "'}").andExpect(status().is2xxSuccessful());

        assertEquals(List.of("MEMBER_JOINED"), kinds(gm));
        assertEquals(List.of("MEMBER_JOINED"), kinds(dm));
        list(gm).andExpect(jsonPath("$.notifications[0].who").value("Eve"));
        assertEquals(List.of(), kinds(alice));
        assertEquals(List.of(), kinds(eve));

        send(eve, delete(base() + "/members/" + eve.getUsername()), "").andExpect(status().is2xxSuccessful());
        assertEquals(List.of(), kinds(gm));
    }

    @Test
    void leavingAndDeletingTheCampaign_takeTheNotificationsAlong() throws Exception {
        plan(gm, NEXT_WEEK);
        assertEquals(List.of("SESSION_PLANNED"), kinds(alice));
        send(alice, delete(base() + "/members/" + alice.getUsername()), "").andExpect(status().is2xxSuccessful());
        assertEquals(List.of(), kinds(alice));
        assertEquals(2, rows());

        send(gm, delete(base()), "").andExpect(status().is2xxSuccessful());
        assertEquals(List.of(), kinds(bob));
        assertEquals(0, rows());
    }

    // --- safety tools ---

    @Test
    void theXCardAndLinesAndVeils_makeNoNotification() throws Exception {
        live();
        send(alice, post(base() + "/live/x-card"), "").andExpect(status().is2xxSuccessful());
        send(alice, post(base() + "/safety"), "{'kind': 'LINE', 'text': 'spiders @gm'}").andExpect(status().is2xxSuccessful());
        for (User member : List.of(gm, dm, alice, bob)) {
            assertEquals(List.of(), kinds(member));
        }
        assertEquals(0, rows());
    }

    // --- reading and choosing ---

    @Test
    void markingAsRead_worksForMyOwnOnly() throws Exception {
        plan(gm, NEXT_WEEK);
        String mine = (String) notifications(alice).getFirst().get("id");
        String theirs = (String) notifications(bob).getFirst().get("id");

        send(alice, post("/api/v1/users/me/notifications/read"), "{'ids': ['" + mine + "', '" + theirs + "']}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(0))
                .andExpect(jsonPath("$.notifications[0].read").value(true));
        list(bob).andExpect(jsonPath("$.unread").value(1));
        mvc.perform(get("/api/v1/users/me/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void whatIsTurnedOff_makesNone() throws Exception {
        settings(alice).andExpect(jsonPath("$.levels.SCHEDULE").value("APP")).andExpect(jsonPath("$.levels.TURNS").value("APP"));
        choose(alice, "SCHEDULE", "OFF").andExpect(status().isOk())
                .andExpect(jsonPath("$.levels.SCHEDULE").value("OFF")).andExpect(jsonPath("$.levels.REMINDERS").value("APP"));
        choose(alice, "NONSENSE", "OFF").andExpect(status().isBadRequest());
        plan(gm, NEXT_WEEK);
        assertEquals(List.of(), kinds(alice));
        assertEquals(List.of("SESSION_PLANNED"), kinds(bob));
    }

    // --- email ---

    @Test
    void email_needsAConfirmedAddress() throws Exception {
        choose(alice, "SCHEDULE", "EMAIL").andExpect(status().isConflict());
        String code = askForCode(alice, "America/New_York");
        settings(alice).andExpect(jsonPath("$.emailConfirmed").value(false)).andExpect(jsonPath("$.email").value(alice.getEmail()));

        confirm(alice, code.equals("000000") ? "111111" : "000000").andExpect(status().isBadRequest());
        confirm(bob, code).andExpect(status().isBadRequest());
        confirm(alice, " " + code.substring(0, 3) + " " + code.substring(3)).andExpect(status().isOk())
                .andExpect(jsonPath("$.emailConfirmed").value(true));
        choose(alice, "SCHEDULE", "EMAIL").andExpect(status().isOk());
        send(alice, get("/api/v1/users/me"), "").andExpect(jsonPath("$.timeZone").value("America/New_York"));
        sendCode(alice).andExpect(status().isConflict());
    }

    @Test
    void codes_areLimited_andStopWorking() throws Exception {
        String code = askForCode(alice, "Nowhere/Land");
        send(alice, get("/api/v1/users/me"), "").andExpect(jsonPath("$.timeZone").isEmpty());
        sendCode(alice).andExpect(status().isTooManyRequests());
        for (int i = 0; i < 5; i++) {
            confirm(alice, "nope").andExpect(status().isBadRequest());
        }
        confirm(alice, code).andExpect(status().isBadRequest());

        clock.now = clock.now.plus(Duration.ofMinutes(2));
        code = askForCode(alice, null);
        clock.now = clock.now.plus(Duration.ofMinutes(30));
        confirm(alice, code).andExpect(status().isBadRequest());

        for (int i = 0; i < 3; i++) {
            sendCode(alice).andExpect(status().isNoContent());
            clock.now = clock.now.plus(Duration.ofMinutes(2));
        }
        sendCode(alice).andExpect(status().isTooManyRequests());
        clock.now = NOW.plus(Duration.ofDays(1)).plusSeconds(1);
        sendCode(alice).andExpect(status().isNoContent());
    }

    @Test
    void withoutAMailServer_nothingIsSent() throws Exception {
        wantsEmail(alice, "SCHEDULE", null);
        when(mailer.isEnabled()).thenReturn(false);
        settings(alice).andExpect(jsonPath("$.emailAvailable").value(false));
        sendCode(bob).andExpect(status().isConflict());
        plan(gm, NEXT_WEEK);
        assertEquals(List.of("SESSION_PLANNED"), kinds(alice));
        clock.now = NOW.plus(Duration.ofHours(1));
        jobs.everyMinute();
        verify(mailer, never()).send(any(), any(), any());
    }

    @Test
    void whatIsStillUnread_isEmailedOnce_inTheReadersTimeZone() throws Exception {
        wantsEmail(alice, "SCHEDULE", "America/New_York");
        wantsEmail(bob, "SCHEDULE", "Europe/Berlin");
        plan(gm, NEXT_WEEK);
        markAllRead(bob);

        jobs.everyMinute();
        verify(mailer, never()).send(any(), any(), any());
        clock.now = NOW.plus(Duration.ofMinutes(5));
        jobs.everyMinute();
        clock.now = NOW.plus(Duration.ofMinutes(30));
        jobs.everyMinute();

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer, times(1)).send(eq(alice.getEmail()), eq("The Hollow King: a session is planned"), text.capture());
        verify(mailer, never()).send(eq(bob.getEmail()), any(), any());
        assertTrue(text.getValue().contains("(America/New York time)"), text.getValue());
        assertTrue(text.getValue().contains("https://table.example/c/" + campaign.getPublicId() + "\n"), text.getValue());
        assertTrue(text.getValue().contains("https://table.example/settings"), text.getValue());
    }

    @Test
    void anEmail_neverHoldsWhatCouldBeTakenBack_norGoesOutAfterThat() throws Exception {
        wantsEmail(alice, "HANDOUTS", null);
        wantsEmail(alice, "MENTIONS", null);
        show(handout("A torn letter"), "{'everyone': true}");
        live();
        say(gm, "@alice the password is mellon");
        queue.await();
        clock.now = NOW.plus(Duration.ofMinutes(6));
        jobs.everyMinute();
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer, times(1)).send(eq(alice.getEmail()), eq("2 notifications from MythKeeper"), text.capture());
        assertFalse(text.getValue().contains("mellon") || text.getValue().contains("torn"), text.getValue());
        assertTrue(text.getValue().contains("Greta mentioned you"), text.getValue());

        // Taken back before the email goes out: there is none.
        clearInvocations(mailer);
        String second = handout("Another");
        show(second, "{'everyone': true}");
        show(second, "{'everyone': false, 'usernames': []}");
        queue.await();
        clock.now = clock.now.plus(Duration.ofHours(1));
        jobs.everyMinute();
        verify(mailer, never()).send(any(), any(), any());
    }

    @Test
    void emailsKeepAPause_andStopWhenTurnedOff() throws Exception {
        wantsEmail(alice, "SCHEDULE", null);
        plan(gm, NEXT_WEEK);
        queue.await();
        clock.now = NOW.plus(Duration.ofMinutes(5));
        jobs.everyMinute();
        plan(gm, NEXT_WEEK.plus(Duration.ofDays(7)));
        plan(gm, NEXT_WEEK.plus(Duration.ofDays(14)));
        queue.await();
        clock.now = NOW.plus(Duration.ofMinutes(11));
        jobs.everyMinute();
        verify(mailer, times(1)).send(any(), any(), any());
        clock.now = NOW.plus(Duration.ofMinutes(15));
        jobs.everyMinute();
        verify(mailer, times(1)).send(any(), eq("2 notifications from MythKeeper"), any());

        plan(gm, NEXT_WEEK.plus(Duration.ofDays(21)));
        queue.await();
        choose(alice, "SCHEDULE", "APP");
        clock.now = NOW.plus(Duration.ofHours(2));
        jobs.everyMinute();
        verify(mailer, times(2)).send(any(), any(), any());
    }

    @Test
    void aMailServerThatFails_isTriedAgain_butNotForever() throws Exception {
        wantsEmail(alice, "SCHEDULE", null);
        plan(gm, NEXT_WEEK);
        queue.await();
        doThrow(new MailSendException("down")).when(mailer).send(any(), any(), any());
        for (int i = 1; i < 8; i++) {
            clock.now = NOW.plus(Duration.ofMinutes(11 * i));
            jobs.everyMinute();
        }
        verify(mailer, times(3)).send(any(), any(), any());
        assertEquals(List.of("SESSION_PLANNED"), kinds(alice));
    }

    @Test
    void oldOnes_areDeleted() throws Exception {
        plan(gm, NEXT_WEEK.plus(Duration.ofDays(60)));
        queue.await();
        jobs.deleteOld();
        assertEquals(3, rows());
        clock.now = NOW.plus(Duration.ofDays(61));
        jobs.deleteOld();
        assertEquals(0, rows());
    }

    @Test
    void theProfile_takesATimeZone() throws Exception {
        String me = "/api/v1/users/me";
        send(alice, put(me), "{'displayName': 'Alice', 'timeZone': 'Asia/Tokyo'}").andExpect(status().isOk())
                .andExpect(jsonPath("$.timeZone").value("Asia/Tokyo"));
        send(alice, put(me), "{'displayName': 'Al'}").andExpect(jsonPath("$.timeZone").value("Asia/Tokyo"));
        send(alice, put(me), "{'displayName': 'Al', 'timeZone': 'Mars/Base'}").andExpect(status().isBadRequest());
        send(alice, put(me), "{'displayName': 'Al', 'timeZone': ''}").andExpect(jsonPath("$.timeZone").isEmpty());
    }

    // --- helpers ---

    private ResultActions list(User user) throws Exception {
        queue.await();
        return send(user, get("/api/v1/users/me/notifications"), "").andExpect(status().isOk());
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> notifications(User user) throws Exception {
        return (List<Map<String, Object>>) read(list(user)).get("notifications");
    }

    private List<Object> kinds(User user) throws Exception {
        return notifications(user).stream().map(one -> one.get("kind")).toList();
    }

    /** How often this user's pages were told to load the list again. */
    private void assertSignals(User user, int times) {
        verify(messaging, times(times)).convertAndSendToUser(
                eq(user.getUsername()), eq("/queue/notifications"), eq((Object) Map.of("type", "NOTIFICATIONS_CHANGED")));
    }

    private void markAllRead(User user) throws Exception {
        List<String> ids = notifications(user).stream().map(one -> "'" + one.get("id") + "'").toList();
        send(user, post("/api/v1/users/me/notifications/read"), "{'ids': " + ids + "}").andExpect(status().isOk());
    }

    private int rows() {
        queue.await();
        return jdbc.queryForObject("select count(*) from notification", Integer.class);
    }

    private String plan(User user, Instant startsAt) throws Exception {
        return (String) read(send(user, post(schedule() + "/sessions"), session("Game night", startsAt)).andExpect(status().isCreated())).get("id");
    }

    private String handout(String title) throws Exception {
        return (String) read(mvc.perform(as(gm, multipart(base() + "/handouts").param("title", title).param("body", "Help")))
                .andExpect(status().isCreated())).get("id");
    }

    private void show(String handout, String readers) throws Exception {
        send(gm, put(base() + "/handouts/" + handout + "/readers"), readers).andExpect(status().isOk());
    }

    private void live() throws Exception {
        send(gm, post(base() + "/live"), "{}").andExpect(status().isCreated());
    }

    private void say(User user, String line) throws Exception {
        send(user, post(base() + "/live/messages"), "{'text': '" + line + "'}").andExpect(status().is2xxSuccessful());
    }

    private ResultActions settings(User user) throws Exception {
        return send(user, get("/api/v1/users/me/notification-settings"), "").andExpect(status().isOk());
    }

    private ResultActions choose(User user, String category, String level) throws Exception {
        return send(user, put("/api/v1/users/me/notification-settings"), "{'levels': {'" + category + "': '" + level + "'}}");
    }

    private void wantsEmail(User user, String category, String zone) throws Exception {
        jdbc.update("update app_user set email_confirmed_at = now(), time_zone = ? where id = ?", zone, user.getId());
        choose(user, category, "EMAIL").andExpect(status().isOk());
    }

    private ResultActions sendCode(User user) throws Exception {
        return send(user, post("/api/v1/users/me/email-code"), "{}");
    }

    private ResultActions confirm(User user, String code) throws Exception {
        return send(user, post("/api/v1/users/me/email-code/confirm"), "{'code': '" + code + "'}");
    }

    private String askForCode(User user, String zone) throws Exception {
        send(user, post("/api/v1/users/me/email-code"), zone == null ? "{}" : "{'timeZone': '" + zone + "'}").andExpect(status().isNoContent());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer, atLeastOnce()).send(eq(user.getEmail()), any(), text.capture());
        Matcher code = Pattern.compile("^(\\d{6}) is your code").matcher(text.getValue());
        assertTrue(code.find(), text.getValue());
        return code.group(1);
    }

    private static String session(String title, Instant startsAt) {
        return "{'title': '" + title + "', 'startsAt': '" + startsAt + "', 'durationMinutes': 240}";
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId();
    }

    private String schedule() {
        return base() + "/schedule";
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> read(ResultActions result) throws Exception {
        return json.readValue(result.andReturn().getResponse().getContentAsString(), Map.class);
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'))));
    }

    private <B extends AbstractMockHttpServletRequestBuilder<B>> B as(User user, B request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
    }

    private PlayerCharacter character(String name, User owner) {
        return tx.execute(status -> {
            PlayerCharacter character = new PlayerCharacter();
            character.setCampaign(em.getReference(Campaign.class, campaign.getId()));
            character.setName(name);
            character.setLevel(1);
            character.setSheetTemplate(templates.findByTemplateKey("basic").orElseThrow());
            character.changeOwner(em.getReference(User.class, owner.getId()));
            em.persist(character);
            return character;
        });
    }

    private CampaignMap map() {
        return tx.execute(status -> {
            CampaignMap map = new CampaignMap();
            map.setCampaign(em.getReference(Campaign.class, campaign.getId()));
            map.setName("Cave");
            map.setStorageKey("notification-test-" + System.nanoTime());
            map.setContentType("image/png");
            map.setSizeBytes(1);
            map.setWidth(1000);
            map.setHeight(500);
            map.setCreatedBy(em.getReference(User.class, gm.getId()));
            map.setNextPcNumber(3);
            em.persist(map);
            return map;
        });
    }

    private MapToken token(CampaignMap map, PlayerCharacter character, int number, int initiative) {
        return tx.execute(status -> {
            MapToken token = new MapToken();
            token.setMap(em.getReference(CampaignMap.class, map.getId()));
            token.setKind(TokenKind.PC);
            token.setNumber(number);
            token.setCharacter(em.getReference(PlayerCharacter.class, character.getId()));
            token.setX(0.5);
            token.setY(0.5);
            token.setInitiative(initiative);
            em.persist(token);
            return token;
        });
    }

    private void member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setId(new CampaignMemberId(campaign.getId(), user.getId()));
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        em.persist(member);
    }

    private User user(String name) {
        User user = new User();
        user.setUsername("u" + System.nanoTime() + name.charAt(0));
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        user.setEnabled(true);
        em.persist(user);
        userIds.add(user.getId());
        return user;
    }
}
