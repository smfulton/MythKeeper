package com.seanfulton.MythKeeper.campaign.schedule;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.json.JsonMapper;

/** Planned sessions, answers, polls, the calendar file and the dashboard over HTTP and against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class ScheduleApiTest {

    /** Thursday-evening style dates: whole minutes, days ahead. */
    private static final Instant SOON = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(7));
    private static final Instant LATER = SOON.plus(Duration.ofDays(7));
    private static final Instant PAST = SOON.minus(Duration.ofDays(30));

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwtService;
    @Autowired private JsonMapper json;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User dm;
    private User alice;
    private User bob;
    private User stranger;
    private Campaign campaign;
    private Campaign other;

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
    }

    // --- planned sessions ---

    @Test
    void gmAndDmPlanASession_everyMemberSeesItAsTheSameInstant() throws Exception {
        plan(gm, LATER);
        // The same moment, written with another offset, comes back in UTC.
        String offset = java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(SOON.atOffset(java.time.ZoneOffset.ofHours(-5)));
        send(dm, post(schedule() + "/sessions"), "{\"title\": \" The  gate \", \"startsAt\": \"" + offset
                + "\", \"durationMinutes\": 180, \"place\": \" \", \"notes\": \"Bring dice\"}").andExpect(status().isCreated());

        for (User member : List.of(gm, dm, alice)) {
            schedule(member)
                    .andExpect(jsonPath("$.sessions[*].startsAt", contains(SOON.toString(), LATER.toString())))
                    .andExpect(jsonPath("$.sessions[0].title").value("The gate"))
                    .andExpect(jsonPath("$.sessions[0].durationMinutes").value(180))
                    .andExpect(jsonPath("$.sessions[0].place").value(nullValue()))
                    .andExpect(jsonPath("$.sessions[0].notes").value("Bring dice"))
                    .andExpect(jsonPath("$.sessions[0].answers", hasSize(4)));
        }
    }

    @Test
    void playersPlanNothing() throws Exception {
        String session = plan(gm, SOON);
        Map<String, Object> poll = poll(gm, SOON, LATER);
        String pollUrl = schedule() + "/polls/" + poll.get("id");

        for (MockHttpServletRequestBuilder request : List.of(
                post(schedule() + "/sessions"), put(session(session)), delete(session(session)))) {
            send(alice, request, session(SOON, 60)).andExpect(status().isForbidden());
        }
        for (MockHttpServletRequestBuilder request : List.of(
                post(schedule() + "/polls"), put(pollUrl), delete(pollUrl), post(option(poll, 0) + "/pick"))) {
            send(alice, request, pollBody(SOON, LATER)).andExpect(status().isForbidden());
        }
        schedule(alice).andExpect(jsonPath("$.sessions", hasSize(1))).andExpect(jsonPath("$.polls", hasSize(1)));
    }

    @Test
    void aStrangerFindsNothing() throws Exception {
        String session = plan(gm, SOON);
        Map<String, Object> poll = poll(gm, SOON, LATER);
        for (MockHttpServletRequestBuilder request : List.of(
                get(schedule()), post(schedule() + "/sessions"), put(session(session)), delete(session(session)),
                get(session(session) + "/calendar"))) {
            send(stranger, request, session(SOON, 60)).andExpect(status().isNotFound());
        }
        send(stranger, put(session(session) + "/answer"), answer("YES", SOON)).andExpect(status().isNotFound());
        send(stranger, put(option(poll, 0) + "/vote"), "{\"answer\": \"YES\"}").andExpect(status().isNotFound());
        send(stranger, post(option(poll, 0) + "/pick"), "{}").andExpect(status().isNotFound());
        mvc.perform(get(schedule())).andExpect(status().isUnauthorized());
    }

    @Test
    void anotherCampaignsSessionsAndPolls_areNotFoundThroughMine() throws Exception {
        String theirs = "/api/v1/campaigns/" + other.getPublicId() + "/schedule";
        String session = plan(gm, SOON);
        Map<String, Object> poll = poll(gm, SOON, LATER);
        // The stranger runs "Elsewhere", and alice plays in both.
        send(stranger, put(theirs + "/sessions/" + session), session(LATER, 60)).andExpect(status().isNotFound());
        send(stranger, delete(theirs + "/sessions/" + session), "").andExpect(status().isNotFound());
        send(alice, get(theirs + "/sessions/" + session + "/calendar"), "").andExpect(status().isNotFound());
        send(stranger, put(theirs + "/polls/" + poll.get("id")), pollBody(SOON, LATER)).andExpect(status().isNotFound());
        send(stranger, post(option(poll, 0).replace(schedule(), theirs) + "/pick"), "").andExpect(status().isNotFound());

        // An option of another poll in the same campaign is no option of this one.
        Map<String, Object> second = poll(gm, SOON, LATER);
        String mixed = schedule() + "/polls/" + second.get("id") + option(poll, 0).substring(option(poll, 0).indexOf("/options"));
        send(gm, post(mixed + "/pick"), "").andExpect(status().isNotFound());
        send(alice, put(mixed + "/vote"), "{\"answer\": \"YES\"}").andExpect(status().isNotFound());
    }

    @Test
    void badDates_areRefused() throws Exception {
        for (String body : List.of(
                session(PAST, 60), session(SOON.plus(Duration.ofDays(800)), 60), session(SOON, 5), session(SOON, 2000),
                "{\"title\": \"x\", \"durationMinutes\": 60}", "{\"title\": \"x\", \"startsAt\": \"next thursday\", \"durationMinutes\": 60}",
                "{\"title\": \"x\", \"startsAt\": \"+999999999-01-01T00:00:00Z\", \"durationMinutes\": 60}",
                session(SOON, 60).replace("Game night", " "))) {
            send(gm, post(schedule() + "/sessions"), body).andExpect(status().isBadRequest());
        }
        for (String body : List.of(pollBody(SOON), pollBody(SOON, SOON.plusSeconds(20)), pollBody(SOON, PAST),
                pollBody(SOON, LATER).replace("\"" + SOON + "\"", "null"))) {
            send(gm, post(schedule() + "/polls"), body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void atMostTwentySessionsAndFivePolls() throws Exception {
        for (int i = 0; i < 20; i++) {
            plan(gm, SOON.plus(Duration.ofDays(i)));
        }
        send(gm, post(schedule() + "/sessions"), session(SOON, 60)).andExpect(status().isConflict());
        Map<String, Object> poll = null;
        for (int i = 0; i < 5; i++) {
            poll = poll(gm, SOON, LATER);
        }
        send(gm, post(schedule() + "/polls"), pollBody(SOON, LATER)).andExpect(status().isConflict());
        send(gm, post(option(poll, 0) + "/pick"), "").andExpect(status().isConflict());
        schedule(gm).andExpect(jsonPath("$.polls", hasSize(5)));
    }

    @Test
    void aSessionStaysUntilItIsOver() throws Exception {
        String id = plan(gm, SOON);
        startedAt(id, Instant.now().minus(Duration.ofHours(1)));
        schedule(alice).andExpect(jsonPath("$.sessions", hasSize(1)));

        startedAt(id, Instant.now().minus(Duration.ofHours(5)));
        schedule(alice).andExpect(jsonPath("$.sessions", hasSize(0)));
        send(gm, put(session(id)), session(LATER, 60)).andExpect(status().isNotFound());
        send(gm, delete(session(id)), "").andExpect(status().isNotFound());
        send(alice, get(session(id) + "/calendar"), "").andExpect(status().isNotFound());
        summary(alice).andExpect(jsonPath("$.nextSessions", hasSize(0)));
    }

    // --- answers ---

    @Test
    void eachMemberAnswersForThemself_andEveryoneSeesWhoIsComing() throws Exception {
        String id = plan(gm, SOON);
        rsvp(alice, id, "YES").andExpect(status().isOk());
        rsvp(gm, id, "MAYBE").andExpect(status().isOk());
        rsvp(alice, id, "NO").andExpect(status().isOk());

        schedule(bob)
                .andExpect(answerOf("$.sessions[0]", alice, "NO"))
                .andExpect(answerOf("$.sessions[0]", gm, "MAYBE"))
                .andExpect(answerOf("$.sessions[0]", bob, null));

        send(alice, put(session(id) + "/answer"), "{\"answer\": null, \"startsAt\": \"" + SOON + "\"}").andExpect(status().isOk());
        schedule(bob).andExpect(answerOf("$.sessions[0]", alice, null));
        assertEquals(1, count("scheduled_session_answer"));
        rsvp(alice, id, "PERHAPS").andExpect(status().isBadRequest());
    }

    @Test
    void anotherDate_clearsTheAnswers_anotherPlaceDoesNot() throws Exception {
        String id = plan(gm, SOON);
        rsvp(alice, id, "YES").andExpect(status().isOk());

        send(gm, put(session(id)), session(SOON, 60).replace("Game night", "At Bob's")).andExpect(status().isOk());
        schedule(gm).andExpect(answerOf("$.sessions[0]", alice, "YES")).andExpect(jsonPath("$.sessions[0].title").value("At Bob's"));

        send(gm, put(session(id)), session(LATER, 60)).andExpect(status().isOk()).andExpect(answerOf("$", alice, null));
        schedule(gm).andExpect(answerOf("$.sessions[0]", alice, null));

        // An answer from a page that still shows the old date doesn't count for the new one.
        rsvp(alice, id, "YES").andExpect(status().isConflict());
        schedule(gm).andExpect(answerOf("$.sessions[0]", alice, null));
    }

    @Test
    void aSessionInProgress_canBeChangedButNotMovedIntoThePast() throws Exception {
        String id = plan(gm, SOON);
        Instant start = Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(Duration.ofHours(1));
        startedAt(id, start);
        send(gm, put(session(id)), session(start, 300)).andExpect(status().isOk());
        send(gm, put(session(id)), session(start.plus(Duration.ofMinutes(5)), 300)).andExpect(status().isBadRequest());
    }

    @Test
    void whoLeavesTheCampaign_takesTheirAnswersWithThem() throws Exception {
        String id = plan(gm, SOON);
        Map<String, Object> poll = poll(gm, SOON, LATER);
        rsvp(alice, id, "YES").andExpect(status().isOk());
        vote(alice, option(poll, 0), "YES").andExpect(status().isOk());
        rsvp(bob, id, "YES").andExpect(status().isOk());
        long told = changes();

        send(alice, delete("/api/v1/campaigns/" + campaign.getPublicId() + "/members/" + alice.getUsername()), "")
                .andExpect(status().isNoContent());
        em.clear();

        assertEquals(told + 1, changes());
        schedule(gm)
                .andExpect(jsonPath("$.sessions[0].answers[*].username", contains(gm.getUsername(), dm.getUsername(), bob.getUsername())))
                .andExpect(answerOf("$.sessions[0]", bob, "YES"));
        assertEquals(1, count("scheduled_session_answer"));
        assertEquals(0, count("schedule_poll_vote"));
        rsvp(alice, id, "YES").andExpect(status().isNotFound());
        summary(alice).andExpect(jsonPath("$.nextSessions", hasSize(0))).andExpect(jsonPath("$.pollsToAnswer", hasSize(0)));

        // Back again: asked again.
        member(campaign, alice, CampaignRole.PLAYER);
        em.clear();
        schedule(alice).andExpect(answerOf("$.sessions[0]", alice, null));
    }

    @Test
    void deletingTheCampaign_deletesItsSchedule() throws Exception {
        rsvp(alice, plan(gm, SOON), "YES").andExpect(status().isOk());
        vote(alice, option(poll(gm, SOON, LATER), 0), "YES").andExpect(status().isOk());

        send(gm, delete("/api/v1/campaigns/" + campaign.getPublicId()), "").andExpect(status().is2xxSuccessful());

        for (String table : List.of("scheduled_session", "scheduled_session_answer", "schedule_poll", "schedule_poll_option", "schedule_poll_vote")) {
            assertEquals(0, count(table), table);
        }
    }

    @Test
    void everyChange_tellsTheTableToLoadAgain_andCarriesNothing() throws Exception {
        String id = plan(gm, SOON);
        rsvp(alice, id, "YES");
        send(gm, put(session(id)), session(LATER, 60));
        send(gm, delete(session(id)), "").andExpect(status().isNoContent());
        assertEquals(4, changes());

        Map<String, Object> poll = poll(gm, SOON, LATER);
        vote(alice, option(poll, 0), "YES");
        send(gm, post(option(poll, 0) + "/pick"), "").andExpect(status().isCreated());
        send(gm, delete(schedule() + "/polls/" + poll(gm, SOON, LATER).get("id")), "").andExpect(status().isNoContent());
        assertEquals(9, changes());

        LiveDelivery sent = events.stream(LiveDelivery.class).filter(one -> one.event().type() == Type.SCHEDULE_CHANGED).findFirst().orElseThrow();
        assertTrue(sent.toTable());
        assertEquals("{\"type\":\"SCHEDULE_CHANGED\",\"campaignId\":\"" + campaign.getPublicId() + "\"}", json.writeValueAsString(sent.event()));
    }

    // --- polls ---

    @Test
    void membersVote_andThePickedDateBecomesTheSessionWithItsVotes() throws Exception {
        Map<String, Object> poll = poll(gm, LATER, SOON);
        vote(alice, option(poll, 0), "YES").andExpect(status().isOk());
        vote(alice, option(poll, 1), "NO").andExpect(status().isOk());
        vote(bob, option(poll, 0), "MAYBE").andExpect(status().isOk());

        schedule(bob)
                .andExpect(jsonPath("$.polls[0].options[*].startsAt", contains(SOON.toString(), LATER.toString())))
                .andExpect(answerOf("$.polls[0].options[0]", alice, "YES"))
                .andExpect(answerOf("$.polls[0].options[1]", alice, "NO"))
                .andExpect(answerOf("$.polls[0].options[1]", bob, null));

        send(dm, post(option(poll, 0) + "/pick"), "").andExpect(status().isCreated())
                .andExpect(jsonPath("$.startsAt").value(SOON.toString()))
                .andExpect(jsonPath("$.durationMinutes").value(240))
                .andExpect(answerOf("$", alice, "YES"))
                .andExpect(answerOf("$", bob, "MAYBE"))
                .andExpect(answerOf("$", gm, null));
        em.clear();
        schedule(alice).andExpect(jsonPath("$.polls", hasSize(0))).andExpect(jsonPath("$.sessions", hasSize(1)));
        // A second click finds no poll, so there is only one session.
        send(dm, post(option(poll, 0) + "/pick"), "").andExpect(status().isNotFound());
    }

    @Test
    void changingAPoll_keepsTheVotesOfTheDatesThatStay() throws Exception {
        Map<String, Object> poll = poll(gm, SOON, LATER);
        vote(alice, option(poll, 0), "YES").andExpect(status().isOk());
        vote(alice, option(poll, 1), "YES").andExpect(status().isOk());

        Instant added = LATER.plus(Duration.ofDays(1));
        send(gm, put(schedule() + "/polls/" + poll.get("id")), pollBody(SOON, added)).andExpect(status().isOk());
        em.clear();

        schedule(alice)
                .andExpect(jsonPath("$.polls[0].options[*].startsAt", contains(SOON.toString(), added.toString())))
                .andExpect(answerOf("$.polls[0].options[0]", alice, "YES"))
                .andExpect(answerOf("$.polls[0].options[1]", alice, null));
        vote(alice, option(poll, 1), "NO").andExpect(status().isNotFound());
    }

    @Test
    void aDateThatHasPassed_isClosed_butThePollCanStillBeChanged() throws Exception {
        Map<String, Object> poll = poll(gm, SOON, LATER);
        jdbc.update("update schedule_poll_option set starts_at = ? where starts_at = ?", java.sql.Timestamp.from(PAST), java.sql.Timestamp.from(SOON));
        em.clear();

        vote(alice, option(poll, 0), "YES").andExpect(status().isConflict());
        send(gm, post(option(poll, 0) + "/pick"), "").andExpect(status().isConflict());
        send(gm, put(schedule() + "/polls/" + poll.get("id")), pollBody(PAST, LATER)).andExpect(status().isOk());
    }

    // --- calendar file ---

    @Test
    void theCalendarFile_isInUtcAndEscaped() throws Exception {
        String id = plan(gm, SOON);
        String place = "Caf\u00e9; 1, Main St";
        send(gm, put(session(id)), "{\"title\": \"The gate\", \"startsAt\": \"" + SOON + "\", \"durationMinutes\": 90, \"place\": \"" + place
                + "\", \"notes\": \"Bring dice\\r\\nEND:VEVENT\\n" + "\u00e9\uD83D\uDC09".repeat(40) + "\"}").andExpect(status().isOk());

        String file = new String(send(alice, get(session(id) + "/calendar"), "").andExpect(status().isOk())
                .andExpect(content().contentType("text/calendar;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", containsString("session.ics")))
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);

        for (String line : file.split("\r\n")) {
            assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= 75, line);
            assertTrue(!line.contains("\n") && !line.contains("\uFFFD"), line);
        }
        List<String> lines = List.of(file.replace("\r\n ", "").split("\r\n"));
        assertEquals("BEGIN:VCALENDAR", lines.getFirst());
        assertTrue(lines.contains("UID:" + id + "@mythkeeper"), file);
        assertTrue(lines.contains("SEQUENCE:1"), file);
        assertTrue(lines.contains("DTSTART:" + utc(SOON)), file);
        assertTrue(lines.contains("DTEND:" + utc(SOON.plus(Duration.ofMinutes(90)))), file);
        assertTrue(lines.contains("SUMMARY:The Hollow King: The gate"), file);
        assertTrue(lines.contains("LOCATION:Caf\u00e9\\; 1\\, Main St"), file);
        assertTrue(lines.contains("DESCRIPTION:Bring dice\\nEND:VEVENT\\n" + "\u00e9\uD83D\uDC09".repeat(40)), file);
        assertEquals(1, lines.stream().filter("END:VEVENT"::equals).count());
    }

    // --- dashboard ---

    @Test
    void theDashboard_showsMyNextSessionsAndThePollsIHaveNotAnswered() throws Exception {
        String theirs = "/api/v1/campaigns/" + other.getPublicId() + "/schedule";
        String id = plan(gm, LATER);
        send(stranger, post(theirs + "/sessions"), session(SOON, 60)).andExpect(status().isCreated());
        Map<String, Object> poll = poll(gm, SOON, LATER);
        send(alice, put(session(id) + "/answer"), answer("YES", LATER)).andExpect(status().isOk());
        vote(alice, option(poll, 0), "NO").andExpect(status().isOk());

        summary(alice)
                .andExpect(jsonPath("$.nextSessions[*].campaignName", contains("Elsewhere", "The Hollow King")))
                .andExpect(jsonPath("$.nextSessions[0].answer").value(nullValue()))
                .andExpect(jsonPath("$.nextSessions[1].answer").value("YES"))
                .andExpect(jsonPath("$.nextSessions[1].id").value(id))
                .andExpect(jsonPath("$.nextSessions[1].startsAt").value(LATER.toString()))
                .andExpect(jsonPath("$.pollsToAnswer[*].id", contains(poll.get("id")))); // one date is still open
        vote(alice, option(poll, 1), "NO").andExpect(status().isOk());
        summary(alice).andExpect(jsonPath("$.pollsToAnswer", hasSize(0)));

        // Bob isn't in "Elsewhere" and learns nothing of it.
        summary(bob)
                .andExpect(jsonPath("$.nextSessions", hasSize(1)))
                .andExpect(jsonPath("$.pollsToAnswer", hasSize(1)))
                .andExpect(content().string(not(containsString("Elsewhere"))));
    }

    // --- helpers ---

    private String plan(User user, Instant startsAt) throws Exception {
        return (String) read(send(user, post(schedule() + "/sessions"), session(startsAt, 240)).andExpect(status().isCreated())).get("id");
    }

    private Map<String, Object> poll(User user, Instant... dates) throws Exception {
        return read(send(user, post(schedule() + "/polls"), pollBody(dates)).andExpect(status().isCreated()));
    }

    private ResultActions rsvp(User user, String session, String answer) throws Exception {
        return send(user, put(session(session) + "/answer"), answer(answer, SOON));
    }

    private ResultActions vote(User user, String option, String answer) throws Exception {
        return send(user, put(option + "/vote"), "{\"answer\": \"" + answer + "\"}");
    }

    private ResultActions schedule(User user) throws Exception {
        return send(user, get(schedule()), "").andExpect(status().isOk());
    }

    private ResultActions summary(User user) throws Exception {
        return send(user, get("/api/v1/users/me/summary"), "").andExpect(status().isOk());
    }

    /** The answer of one member in the list under this path; null: they are in it and haven't answered. */
    private static org.springframework.test.web.servlet.ResultMatcher answerOf(String path, User user, String answer) {
        return jsonPath(path + ".answers[?(@.username == '" + user.getUsername() + "')].answer", contains(answer == null ? nullValue() : org.hamcrest.Matchers.is(answer)));
    }

    private void startedAt(String id, Instant start) {
        em.flush();
        jdbc.update("update scheduled_session set starts_at = ?, ends_at = ? where public_id = ?",
                java.sql.Timestamp.from(start), java.sql.Timestamp.from(start.plus(Duration.ofHours(4))), id);
        em.clear();
    }

    private long changes() {
        return events.stream(LiveDelivery.class).filter(sent -> sent.event().type() == Type.SCHEDULE_CHANGED).count();
    }

    private long count(String table) {
        em.flush();
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private static String utc(Instant time) {
        return time.toString().replace("-", "").replace(":", "");
    }

    private static String answer(String answer, Instant startsAt) {
        return "{\"answer\": \"" + answer + "\", \"startsAt\": \"" + startsAt + "\"}";
    }

    private static String session(Instant startsAt, int minutes) {
        return "{\"title\": \"Game night\", \"startsAt\": \"" + startsAt + "\", \"durationMinutes\": " + minutes + "}";
    }

    private static String pollBody(Instant... dates) {
        List<String> quoted = new ArrayList<>();
        for (Instant date : dates) {
            quoted.add("\"" + date + "\"");
        }
        return "{\"title\": \"When?\", \"dates\": [" + String.join(", ", quoted) + "], \"durationMinutes\": 240}";
    }

    private String schedule() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/schedule";
    }

    private String session(String id) {
        return schedule() + "/sessions/" + id;
    }

    @SuppressWarnings("unchecked")
    private String option(Map<String, Object> poll, int index) {
        List<Map<String, Object>> options = (List<Map<String, Object>>) poll.get("options");
        return schedule() + "/polls/" + poll.get("id") + "/options/" + options.get(index).get("id");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> read(ResultActions result) throws Exception {
        return json.readValue(result.andReturn().getResponse().getContentAsString(), Map.class);
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request
                .header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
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
