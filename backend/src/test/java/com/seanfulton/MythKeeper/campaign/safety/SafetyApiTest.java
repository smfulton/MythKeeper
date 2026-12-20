package com.seanfulton.MythKeeper.campaign.safety;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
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
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.safety.service.SafetyTopicService;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lines, veils and the X-card over HTTP and against PostgreSQL. Most of it is about one promise: nobody can
 * find out who tapped the X-card or who added a line or veil.
 */
@SpringBootTest(properties = {"logging.level.com.seanfulton.MythKeeper=TRACE", "logging.level.org.springframework.web=DEBUG"})
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
class SafetyApiTest {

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

    @BeforeEach
    void setUp() {
        gm = user("gm");
        dm = user("dm");
        alice = user("alice");
        bob = user("bob");
        stranger = user("stranger");
        campaign = new Campaign();
        campaign.setName("Safety");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(dm, CampaignRole.DM);
        member(alice, CampaignRole.PLAYER);
        member(bob, CampaignRole.PLAYER);
    }

    // --- X-card ---

    @Test
    void aTap_tellsTheGmsAndNobodyElse() throws Exception {
        startSession();

        tap(alice).andExpect(status().isNoContent());

        List<LiveDelivery> sent = xCards();
        assertEquals(1, sent.size());
        assertFalse(sent.getFirst().toTable());
        assertEquals(Set.of(gm.getUsername(), dm.getUsername()), sent.getFirst().usernames());
    }

    @Test
    void whoeverTaps_theEventAndTheAnswerAreTheSame() throws Exception {
        startSession();

        Set<Map<String, Object>> answers = new java.util.HashSet<>();
        for (User user : List.of(alice, bob, dm, gm)) { // also GMs: being told must not clear them
            MockHttpServletResponse response = tap(user).andExpect(status().isNoContent()).andReturn().getResponse();
            Map<String, Object> answer = new HashMap<>();
            answer.put("body", response.getContentAsString());
            response.getHeaderNames().forEach(name -> answer.put(name, response.getHeaders(name)));
            answers.add(answer);
        }

        assertEquals(1, answers.size());
        assertEquals(4, xCards().size());
        for (LiveDelivery sent : xCards()) {
            assertEquals(Set.of(gm.getUsername(), dm.getUsername()), sent.usernames());
            // Everything that goes over the wire: only a random id differs.
            Map<?, ?> wire = json.readValue(json.writeValueAsString(sent.event()), Map.class);
            assertEquals(Set.of("type", "campaignId", "tapId"), wire.keySet());
        }
        assertEquals(4, xCards().stream().map(sent -> sent.event().tapId()).distinct().count());
    }

    @Test
    void manyTaps_neverMeetALimit_whichWouldShowThatSomeoneElseTapped() throws Exception {
        startSession();
        for (int i = 0; i < 30; i++) {
            tap(i % 2 == 0 ? alice : bob).andExpect(status().isNoContent()).andExpect(content().string(""));
        }
        assertEquals(30, xCards().size());
    }

    @Test
    void aTap_storesOnlyARandomId() throws Exception {
        startSession();
        em.flush();
        Map<String, Object> before = jdbc.queryForMap("select * from live_session where campaign_id = ?", campaign.getId());
        Map<String, Long> rowsBefore = rowCounts();

        tap(alice).andExpect(status().isNoContent());

        Map<String, Object> after = jdbc.queryForMap("select * from live_session where campaign_id = ?", campaign.getId());
        assertEquals(null, before.put("x_card_tap", null));
        assertEquals(xCards().getFirst().event().tapId(), after.put("x_card_tap", null));
        assertEquals(before, after);
        assertEquals(rowsBefore, rowCounts()); // no chat message, no log, nothing anywhere
    }

    @Test
    void theServerLog_saysNothing(CapturedOutput output) throws Exception {
        startSession();
        int start = output.getAll().length();

        tap(alice).andExpect(status().isNoContent());
        send(alice, post(safety()), topic("LINE", "Spiders")).andExpect(status().isCreated());
        // An expired sign-in must not be logged with the page either: the renewal follows right after.
        mvc.perform(post(xCard()).header("Authorization", "Bearer expired.or.broken")).andExpect(status().is4xxClientError());

        String logged = output.getAll().substring(start);
        assertTrue(logged.contains("Rejected JWT"), "the log was not captured");
        assertFalse(logged.contains(alice.getUsername()));
        for (String line : logged.lines().filter(line -> line.contains("JwtAuthenticationFilter")).toList()) {
            assertFalse(line.contains("x-card"), line);
        }
    }

