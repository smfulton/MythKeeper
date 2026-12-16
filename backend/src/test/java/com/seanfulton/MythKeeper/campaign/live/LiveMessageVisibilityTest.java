package com.seanfulton.MythKeeper.campaign.live;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveMessageRepository;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** Runs the message visibility query against PostgreSQL; data is rolled back. */
@SpringBootTest
@Transactional
class LiveMessageVisibilityTest {

    @Autowired
    private LiveMessageRepository repository;

    @Autowired
    private EntityManager em;

    private User gm;
    private User pip;
    private User wren;
    private LiveSession live;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        pip = user("pip");
        wren = user("wren");

        Campaign campaign = new Campaign();
        campaign.setName("Live Test");
        campaign.setOwner(gm);
        em.persist(campaign);

        GameSession log = new GameSession();
        log.setCampaign(campaign);
        log.setSessionNumber(1);
        log.setTitle("Session 1");
        em.persist(log);

        live = new LiveSession();
        live.setCampaign(campaign);
        live.setGameSession(log);
        em.persist(live);

        message(null, LiveMessageKind.SYSTEM, LiveAudience.TABLE, "system");
        message(pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "pip chat");
        message(pip, LiveMessageKind.ROLL, LiveAudience.GM, "pip gmroll");
        message(pip, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR, "pip private");
        message(gm, LiveMessageKind.DM_NOTE, LiveAudience.GM, "gm dmnote");
        message(gm, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR, "gm private");
        message(wren, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE, "wren pubnote");
        LiveMessage whisper = message(pip, LiveMessageKind.CHAT, LiveAudience.WHISPER, "pip whispers to wren");
        whisper.setRecipient(wren);
        em.flush();
    }

    @Test
    void gm_seesTableAndGmMessages_andOwnPrivateNotes_butNotPlayersPrivateNotesOrWhispers() {
        assertEquals(Set.of("system", "pip chat", "pip gmroll", "gm dmnote", "gm private", "wren pubnote"),
                visibleTo(gm, true));
    }

    @Test
    void player_seesTable_ownGmroll_andOwnPrivateNote_only() {
        assertEquals(Set.of("system", "pip chat", "pip gmroll", "pip private", "wren pubnote", "pip whispers to wren"),
                visibleTo(pip, false));
    }

    @Test
    void otherPlayer_seesTheTable_andWhispersToThem() {
        assertEquals(Set.of("system", "pip chat", "wren pubnote", "pip whispers to wren"), visibleTo(wren, false));
    }

    @Test
    void newestFirst_andLimited() {
        List<LiveMessage> page = repository.findVisible(live, gm, true, LiveAudience.TABLE, LiveAudience.GM,
                PageRequest.of(0, 2));
        assertEquals(List.of("wren pubnote", "gm private"), page.stream().map(LiveMessage::getText).toList());
        // (the whisper is newer, but the GM can't read it)
    }

    private Set<String> visibleTo(User user, boolean gmView) {
        return repository.findVisible(live, user, gmView, LiveAudience.TABLE, LiveAudience.GM, PageRequest.of(0, 100))
                .stream().map(LiveMessage::getText).collect(Collectors.toSet());
    }

    private User user(String name) {
        User user = new User();
        user.setUsername("live_" + name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        em.persist(user);
        return user;
    }

    private LiveMessage message(User author, LiveMessageKind kind, LiveAudience audience, String text) {
        LiveMessage message = new LiveMessage();
        message.setLiveSession(live);
        message.setAuthor(author);
        message.setKind(kind);
        message.setAudience(audience);
        message.setText(text);
        em.persist(message);
        return message;
    }
}
