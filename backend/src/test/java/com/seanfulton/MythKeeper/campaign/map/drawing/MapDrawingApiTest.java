package com.seanfulton.MythKeeper.campaign.map.drawing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Drawing over HTTP and against PostgreSQL, rolled back: who may draw, erase and see what. The map is shown live. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class MapDrawingApiTest {

    private static final String LINE = "'lines': [[0.1, 0.5, 0.9, 0.5]]";
    private static final String CUT = "{'points': [0.5, 0.2, 0.5, 0.8], 'radius': 0.02}";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private ApplicationEvents events;

    private User gm;
    private User ann;
    private User ben;
    private Campaign campaign;
    private CampaignMap map;

    @BeforeEach
    void setUp() throws Exception {
        gm = user("gm");
        ann = user("ann");
        ben = user("ben");
        campaign = new Campaign();
        campaign.setName("Drawing");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(ann, CampaignRole.PLAYER);
        member(ben, CampaignRole.PLAYER);
        map = map("Cave");
        em.flush();
        ok(gm, post(base() + "/live"), "{}");
        ok(gm, put(base() + "/live/map"), "{'mapId': '" + map.getPublicId() + "'}");
        events.clear();
    }

    @Test
    void everyoneSeesAStroke_andPlayersEraseOnlyTheirOwn() throws Exception {
        draw(ann, LINE);
        draw(ben, LINE);
        draw(gm, LINE);
        assertThat(eventsTo(ben)).hasSize(3);
        assertThat(lines(ben)).hasSize(3);

        ok(ann, post(url("/erase")), CUT);
        assertThat(linesBy(ben, ann)).hasSize(2);
        assertThat(linesBy(ben, ben)).hasSize(1);
        assertThat(linesBy(ben, gm)).hasSize(1);

        status(403, ann, post(url("/clear")), "{'username': '" + ben.getUsername() + "'}");
        status(403, ann, post(url("/clear")), "{}");
        ok(ann, post(url("/clear")), "{'username': '" + ann.getUsername() + "'}");
        assertThat(linesBy(gm, ann)).isEmpty();
        assertThat(lines(gm)).hasSize(2);
    }

    @Test
    void aGm_erasesAnything_orOnlyTheirOwn_orOnePersons_orAll() throws Exception {
        draw(ann, LINE);
        draw(ben, LINE);
        draw(gm, LINE);
        ok(gm, post(url("/erase")), CUT.replace("}", ", 'onlyMine': true}"));
        assertThat(lines(ann)).hasSize(4);
        ok(gm, post(url("/erase")), CUT);
        assertThat(lines(ann)).hasSize(6);
        ok(gm, post(url("/clear")), "{'username': '" + ben.getUsername() + "'}");
        assertThat(lines(ann)).hasSize(4);
        ok(gm, post(url("/clear")), "{}");
        assertThat(lines(ann)).isEmpty();
        // Also that comes back.
        ok(gm, post(url("/undo")), null);
        assertThat(lines(ann)).hasSize(4);
    }

    @Test
    void undoAndRedo_areEachPersonsOwn_andLeaveWhatOthersChangedSince() throws Exception {
        assertThat(state(ann, "$.canUndo")).isEqualTo(false);
        draw(ann, LINE);
        draw(ben, LINE);
        ok(ann, post(url("/erase")), CUT);
        String undone = ok(ann, post(url("/undo")), null);
        assertThat(JsonPath.<Boolean>read(undone, "$.canRedo")).isTrue();
        assertThat(linesBy(ben, ann)).hasSize(1);
        ok(ann, post(url("/redo")), null);
        assertThat(linesBy(ben, ann)).hasSize(2);
        ok(ann, post(url("/undo")), null);
        ok(ann, post(url("/undo")), null);
        assertThat(linesBy(ben, ann)).isEmpty();
        assertThat(linesBy(ben, ben)).hasSize(1);

        // Something new, and there is nothing to redo.
        draw(ann, LINE);
        assertThat(state(ann, "$.canRedo")).isEqualTo(false);
        draw(ann, "'lines': [[0.1, 0.1, 0.9, 0.1]]");
        ok(gm, post(url("/erase")), CUT);
        // The GM cut the first one: undoing skips to nothing for it, but still takes back the second.
        ok(ann, post(url("/undo")), null);
        assertThat(linesBy(ben, ann)).hasSize(2);
        String last = ok(ann, post(url("/undo")), null);
        assertThat(JsonPath.<Boolean>read(last, "$.canUndo")).isFalse();
        assertThat(linesBy(ben, ann)).hasSize(2);
    }

    @Test
    void forTheGmsAlone_untilTheyShowIt() throws Exception {
        status(403, ann, post(url("")), body(LINE + ", 'gmOnly': true"));
        draw(gm, LINE + ", 'gmOnly': true");
        assertThat(lines(ann)).isEmpty();
        assertThat(lines(gm)).hasSize(1);
        ok(gm, post(url("/erase")), CUT);
        ok(gm, post(url("/undo")), null);
        assertThat(eventsTo(ann)).isEmpty();
        assertThat(eventsTo(gm)).hasSize(3);

        status(403, ann, post(url("/show")), null);
        ok(gm, post(url("/show")), null);
        assertThat(lines(ann)).hasSize(1);
        assertThat(eventsTo(ann)).hasSize(1);
    }

    @Test
    void aGmsDrawingInTheFog_comesAsItIsRevealed() throws Exception {
        ok(gm, put(mapUrl() + "/fog"), "{'enabled': true}");
        events.clear();
        draw(gm, LINE);
        draw(gm, "'text': 'Ambush', 'x': 0.7, 'y': 0.5");
        assertThat(eventsTo(ann)).isEmpty();
        assertThat(state(ann, "$.drawings.length()")).isEqualTo(0);

        reveal(true, 0, 0.5);
        assertThat(eventsTo(ann)).hasSize(1);
        List<Double> part = lines(ann).getFirst();
        assertThat(part.get(2)).isBetween(0.49, 0.5);
        reveal(true, 0.5, 1);
        assertThat(state(ann, "$.drawings.length()")).isEqualTo(2);
        reveal(false, 0, 1);
        assertThat(eventsTo(ann).getLast().drawings().removed()).hasSize(2);
        assertThat(eventsTo(gm)).hasSize(2); // only the drawing itself

        // What players draw into the dark tells nothing.
        draw(ann, LINE);
        assertThat(linesBy(ben, ann)).hasSize(1);
    }

    @Test
    void playersDrawOnlyOnTheShownMap_andOnlyWhileTheyMay() throws Exception {
        CampaignMap other = map("Secret");
        em.flush();
        String url = base() + "/maps/" + other.getPublicId() + "/drawings";
        ok(gm, post(url), body(LINE));
        assertThat(eventsTo(ann)).isEmpty();
        status(404, ann, get(url), null);
        status(404, ann, post(url), body(LINE));

        draw(ann, LINE);
        status(403, ann, put(base() + "/players-draw"), "{'allowed': false}");
        ok(gm, put(base() + "/players-draw"), "{'allowed': false}");
        assertThat(state(ann, "$.playersDraw")).isEqualTo(false);
        status(403, ann, post(url("")), body(LINE));
        draw(gm, LINE);
        ok(ann, post(url("/erase")), CUT);
        assertThat(linesBy(gm, ann)).hasSize(2);
    }

    @Test
    void nonsense_isRefused() throws Exception {
        for (String bad : List.of("'lines': []", "'lines': [[0.5]]", "'lines': [[0.5, 0.5, 0.1]]", "'lines': [[0.5, 1.5]]", "'text': '  ', 'x': 0.5, 'y': 0.5",
                "'text': 'Here'", "'fill': [[0.1, 0.1, 0.2, 0.2]]", "'lines': [[null, 0.5]]", "'lines': [[" + "0.5, ".repeat(2001) + "0.5]]")) {
            status(400, ann, post(url("")), body(bad));
        }
        status(400, ann, post(url("")), body(LINE).replace("#ff0000", "red"));
        status(400, ann, post(url("/erase")), "{'points': [0.5], 'radius': 0.1}");
    }

    // --- Helpers ---

    private void draw(User who, String what) throws Exception {
        ok(who, post(url("")), body(what));
    }

    private static String body(String what) {
        return "{'color': '#ff0000', 'size': 0.004, " + what + "}";
    }

    private void reveal(boolean reveal, double left, double right) throws Exception {
        ok(gm, post(mapUrl() + "/fog/paint"), "{'reveal': %s, 'shape': 'RECTANGLE', 'points': [{'x': %s, 'y': 0}, {'x': %s, 'y': 1}]}".formatted(reveal, left, right));
    }

    private List<List<Double>> lines(User reader) throws Exception {
        return JsonPath.read(ok(reader, get(url("")), null), "$.drawings[*].lines[*]");
    }

    private List<List<Double>> linesBy(User reader, User author) throws Exception {
        return JsonPath.read(ok(reader, get(url("")), null), "$.drawings[?(@.username == '" + author.getUsername() + "')].lines[*]");
    }

    private Object state(User reader, String path) throws Exception {
        return JsonPath.read(ok(reader, get(url("")), null), path);
    }

    private List<LiveEvent> eventsTo(User user) {
        return events.stream(LiveDelivery.class)
                .filter(delivery -> delivery.usernames().contains(user.getUsername()) && delivery.event().type() == LiveEvent.Type.DRAWINGS_CHANGED)
                .map(LiveDelivery::event).toList();
    }

    private String ok(User who, MockHttpServletRequestBuilder request, String body) throws Exception {
        MockHttpServletResponse response = send(who, request, body);
        assertThat(response.getStatus()).as(response.getContentAsString()).isBetween(200, 299);
        return response.getContentAsString();
    }

    private void status(int expected, User who, MockHttpServletRequestBuilder request, String body) throws Exception {
        assertThat(send(who, request, body).getStatus()).as(body).isEqualTo(expected);
    }

    private MockHttpServletResponse send(User who, MockHttpServletRequestBuilder request, String body) throws Exception {
        request.header("Authorization", "Bearer " + jwtService.generateToken(who.getUsername()));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'));
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId();
    }

    private String mapUrl() {
        return base() + "/maps/" + map.getPublicId();
    }

    private String url(String path) {
        return mapUrl() + "/drawings" + path;
    }

    private CampaignMap map(String name) {
        CampaignMap made = new CampaignMap();
        made.setCampaign(campaign);
        made.setName(name);
        made.setStorageKey("drawing-test-" + System.nanoTime());
        made.setContentType("image/png");
        made.setSizeBytes(1);
        made.setWidth(1000);
        made.setHeight(500);
        made.setCreatedBy(gm);
        em.persist(made);
        return made;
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