    @Test
    void players_neverLearnOfATap() throws Exception {
        startSession();
        String before = state(bob);
        String chatBefore = state(gm).replaceAll("\"xCardTap\":[^,}]*", "");

        tap(alice).andExpect(status().isNoContent());

        assertEquals(before, state(bob));
        assertEquals(before, state(alice));
        assertEquals(chatBefore, state(gm).replaceAll("\"xCardTap\":[^,}]*", ""));
        assertTrue(typesTo(bob).stream().noneMatch(Type.X_CARD::equals));
        assertTrue(typesTo(alice).stream().noneMatch(Type.X_CARD::equals));

        String tap = xCards().getFirst().event().tapId();
        // A player can't close it, and gets the same answer for a tap that never was.
        String real = mvc.perform(as(bob, delete(xCard() + "/" + tap))).andExpect(status().isForbidden()).andReturn().getResponse().getContentAsString();
        String made = mvc.perform(as(bob, delete(xCard() + "/aaaaaaaaaaaa"))).andExpect(status().isForbidden()).andReturn().getResponse().getContentAsString();
        assertEquals(message(made), message(real));
    }

    @Test
    void aTap_waitsForAGmWhoWasAway_untilOneClosesIt() throws Exception {
        startSession();
        stateOf(gm).andExpect(jsonPath("$.xCardTap").value(nullValue()));
        tap(alice);
        String first = xCards().getFirst().event().tapId();
        stateOf(gm).andExpect(jsonPath("$.xCardTap").value(first));
        stateOf(dm).andExpect(jsonPath("$.xCardTap").value(first));

        tap(bob);
        String second = xCards().getLast().event().tapId();
        assertNotEquals(first, second);
        // The GM closes the first just as the second comes in: the second stays.
        mvc.perform(as(gm, delete(xCard() + "/" + first))).andExpect(status().isNoContent());
        stateOf(gm).andExpect(jsonPath("$.xCardTap").value(second));

        mvc.perform(as(dm, delete(xCard() + "/" + second))).andExpect(status().isNoContent());
        stateOf(gm).andExpect(jsonPath("$.xCardTap").value(nullValue()));
    }

    @Test
    void aTap_needsARunningSession_andAMember() throws Exception {
        tap(alice).andExpect(status().isConflict());
        startSession();
        tap(stranger).andExpect(status().isNotFound());
        mvc.perform(post(xCard())).andExpect(status().is4xxClientError());
        mvc.perform(as(gm, post(live() + "/end"))).andExpect(status().isNoContent());
        em.flush();
        tap(alice).andExpect(status().isConflict());
        assertTrue(xCards().isEmpty());
    }

    // --- Lines and veils ---

