package com.seanfulton.MythKeeper.campaign.handout;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;
import com.seanfulton.MythKeeper.campaign.handout.service.HandoutService;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * Handouts over HTTP and against PostgreSQL: who may make, show and read them, every way a player could
 * learn of one they don't have, and when the files go. Rolled back, which also deletes the files.
 */
@SpringBootTest(properties = "app.storage.dir=target/test-uploads")
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class HandoutApiTest {

    private static final String EVERYONE = "{\"everyone\": true}";
    private static final String NOBODY = "{\"everyone\": false, \"usernames\": []}";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private ApplicationEvents events;

    private byte[] png;
    private User gm;
    private User dm;
    private User alice;
    private User bob;
    private Campaign campaign;

    @BeforeEach
    void setUp() throws Exception {
        png = png(4, 4);
        gm = user("gm");
        dm = user("dm");
        alice = user("alice");
        bob = user("bob");
        campaign = campaign();
        member(campaign, gm, CampaignRole.OWNER);
        member(campaign, dm, CampaignRole.DM);
        member(campaign, alice, CampaignRole.PLAYER);
        member(campaign, bob, CampaignRole.PLAYER);
    }

    // --- Making and changing ---

    @Test
    void onlyGms_makeChangeShowAndDelete() throws Exception {
        Handout letter = letter();
        show(letter, EVERYONE); // even one the player has

        write(alice, HttpMethod.POST, base(), "Mine", "Text", null).andExpect(status().isForbidden());
        write(alice, HttpMethod.PUT, url(letter), "Mine", "Text", null).andExpect(status().isForbidden());
        send(alice, put(url(letter) + "/readers"), NOBODY).andExpect(status().isForbidden());
        mvc.perform(as(alice, post(url(letter) + "/show-again"))).andExpect(status().isForbidden());
        mvc.perform(as(alice, delete(url(letter)))).andExpect(status().isForbidden());

        write(dm, HttpMethod.PUT, url(letter), "Changed", "Text", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Changed"));
        mvc.perform(as(dm, delete(url(letter)))).andExpect(status().isNoContent());
    }

    @Test
    void aHandout_needsATitle_andATextOrAPicture() throws Exception {
        write(gm, HttpMethod.POST, base(), "  ", "Text", null).andExpect(status().isBadRequest());
        write(gm, HttpMethod.POST, base(), null, "Text", null).andExpect(status().isBadRequest());
        write(gm, HttpMethod.POST, base(), "Letter", "  ", null).andExpect(status().isBadRequest());
        write(gm, HttpMethod.POST, base(), "x".repeat(HandoutService.MAX_TITLE + 1), "Text", null).andExpect(status().isBadRequest());
        write(gm, HttpMethod.POST, base(), "Letter", "x".repeat(HandoutService.MAX_BODY + 1), null).andExpect(status().isBadRequest());

        write(gm, HttpMethod.POST, base(), " Letter ", "Dear é,\r\n\r\ncome.\r\n", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Letter"))
                .andExpect(jsonPath("$.body").value("Dear é,\n\ncome."))
                .andExpect(jsonPath("$.imageId").value(nullValue()))
                .andExpect(jsonPath("$.everyone").value(false))
                .andExpect(jsonPath("$.shownAt").value(nullValue()))
                .andExpect(jsonPath("$.shownTo").isEmpty());
        write(gm, HttpMethod.POST, base(), "Poster", null, png).andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageId").isNotEmpty())
                .andExpect(jsonPath("$.body").value(nullValue()));
    }

    @Test
    void onlyRealImages_areTaken() throws Exception {
        for (byte[] bad : List.of("<svg onload=alert(1)>            ".getBytes(), new byte[0], png(4097, 2),
                Arrays.copyOf(png, HandoutService.MAX_BYTES + 1))) {
            write(gm, HttpMethod.POST, base(), "Poster", "Text", bad).andExpect(status().isBadRequest());
        }
        write(gm, HttpMethod.POST, base(), "Poster", null, png(4096, 2)).andExpect(status().isCreated());
    }

    @Test
    void changingIt_keepsReplacesOrRemovesThePicture() throws Exception {
        Handout poster = poster();
        String firstId = poster.getImageId();
        String firstKey = poster.getImageKey();
        write(gm, HttpMethod.PUT, url(poster), "Wanted", "Reward", null).andExpect(jsonPath("$.imageId").value(firstId));
        assertTrue(deletedFiles().isEmpty());

        write(gm, HttpMethod.PUT, url(poster), "Wanted", "Reward", png).andExpect(status().isOk());
        String secondKey = poster.getImageKey();
        assertNotEquals(firstId, poster.getImageId());
        assertEquals(List.of(firstKey), deletedFiles());
        image(gm, poster, firstId).andExpect(status().isNotFound());

        mvc.perform(as(gm, form(HttpMethod.PUT, url(poster), "Wanted", null, null).param("removeImage", "true")))
                .andExpect(status().isBadRequest()); // nothing would be left
        mvc.perform(as(gm, form(HttpMethod.PUT, url(poster), "Wanted", "Reward", null).param("removeImage", "true")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imageId").value(nullValue()));
        assertEquals(List.of(firstKey, secondKey), deletedFiles());
    }

    // --- Who has it ---

    @Test
    void onesNotShownYet_areSecret() throws Exception {
        Handout poster = poster();
        assertLooksMissing(alice, poster);
        for (User reader : List.of(gm, dm)) {
            mvc.perform(as(reader, get(base()))).andExpect(jsonPath("$[0].title").value("Wanted"));
            image(reader, poster, poster.getImageId()).andExpect(status().isOk());
        }
        assertTrue(eventsTo(alice).isEmpty() && eventsTo(bob).isEmpty());
        assertEquals(List.of(Type.HANDOUTS_CHANGED), typesTo(dm));
    }

    @Test
    void shownToEveryone_theyHaveIt_andSoDoesWhoJoinsLater() throws Exception {
        Handout poster = poster();
        events.clear();
        show(poster, EVERYONE).andExpect(jsonPath("$.everyone").value(true)).andExpect(jsonPath("$.shownAt").isNotEmpty());

        for (User player : List.of(alice, bob)) {
            assertEquals(List.of(Type.HANDOUT_SHOWN), typesTo(player));
            assertEquals(poster.getPublicId(), eventsTo(player).getFirst().handoutId());
            mvc.perform(as(player, get(url(poster)))).andExpect(status().isOk());
        }
        assertEquals(List.of(Type.HANDOUTS_CHANGED), typesTo(gm), "it doesn't open for GMs");

        User late = user("late");
        mvc.perform(as(late, get(url(poster)))).andExpect(status().isNotFound());
        member(campaign, late, CampaignRole.PLAYER);
        image(late, poster, poster.getImageId()).andExpect(status().isOk());
    }

    @Test
    void shownToOnePlayer_theOtherLearnsNothing() throws Exception {
        Handout poster = poster();
        events.clear();
        show(poster, only(alice)).andExpect(jsonPath("$.shownTo[*].username", contains(alice.getUsername())));

        assertLooksMissing(bob, poster);
        assertTrue(eventsTo(bob).isEmpty());
        assertEquals(List.of(Type.HANDOUT_SHOWN), typesTo(alice));
        image(alice, poster, poster.getImageId()).andExpect(status().isOk());

        // Nor when it changes, is shown again, taken back or deleted.
        write(gm, HttpMethod.PUT, url(poster), "Wanted", "Reward", null).andExpect(status().isOk());
        mvc.perform(as(gm, post(url(poster) + "/show-again"))).andExpect(status().isNoContent());
        assertEquals(List.of(Type.HANDOUT_SHOWN, Type.HANDOUTS_CHANGED, Type.HANDOUT_SHOWN), typesTo(alice));
        show(poster, NOBODY);
        show(poster, only(alice));
        mvc.perform(as(gm, delete(url(poster)))).andExpect(status().isNoContent());
        assertTrue(eventsTo(bob).isEmpty());
        assertTrue(events.stream(LiveDelivery.class).noneMatch(LiveDelivery::toTable));
    }

    @Test
    void aPlayer_isNotToldWhoElseHasIt_orWhenItWasMade() throws Exception {
        Handout poster = poster();
        show(poster, only(alice, bob));
        String answer = mvc.perform(as(alice, get(base()))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].everyone").value(false))
                .andExpect(jsonPath("$[0].shownAt").isNotEmpty())
                .andExpect(jsonPath("$[0].shownTo").value(nullValue()))
                .andExpect(jsonPath("$[0].createdAt").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        assertFalse(answer.contains(bob.getUsername()), answer);
    }

    @Test
    void takenBack_itIsGone() throws Exception {
        Handout poster = poster();
        show(poster, EVERYONE);
        events.clear();

        show(poster, only(alice));
        assertLooksMissing(bob, poster);
        assertEquals(List.of(Type.HANDOUTS_CHANGED), typesTo(bob));
        assertEquals(List.of(Type.HANDOUTS_CHANGED), typesTo(alice), "she had it already, so it doesn't open again");

        show(poster, NOBODY).andExpect(jsonPath("$.shownAt").value(nullValue()));
        assertLooksMissing(alice, poster);
        mvc.perform(as(gm, post(url(poster) + "/show-again"))).andExpect(status().isConflict());
    }

    @Test
    void aWiderCircle_opensItOnlyForTheNewOnes() throws Exception {
        Handout poster = poster();
        show(poster, only(alice));
        events.clear();
        show(poster, EVERYONE);
        assertEquals(List.of(Type.HANDOUTS_CHANGED), typesTo(alice));
        assertEquals(List.of(Type.HANDOUT_SHOWN), typesTo(bob));
    }

    @Test
    void itIsShownOnlyToPlayersOfTheCampaign() throws Exception {
        Handout poster = poster();
        for (User wrong : List.of(gm, dm, user("stranger"))) {
            show(poster, only(alice, wrong), 400);
        }
        assertLooksMissing(alice, poster);
        send(gm, put(url(poster) + "/readers"), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void whoLeaves_losesIt_alsoAfterJoiningAgain() throws Exception {
        Handout poster = poster();
        show(poster, only(alice));
        em.flush();
        em.clear();

        mvc.perform(as(gm, delete("/api/v1/campaigns/" + campaign.getPublicId() + "/members/" + alice.getUsername())))
                .andExpect(status().is2xxSuccessful());
        em.flush();
        em.clear();
        mvc.perform(as(alice, get(url(poster)))).andExpect(status().isNotFound());
        mvc.perform(as(gm, get(url(poster)))).andExpect(status().isOk()).andExpect(jsonPath("$.shownTo").isEmpty());

        member(campaign, alice, CampaignRole.PLAYER);
        assertLooksMissing(alice, em.find(Handout.class, poster.getId()));
    }

    @Test
    void anotherCampaignsHandout_isMissing_evenForItsGm() throws Exception {
        Handout poster = poster();
        show(poster, EVERYONE);
        Campaign other = campaign();
        member(other, bob, CampaignRole.DM);
        String url = "/api/v1/campaigns/" + other.getPublicId() + "/handouts/" + poster.getPublicId();
        mvc.perform(as(bob, get(url))).andExpect(status().isNotFound());
        mvc.perform(as(bob, get(url + "/image/" + poster.getImageId()))).andExpect(status().isNotFound());
        mvc.perform(as(bob, delete(url))).andExpect(status().isNotFound());
        mvc.perform(as(bob, get("/api/v1/campaigns/" + other.getPublicId() + "/handouts"))).andExpect(jsonPath("$").isEmpty());
    }

    // --- The picture ---

    @Test
    void thePicture_comesWithoutItsFileNameOrStorageKey() throws Exception {
        String answer = write(gm, HttpMethod.POST, base(), "Wanted", null, png).andReturn().getResponse().getContentAsString();
        Handout poster = newest();
        assertFalse(answer.contains("secret-name") || answer.contains(poster.getImageKey()) || answer.contains("Key"), answer);

        show(poster, EVERYONE);
        image(alice, poster, poster.getImageId()).andExpect(status().isOk())
                .andExpect(content().bytes(png))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Content-Disposition", containsString("handout.png")))
                .andExpect(header().string("Cache-Control", containsString("private")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get(url(poster) + "/image/" + poster.getImageId())).andExpect(status().is4xxClientError());
    }

    @Test
    void thePicture_goesWithTheHandout_orTheCampaign() throws Exception {
        Handout poster = poster();
        mvc.perform(as(gm, delete(url(poster)))).andExpect(status().isNoContent());
        assertEquals(List.of(poster.getImageKey()), deletedFiles());

        Handout second = poster();
        show(second, only(alice));
        assertTrue(second.getImageKey().startsWith("campaigns/" + campaign.getId() + "/"));
        em.flush();
        em.clear();
        mvc.perform(as(gm, delete("/api/v1/campaigns/" + campaign.getPublicId()))).andExpect(status().is2xxSuccessful());
        assertEquals(0L, em.createQuery("select count(r) from HandoutReader r where r.handout.id = :id")
                .setParameter("id", second.getId()).getSingleResult());
    }

    // --- Helpers ---

    /** For this player everything about it reads exactly like a handout that doesn't exist. */
    private void assertLooksMissing(User player, Handout handout) throws Exception {
        String missing = base() + "/aaaaaaaaaaaa";
        String image = "/image/" + (handout.getImageId() == null ? "bbbbbbbbbbbb" : handout.getImageId());
        for (String path : List.of("", image)) {
            assertEquals(notFound(player, missing + path), notFound(player, url(handout) + path));
        }
        mvc.perform(as(player, get(base()))).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    private String notFound(User player, String url) throws Exception {
        return mvc.perform(as(player, get(url))).andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"message\":\"([^\"]*)\".*", "$1");
    }

    private Handout letter() throws Exception {
        write(gm, HttpMethod.POST, base(), "Letter", "Come alone.", null).andExpect(status().isCreated());
        return newest();
    }

    private Handout poster() throws Exception {
        write(gm, HttpMethod.POST, base(), "Wanted", null, png).andExpect(status().isCreated());
        return newest();
    }

    private Handout newest() {
        return em.createQuery("select h from Handout h where h.campaign = :campaign order by h.id desc", Handout.class)
                .setParameter("campaign", campaign).setMaxResults(1).getSingleResult();
    }

    private ResultActions show(Handout handout, String json) throws Exception {
        return show(handout, json, 200);
    }

    private ResultActions show(Handout handout, String json, int status) throws Exception {
        return send(gm, put(url(handout) + "/readers"), json).andExpect(status().is(status));
    }

    private static String only(User... players) {
        return "{\"everyone\": false, \"usernames\": ["
                + Stream.of(players).map(player -> "\"" + player.getUsername() + "\"").collect(Collectors.joining(",")) + "]}";
    }

    private ResultActions write(User user, HttpMethod method, String url, String title, String body, byte[] picture) throws Exception {
        return mvc.perform(as(user, form(method, url, title, body, picture)));
    }

    private static MockMultipartHttpServletRequestBuilder form(HttpMethod method, String url, String title, String body, byte[] picture) {
        MockMultipartHttpServletRequestBuilder request = multipart(method, url);
        if (title != null) {
            request.param("title", title);
        }
        if (body != null) {
            request.param("body", body);
        }
        if (picture != null) {
            request.file(new MockMultipartFile("file", "secret-name.png", "image/png", picture));
        }
        return request;
    }

    private ResultActions image(User user, Handout handout, String imageId) throws Exception {
        return mvc.perform(as(user, get(url(handout) + "/image/" + imageId)));
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(json)));
    }

    private <B extends AbstractMockHttpServletRequestBuilder<B>> B as(User user, B request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
    }

    private List<String> deletedFiles() {
        return events.stream(StoredFileCleanup.class).filter(cleanup -> !cleanup.onRollback() && cleanup.key() != null)
                .map(StoredFileCleanup::key).toList();
    }

    private List<LiveEvent> eventsTo(User user) {
        return events.stream(LiveDelivery.class)
                .filter(delivery -> delivery.toTable() || delivery.usernames().contains(user.getUsername()))
                .map(LiveDelivery::event).toList();
    }

    private List<Type> typesTo(User user) {
        return eventsTo(user).stream().map(LiveEvent::type).toList();
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/handouts";
    }

    private String url(Handout handout) {
        return base() + "/" + handout.getPublicId();
    }

    private Campaign campaign() {
        Campaign created = new Campaign();
        created.setName("Handouts");
        created.setOwner(gm);
        em.persist(created);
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

    private static byte[] png(int width, int height) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
}
