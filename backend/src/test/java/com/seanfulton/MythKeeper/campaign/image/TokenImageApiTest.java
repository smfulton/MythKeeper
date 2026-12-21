package com.seanfulton.MythKeeper.campaign.image;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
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
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.sheet.repository.SheetTemplateRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent.Type;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.dto.MapTokenResponse;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.common.storage.StoredFileCleanup;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/**
 * Token pictures over HTTP and against PostgreSQL: who may set and load one, every way a player could
 * learn of one they may not see, and when the files go. Rolled back, which also deletes the files.
 */
@SpringBootTest(properties = "app.storage.dir=target/test-uploads")
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class TokenImageApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager em;
    @Autowired private JwtService jwtService;
    @Autowired private SheetTemplateRepository templates;
    @Autowired private TokenImageService service;
    @Autowired private ApplicationEvents events;

    private byte[] png;
    private User gm;
    private User player;
    private User other;
    private Campaign campaign;
    private CampaignMap map;
    private PlayerCharacter hero;
    private Npc npc;
    private MapToken heroToken;
    private MapToken npcToken;
    private MapToken goblin1;
    private MapToken goblin2;

    @BeforeEach
    void setUp() throws Exception {
        png = png(4, 4);
        gm = user("gm");
        player = user("player");
        other = user("other");
        campaign = new Campaign();
        campaign.setName("Pictures");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(player, CampaignRole.PLAYER);
        member(other, CampaignRole.PLAYER);

        hero = new PlayerCharacter();
        hero.setCampaign(campaign);
        hero.setName("Nyx");
        hero.setSheetTemplate(templates.findByTemplateKey("basic").orElseThrow());
        hero.changeOwner(player);
        em.persist(hero);
        npc = new Npc();
        npc.setCampaign(campaign);
        npc.setName("Strahd");
        npc.setVisibility(Visibility.GM_ONLY);
        em.persist(npc);

        map = new CampaignMap();
        map.setCampaign(campaign);
        map.setName("Cave");
        map.setStorageKey("image-test-" + System.nanoTime());
        map.setContentType("image/png");
        map.setSizeBytes(1);
        map.setWidth(1000);
        map.setHeight(500);
        map.setCreatedBy(gm);
        map.setNextPcNumber(2);
        map.setNextNpcNumber(2);
        map.setNextEnemyNumber(3);
        em.persist(map);
        heroToken = token(TokenKind.PC, 1);
        heroToken.setCharacter(hero);
        em.persist(heroToken);
        npcToken = token(TokenKind.NPC, 1);
        npcToken.setNpc(npc);
        em.persist(npcToken);
        goblin1 = enemy(1);
        goblin2 = enemy(2);
        em.flush();

        send(gm, post(base() + "/live"), "{}").andExpect(status().isCreated());
        show(true);
        events.clear();
    }

    // --- Who may set one ---

    @Test
    void aCharactersPicture_isForItsPlayerAndGms() throws Exception {
        upload(other, heroUrl()).andExpect(status().isForbidden());
        upload(player, heroUrl()).andExpect(status().isOk()).andExpect(jsonPath("$.imageId").isNotEmpty());
        upload(gm, heroUrl()).andExpect(status().isOk());
        mvc.perform(as(other, delete(heroUrl() + "/image"))).andExpect(status().isForbidden());
        mvc.perform(as(player, delete(heroUrl() + "/image"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").value(nullValue()));
    }

    @Test
    void npcsAndEnemies_getTheirsFromGms() throws Exception {
        upload(player, npcUrl()).andExpect(status().isForbidden());
        mvc.perform(as(player, delete(npcUrl() + "/image"))).andExpect(status().isForbidden());
        uploadToEnemies(player, png, goblin1).andExpect(status().isForbidden());
        mvc.perform(as(player, delete(tokensUrl() + "/image").param("tokenIds", goblin1.getPublicId()))).andExpect(status().isForbidden());

        upload(gm, npcUrl()).andExpect(status().isOk()).andExpect(jsonPath("$.imageId").isNotEmpty());
        uploadToEnemies(gm, png, goblin1, goblin2).andExpect(status().isOk());
        assertNotNull(goblin1.getImage());
        assertEquals(goblin1.getImage(), goblin2.getImage(), "they share one file");
    }

    @Test
    void aCharactersOrNpcsToken_hasNoPictureOfItsOwn() throws Exception {
        uploadToEnemies(gm, png, goblin1, heroToken).andExpect(status().isBadRequest());
        uploadToEnemies(gm, png, npcToken).andExpect(status().isBadRequest());
        assertNull(goblin1.getImage());
    }

    @Test
    void onlySmallRealImages_areTaken() throws Exception {
        for (byte[] bad : List.of("<svg onload=alert(1)>            ".getBytes(), new byte[0], png(1025, 2),
                Arrays.copyOf(png, TokenImageService.MAX_BYTES + 1))) {
            upload(player, heroUrl(), bad).andExpect(status().isBadRequest());
        }
        assertNull(hero.getImage());
        upload(player, heroUrl(), png(1024, 1024)).andExpect(status().isOk());
    }

    // --- Who may load one ---

    @Test
    void thePicture_comesWithoutItsFileNameOrStorageKey() throws Exception {
        String answer = upload(player, heroUrl()).andReturn().getResponse().getContentAsString();
        String key = hero.getImage().getStorageKey();
        assertFalse(answer.contains("secret-name") || answer.contains(key) || answer.contains("storage"), answer);

        for (String url : List.of(heroUrl(), tokenUrl(heroToken))) {
            load(other, url, hero.getImage()).andExpect(status().isOk())
                    .andExpect(content().bytes(png))
                    .andExpect(content().contentType(MediaType.IMAGE_PNG))
                    .andExpect(header().string("Content-Disposition", containsString("token.png")))
                    .andExpect(header().string("Cache-Control", containsString("private")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        }
        mvc.perform(get(heroUrl() + "/image/" + hero.getImage().getPublicId())).andExpect(status().is4xxClientError());
        load(user("stranger"), heroUrl(), hero.getImage()).andExpect(status().isNotFound());
    }

    @Test
    void aHiddenToken_keepsItsPictureSecret() throws Exception {
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        load(player, tokenUrl(goblin1), goblin1.getImage()).andExpect(status().isOk());

        goblin1.setHidden(true);
        assertLooksMissing(goblin1);
        load(gm, tokenUrl(goblin1), goblin1.getImage()).andExpect(status().isOk());

        events.clear();
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        assertTrue(eventsTo(player).isEmpty(), "a new picture of a hidden token is no news for players");
        assertEquals(1, eventsTo(gm).size());
    }

    @Test
    void aTokenInTheFog_keepsItsPictureSecret_exceptFromItsPlayer() throws Exception {
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        upload(player, heroUrl()).andExpect(status().isOk());
        map.setFogEnabled(true); // nothing revealed

        assertLooksMissing(goblin1);
        load(player, tokenUrl(heroToken), hero.getImage()).andExpect(status().isOk());
        load(other, tokenUrl(heroToken), hero.getImage()).andExpect(status().isNotFound());

        events.clear();
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        assertTrue(eventsTo(player).isEmpty());
    }

    @Test
    void aMapThatIsntShown_keepsItsPicturesSecret() throws Exception {
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        show(false);

        String shown = load(player, tokenUrl(goblin1), goblin1.getImage()).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missing = mvc.perform(as(player, get(base() + "/maps/aaaaaaaaaaaa/tokens/" + goblin1.getPublicId()
                        + "/image/" + goblin1.getImage().getPublicId()))).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        assertEquals(message(missing), message(shown));
        load(gm, tokenUrl(goblin1), goblin1.getImage()).andExpect(status().isOk());

        events.clear();
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        assertTrue(eventsTo(player).isEmpty());
    }

    @Test
    void aGmOnlyNpc_keepsItsPictureSecret_untilItsTokenIsSeen() throws Exception {
        npcToken.setHidden(true);
        upload(gm, npcUrl()).andExpect(status().isOk());
        assertTrue(eventsTo(player).isEmpty());

        load(player, npcUrl(), npc.getImage()).andExpect(status().isNotFound());
        assertLooksMissing(npcToken);
        mvc.perform(as(player, get(base() + "/npcs"))).andExpect(jsonPath("$").isEmpty());

        // The GM shows its token: the picture is on the table, but the NPC itself stays secret.
        npcToken.setHidden(false);
        load(player, tokenUrl(npcToken), npc.getImage()).andExpect(status().isOk());
        load(player, npcUrl(), npc.getImage()).andExpect(status().isNotFound());

        npc.setVisibility(Visibility.PUBLIC);
        load(player, npcUrl(), npc.getImage()).andExpect(status().isOk());
    }

    @Test
    void onesPicture_cantBeLoadedThroughAnother() throws Exception {
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        goblin1.setHidden(true);
        upload(gm, npcUrl()).andExpect(status().isOk());
        npcToken.setHidden(true);
        upload(player, heroUrl()).andExpect(status().isOk());

        for (String url : List.of(heroUrl(), tokenUrl(heroToken), tokenUrl(goblin2))) {
            load(player, url, goblin1.getImage()).andExpect(status().isNotFound());
            load(player, url, npc.getImage()).andExpect(status().isNotFound());
        }
    }

    // --- Pages learn of it ---

    @Test
    void newAndRemovedPictures_reachTheTable() throws Exception {
        long version = heroToken.getVersion();
        upload(player, heroUrl()).andExpect(status().isOk());
        MapTokenResponse sent = lastToken(other);
        assertEquals(hero.getImage().getPublicId(), sent.imageId());
        assertTrue(sent.version() > version);

        upload(gm, npcUrl()).andExpect(status().isOk());
        assertEquals(npc.getImage().getPublicId(), lastToken(player).imageId());

        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        assertEquals(goblin1.getImage().getPublicId(), lastToken(player).imageId());
        mvc.perform(as(gm, delete(tokensUrl() + "/image").param("tokenIds", goblin1.getPublicId()))).andExpect(status().isOk());
        assertNull(lastToken(player).imageId());

        mvc.perform(as(player, delete(heroUrl() + "/image"))).andExpect(status().isOk());
        assertNull(lastToken(other).imageId());
    }

    @Test
    void aRevealedToken_bringsItsPicture() throws Exception {
        goblin1.setHidden(true);
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        send(gm, patch(tokenUrl(goblin1)), "{'hidden': false}").andExpect(status().isOk());

        LiveEvent added = eventsTo(player).getLast();
        assertEquals(Type.TOKEN_ADDED, added.type());
        assertEquals(goblin1.getImage().getPublicId(), added.tokens().getFirst().imageId());
    }

    // --- When files go ---

    @Test
    void aCharactersOldPicture_isDeletedWhenReplacedOrRemoved_andWithTheCharacter() throws Exception {
        upload(player, heroUrl()).andExpect(status().isOk());
        TokenImage first = hero.getImage();
        upload(player, heroUrl()).andExpect(status().isOk());
        TokenImage second = hero.getImage();
        assertNotEquals(first.getPublicId(), second.getPublicId());
        assertEquals(List.of(first.getStorageKey()), deletedFiles());
        load(player, heroUrl(), first).andExpect(status().isNotFound());

        mvc.perform(as(gm, delete(heroUrl()))).andExpect(status().is2xxSuccessful());
        assertEquals(List.of(first.getStorageKey(), second.getStorageKey()), deletedFiles());
    }

    @Test
    void anNpcsPicture_goesWithTheNpc_butNotWithItsToken() throws Exception {
        upload(gm, npcUrl()).andExpect(status().isOk());
        TokenImage image = npc.getImage();
        mvc.perform(as(gm, delete(tokenUrl(npcToken)))).andExpect(status().isNoContent());
        assertTrue(deletedFiles().isEmpty());
        assertNull(image.getReleasedAt());

        // Kept a day with the NPC in Recently deleted, then gone.
        mvc.perform(as(gm, delete(npcUrl()))).andExpect(status().isNoContent());
        assertNotNull(image.getReleasedAt());
        assertTrue(deletedFiles().isEmpty());
        image.setReleasedAt(Instant.now().minus(TokenImageService.KEPT_FOR_UNDO).minusSeconds(60));
        service.deleteReleased();
        assertEquals(List.of(image.getStorageKey()), deletedFiles());
    }

    @Test
    void anEnemyBroughtBack_hasItsPictureAgain() throws Exception {
        uploadToEnemies(gm, png, goblin1, goblin2).andExpect(status().isOk());
        TokenImage image = goblin1.getImage();
        mvc.perform(as(gm, delete(tokenUrl(goblin1)))).andExpect(status().isNoContent());
        assertNull(image.getReleasedAt(), "the other goblin still has it");
        mvc.perform(as(gm, delete(tokenUrl(goblin2)))).andExpect(status().isNoContent());
        assertNotNull(image.getReleasedAt());
        service.deleteReleased();
        assertTrue(deletedFiles().isEmpty(), "too soon");

        restore(1, image.getPublicId()).andExpect(status().isCreated()).andExpect(jsonPath("$.imageId").value(image.getPublicId()));
        assertNull(image.getReleasedAt());
    }

    @Test
    void aPictureNobodyBroughtBack_isDeletedAfterADay_andTheUndoStillWorks() throws Exception {
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        TokenImage image = goblin1.getImage();
        mvc.perform(as(gm, delete(tokensUrl()))).andExpect(status().isNoContent()); // clear the map
        assertNotNull(image.getReleasedAt());
        image.setReleasedAt(Instant.now().minus(TokenImageService.KEPT_FOR_UNDO).minusSeconds(60));
        map.setNextEnemyNumber(2);

        service.deleteReleased();
        assertEquals(List.of(image.getStorageKey()), deletedFiles());
        restore(1, image.getPublicId()).andExpect(status().isCreated()).andExpect(jsonPath("$.imageId").value(nullValue()));
    }

    @Test
    void enemiesPictures_goWithTheirMap() throws Exception {
        uploadToEnemies(gm, png, goblin1, goblin2).andExpect(status().isOk());
        upload(player, heroUrl()).andExpect(status().isOk());
        String key = goblin1.getImage().getStorageKey();
        em.flush();
        em.clear();

        mvc.perform(as(gm, delete(mapUrl()))).andExpect(status().isNoContent());
        assertEquals(List.of(key, map.getStorageKey()), deletedFiles().stream().sorted().toList());
        assertNotNull(em.find(PlayerCharacter.class, hero.getId()).getImage());
    }

    @Test
    void everyPicture_goesWithTheCampaign() throws Exception {
        uploadToEnemies(gm, png, goblin1).andExpect(status().isOk());
        upload(gm, npcUrl()).andExpect(status().isOk());
        String folder = "campaigns/" + campaign.getId() + "/";
        assertTrue(Stream.of(goblin1.getImage(), npc.getImage()).allMatch(image -> image.getStorageKey().startsWith(folder)));

        mvc.perform(as(gm, delete(base()))).andExpect(status().is2xxSuccessful());
        assertTrue(events.stream(StoredFileCleanup.class).anyMatch(cleanup -> folder.equals(cleanup.prefix())));
    }

    // --- Helpers ---

    /** For a player, the token's picture reads exactly like that of a token that doesn't exist. */
    private void assertLooksMissing(MapToken which) throws Exception {
        String secret = load(player, tokenUrl(which), which.picture()).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missing = mvc.perform(as(player, get(tokensUrl() + "/aaaaaaaaaaaa/image/" + which.picture().getPublicId())))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        assertEquals(message(missing), message(secret));
        String list = mvc.perform(as(player, get(tokensUrl()))).andReturn().getResponse().getContentAsString();
        assertFalse(list.contains(which.picture().getPublicId()), list);
    }

    private static String message(String json) {
        return json.replaceAll(".*\"message\":\"([^\"]*)\".*", "$1");
    }

    private ResultActions upload(User user, String url) throws Exception {
        return upload(user, url, png);
    }

    private ResultActions upload(User user, String url, byte[] data) throws Exception {
        return mvc.perform(as(user, multipart(HttpMethod.PUT, url + "/image").file(file(data))));
    }

    private ResultActions uploadToEnemies(User user, byte[] data, MapToken... which) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(HttpMethod.PUT, tokensUrl() + "/image").file(file(data));
        for (MapToken token : which) {
            request.param("tokenIds", token.getPublicId());
        }
        return mvc.perform(as(user, request));
    }

    private static MockMultipartFile file(byte[] data) {
        return new MockMultipartFile("file", "secret-name.png", "image/png", data);
    }

    private ResultActions load(User user, String url, TokenImage image) throws Exception {
        return mvc.perform(as(user, get(url + "/image/" + image.getPublicId())));
    }

    private ResultActions restore(int number, String imageId) throws Exception {
        return send(gm, post(tokensUrl() + "/restore"), "{'kind': 'ENEMY', 'number': " + number + ", 'name': 'Goblin', 'x': 0.5, 'y': 0.5,"
                + " 'creatureSize': 'SMALL', 'size': 1, 'rotation': 0, 'hidden': false, 'locked': false, 'imageId': '" + imageId + "'}");
    }

    private List<String> deletedFiles() {
        return events.stream(StoredFileCleanup.class).filter(cleanup -> !cleanup.onRollback() && cleanup.key() != null)
                .map(StoredFileCleanup::key).toList();
    }

    private List<LiveEvent> eventsTo(User user) {
        return events.stream(LiveDelivery.class)
                .filter(delivery -> !delivery.toTable() && delivery.usernames().contains(user.getUsername()))
                .map(LiveDelivery::event).toList();
    }

    private MapTokenResponse lastToken(User user) {
        LiveEvent event = eventsTo(user).getLast();
        assertEquals(Type.TOKEN_UPDATED, event.type());
        return event.tokens().getFirst();
    }

    private void show(boolean shown) throws Exception {
        send(gm, put(base() + "/live/map"), "{'mapId': " + (shown ? "'" + map.getPublicId() + "'" : "null") + "}").andExpect(status().isOk());
    }

    private String base() {
        return "/api/v1/campaigns/" + campaign.getPublicId();
    }

    private String heroUrl() {
        return base() + "/characters/" + hero.getPublicId();
    }

    private String npcUrl() {
        return base() + "/npcs/" + npc.getPublicId();
    }

    private String mapUrl() {
        return base() + "/maps/" + map.getPublicId();
    }

    private String tokensUrl() {
        return mapUrl() + "/tokens";
    }

    private String tokenUrl(MapToken which) {
        return tokensUrl() + "/" + which.getPublicId();
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(as(user, request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'))));
    }

    private <B extends AbstractMockHttpServletRequestBuilder<B>> B as(User user, B request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername()));
    }

    private static byte[] png(int width, int height) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    private MapToken enemy(int number) {
        MapToken created = token(TokenKind.ENEMY, number);
        created.setName("Goblin");
        em.persist(created);
        return created;
    }

    private MapToken token(TokenKind kind, int number) {
        MapToken created = new MapToken();
        created.setMap(map);
        created.setKind(kind);
        created.setNumber(number);
        created.setX(0.5);
        created.setY(0.5);
        return created;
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