    @Test
    void everyMember_addsAndReads_andNothingSaysWhoAdded() throws Exception {
        send(gm, post(safety()), topic("VEIL", "Torture")).andExpect(status().isCreated());
        send(alice, post(safety()), topic("LINE", "  Harm to \\n children ")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Harm to children"));
        send(bob, post(safety()), topic("LINE", "animal cruelty")).andExpect(status().isCreated());

        // Lines first, then by the alphabet, not by age. The same for everyone, the author and the GM included.
        String list = list(alice);
        for (User user : List.of(gm, dm, bob)) {
            assertEquals(list, list(user));
        }
        mvc.perform(as(gm, get(safety())))
                .andExpect(jsonPath("$[*].text", contains("animal cruelty", "Harm to children", "Torture")))
                .andExpect(jsonPath("$[*].kind", contains("LINE", "LINE", "VEIL")));
        for (Object entry : json.readValue(list, List.class)) {
            assertEquals(Set.of("id", "kind", "text"), ((Map<?, ?>) entry).keySet());
        }

        // The table hears only that something changed.
        List<LiveDelivery> sent = events.stream(LiveDelivery.class).toList();
        assertEquals(3, sent.size());
        for (LiveDelivery delivery : sent) {
            assertTrue(delivery.toTable());
            assertEquals(new LiveEvent(Type.SAFETY_CHANGED, campaign.getPublicId(), null, null), delivery.event());
        }
        // Not in the database either: these are all the columns.
        assertEquals(Set.of("id", "public_id", "campaign_id", "kind", "text"), Set.copyOf(jdbc.queryForList(
                "select column_name from information_schema.columns where table_name = 'safety_topic'", String.class)));
    }

    @Test
    void onlyGms_changeAndDelete() throws Exception {
        String id = add(alice, "VEIL", "Torture");
        String url = safety() + "/" + id;

        // Not even the one who added it: an exception would give them away.
        send(alice, put(url), topic("LINE", "Torture")).andExpect(status().isForbidden());
        mvc.perform(as(alice, delete(url))).andExpect(status().isForbidden());

        send(dm, put(url), topic("LINE", "Torture")).andExpect(status().isOk()).andExpect(jsonPath("$.kind").value("LINE"));
        mvc.perform(as(dm, delete(url))).andExpect(status().isNoContent());
        assertEquals("[]", list(alice));
        mvc.perform(as(gm, delete(url))).andExpect(status().isNotFound());
        assertEquals(3, typesTo(bob).size());
    }

    @Test
    void otherCampaigns_areOutOfReach() throws Exception {
        String id = add(gm, "LINE", "Spiders");
        Campaign other = new Campaign();
        other.setName("Other");
        other.setOwner(stranger);
        em.persist(other);
        member(other, stranger, CampaignRole.OWNER);

        mvc.perform(as(stranger, get(safety()))).andExpect(status().isNotFound());
        send(stranger, post(safety()), topic("LINE", "x")).andExpect(status().isNotFound());
        mvc.perform(as(stranger, delete("/api/v1/campaigns/" + other.getPublicId() + "/safety/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void badOrRepeatedOnes_areRefused() throws Exception {
        String veil = add(alice, "VEIL", "Torture");
        send(bob, post(safety()), topic("VEIL", " torture")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("That is already on the list"));
        // Someone may want a line where there is only a veil.
        send(bob, post(safety()), topic("LINE", "Torture")).andExpect(status().isCreated());
        send(gm, put(safety() + "/" + veil), topic("LINE", "TORTURE")).andExpect(status().isConflict());
        send(gm, put(safety() + "/" + veil), topic("VEIL", "TORTURE")).andExpect(status().isOk());

        send(bob, post(safety()), topic("LINE", "  ")).andExpect(status().isBadRequest());
        send(bob, post(safety()), topic("LINE", "x".repeat(201))).andExpect(status().isBadRequest());
        send(bob, post(safety()), "{\"text\": \"x\"}").andExpect(status().isBadRequest());
        send(bob, post(safety()), topic("OTHER", "x")).andExpect(status().isBadRequest());

        for (int i = 2; i < SafetyTopicService.MAX_TOPICS; i++) {
            add(bob, "LINE", "Topic " + i);
        }
        send(bob, post(safety()), topic("LINE", "One more")).andExpect(status().isConflict());
    }

    @Test
    void theyGoWithTheCampaign() throws Exception {
        add(alice, "LINE", "Spiders");
        em.flush();
        em.clear();
        mvc.perform(as(gm, delete("/api/v1/campaigns/" + campaign.getPublicId()))).andExpect(status().is2xxSuccessful());
        assertEquals(0L, jdbc.queryForObject("select count(*) from safety_topic where campaign_id = ?", Long.class, campaign.getId()));
    }

    // --- Helpers ---

    private void startSession() throws Exception {
        send(gm, post(live()), "{}").andExpect(status().isCreated());
        em.flush();
    }

    private ResultActions tap(User user) throws Exception {
        return mvc.perform(as(user, post(xCard())));
    }

    private List<LiveDelivery> xCards() {
        return events.stream(LiveDelivery.class).filter(sent -> sent.event().type() == Type.X_CARD).toList();
    }

    private List<Type> typesTo(User user) {
        return events.stream(LiveDelivery.class)
                .filter(sent -> sent.toTable() || sent.usernames().contains(user.getUsername()))
                .map(sent -> sent.event().type()).toList();
    }

    /** How many rows every table has. */
    private Map<String, Long> rowCounts() {
        Map<String, Long> counts = new TreeMap<>();
        for (String table : jdbc.queryForList("select table_name from information_schema.tables where table_schema = 'public'", String.class)) {
            counts.put(table, jdbc.queryForObject("select count(*) from \"" + table + "\"", Long.class));
        }
        return counts;
    }

    private ResultActions stateOf(User user) throws Exception {
        return mvc.perform(as(user, get(live()))).andExpect(status().isOk());
    }

    private String state(User user) throws Exception {
        return stateOf(user).andReturn().getResponse().getContentAsString();
    }

    private String list(User user) throws Exception {
        return mvc.perform(as(user, get(safety()))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private String add(User user, String kind, String text) throws Exception {
        String created = send(user, post(safety()), topic(kind, text)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return (String) json.readValue(created, Map.class).get("id");
    }

    private static String topic(String kind, String text) {
        return "{\"kind\": \"" + kind + "\", \"text\": \"" + text + "\"}";
    }

    private static String message(String error) {
        return error.replaceAll(".*\"message\":\"([^\"]*)\".*", "$1");
    }

    private String live() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/live";
    }

    private String xCard() {
        return live() + "/x-card";
    }

    private String safety() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/safety";
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(body)));
    }

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
    }

    private void member(User user, CampaignRole role) {
        member(campaign, user, role);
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
