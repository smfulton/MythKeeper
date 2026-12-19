package com.seanfulton.MythKeeper.campaign.live;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.service.JwtService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;

/** The chat log of a session log entry, over HTTP against PostgreSQL; data is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SessionChatApiTest {

    private static final String ROLL_DETAIL = """
            {"rolls": [{"expression": "1d20+5", "total": 17, "breakdown": "1d20 [12] + 5", "terms": [], "outcome": "Success"}]}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private JwtService jwtService;

    private User gm;
    private User dm;
    private User pip;
    private User wren;
    private User stranger;
    private Campaign campaign;
    private GameSession log;
    private LiveSession first;

    @BeforeEach
    void setUp() {
        gm = user("gm");
        dm = user("dm");
        pip = user("pip");
        wren = user("wren");
        stranger = user("stranger");

        campaign = new Campaign();
        campaign.setName("Chat log");
        campaign.setOwner(gm);
        em.persist(campaign);
        member(gm, CampaignRole.OWNER);
        member(dm, CampaignRole.DM);
        member(pip, CampaignRole.PLAYER);
        member(wren, CampaignRole.PLAYER);

        log = entry(1);
        first = live(log, true);
    }

    @Test
    void everyoneReadsOnlyWhatTheyCouldReadAtTheTable() throws Exception {
        message(first, pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "chat");
        message(first, pip, LiveMessageKind.ROLL, LiveAudience.GM, "pip gmroll");
        message(first, gm, LiveMessageKind.ROLL, LiveAudience.GM, "gm gmroll");
        message(first, pip, LiveMessageKind.ROLL, LiveAudience.AUTHOR, "pip selfroll");
        message(first, pip, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR, "pip note");
        message(first, gm, LiveMessageKind.DM_NOTE, LiveAudience.GM, "dmnote");
        message(first, wren, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE, "pubnote");
        message(first, pip, LiveMessageKind.CHAT, LiveAudience.WHISPER, "pip to wren").setRecipient(wren);

        chat(gm).andExpect(texts("chat", "pip gmroll", "gm gmroll", "dmnote", "pubnote"));
        chat(dm).andExpect(texts("chat", "pip gmroll", "gm gmroll", "dmnote", "pubnote"));
        chat(pip).andExpect(texts("chat", "pip gmroll", "pip selfroll", "pip note", "pubnote", "pip to wren"));
        chat(wren).andExpect(texts("chat", "pubnote", "pip to wren"));
        chat(stranger).andExpect(status().isNotFound());
    }

    @Test
    void severalLiveSessions_areOneLog_withoutOtherEntries() throws Exception {
        message(first, pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "evening one");
        LiveSession other = live(entry(2), true);
        message(other, pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "another entry");
        LiveSession running = live(log, false);
        message(running, wren, LiveMessageKind.CHAT, LiveAudience.TABLE, "evening two");

        chat(wren)
                .andExpect(texts("evening one", "evening two"))
                .andExpect(jsonPath("$.hasMore").value(false))
                .andExpect(jsonPath("$.liveSessions[*].id", contains(first.getPublicId(), running.getPublicId())))
                .andExpect(jsonPath("$.liveSessions[0].endedAt").isNotEmpty())
                .andExpect(jsonPath("$.liveSessions[1].endedAt").isEmpty())
                .andExpect(jsonPath("$.messages[1].liveSessionId").value(running.getPublicId()));
    }

    @Test
    void longLog_comesInPages_newestFirst() throws Exception {
        LiveMessage[] all = new LiveMessage[130];
        for (int i = 0; i < all.length; i++) {
            all[i] = message(first, pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "line " + i);
            // What a reader can't see must not count towards their page.
            message(first, pip, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR, "secret " + i);
        }

        chat(wren)
                .andExpect(jsonPath("$.messages", hasSize(100)))
                .andExpect(jsonPath("$.messages[0].text").value("line 30"))
                .andExpect(jsonPath("$.messages[99].text").value("line 129"))
                .andExpect(jsonPath("$.hasMore").value(true));
        call(wren, get(url(log) + "/messages").param("before", all[30].getPublicId()))
                .andExpect(jsonPath("$.messages", hasSize(30)))
                .andExpect(jsonPath("$.messages[0].text").value("line 0"))
                .andExpect(jsonPath("$.messages[29].text").value("line 29"))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void gmOnlyEntry_hidesItsChatFromPlayers() throws Exception {
        message(first, pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "chat");
        log.setVisibility(Visibility.GM_ONLY);

        chat(pip).andExpect(status().isNotFound());
        chat(gm).andExpect(texts("chat"));
    }

    @Test
    void entries_sayWhetherTheyWerePlayedLive() throws Exception {
        entry(2);
        call(pip, get("/api/v1/campaigns/" + campaign.getPublicId() + "/sessions"))
                .andExpect(jsonPath("$[*].playedLive", contains(false, true)));
    }

    @Test
    void savingAnEntry_keepsNotesAddedSinceTheFormOpened() throws Exception {
        log.setSummary("Arrived.");
        live(log, false);
        say(pip, "/pubnote Bought rope");
        say(gm, "/dmnote The rope is cursed");

        call(gm, put(url(log)).contentType(MediaType.APPLICATION_JSON).content("""
                {"title": "One", "summary": "Arrived in town.", "gmNotes": "Plan", "baseSummary": "Arrived.", "baseGmNotes": ""}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value("Arrived in town.\npip: Bought rope"))
                .andExpect(jsonPath("$.gmNotes").value("Plan\nThe rope is cursed"));

        // Nothing was added since: the edit replaces the text, so lines can still be removed.
        call(gm, put(url(log)).contentType(MediaType.APPLICATION_JSON).content("""
                {"title": "One", "summary": "Short.", "gmNotes": "", "baseSummary": "Arrived in town.\\npip: Bought rope",
                 "baseGmNotes": "Plan\\nThe rope is cursed"}
                """))
                .andExpect(jsonPath("$.summary").value("Short."))
                .andExpect(jsonPath("$.gmNotes").isEmpty());
    }

    @Test
    void sheetRolls_keepTheirDiceAndOutcome_andTheirAudience() throws Exception {
        LiveMessage roll = message(first, pip, LiveMessageKind.ROLL, LiveAudience.TABLE, "Stealth");
        roll.setSpeakerName("Pippin");
        roll.setRollDetail(ROLL_DETAIL);
        message(first, pip, LiveMessageKind.ROLL, LiveAudience.GM, "Death save").setRollDetail(ROLL_DETAIL);

        chat(wren)
                .andExpect(texts("Stealth"))
                .andExpect(jsonPath("$.messages[0].speakerName").value("Pippin"))
                .andExpect(jsonPath("$.messages[0].rollDetail.rolls[0].total").value(17))
                .andExpect(jsonPath("$.messages[0].rollDetail.rolls[0].outcome").value("Success"));
        chat(gm).andExpect(texts("Stealth", "Death save"));
    }

    @Test
    void messagesOfAnotherCampaign_cannotBeReadThroughThisOne() throws Exception {
        message(first, gm, LiveMessageKind.CHAT, LiveAudience.TABLE, "chat");
        Campaign theirs = new Campaign();
        theirs.setName("Theirs");
        theirs.setOwner(stranger);
        em.persist(theirs);
        CampaignMember owner = new CampaignMember();
        owner.setCampaign(theirs);
        owner.setUser(stranger);
        owner.setRole(CampaignRole.OWNER);
        em.persist(owner);

        String path = "/api/v1/campaigns/" + theirs.getPublicId() + "/sessions/" + log.getPublicId();
        call(stranger, get(path + "/messages")).andExpect(status().isNotFound());
        call(stranger, get(path + "/recap")).andExpect(status().isNotFound());
    }

    @Test
    void recap_isDraftedFromPublicNotesOnly_andSavesNothing() throws Exception {
        log.setSummary("Mine.");
        message(first, pip, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE, "met the innkeeper");
        message(first, gm, LiveMessageKind.DM_NOTE, LiveAudience.GM, "he is a spy");
        message(first, pip, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR, "I robbed him");
        message(first, pip, LiveMessageKind.CHAT, LiveAudience.TABLE, "hello");
        message(first, wren, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE, "Found [[1d20+5]] coins!").setRollDetail(ROLL_DETAIL);
        message(live(entry(2), true), pip, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE, "another entry");
        message(live(log, false), wren, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE, "left town.");

        call(dm, get(url(log) + "/recap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draft").value("Met the innkeeper. Found 17 (1d20+5) coins!\n\nLeft town."))
                .andExpect(jsonPath("$.noteCount").value(3))
                .andExpect(jsonPath("$.currentSummary").value("Mine."));
        call(gm, get(url(log))).andExpect(jsonPath("$.summary").value("Mine."));
    }

    @Test
    void recap_isForGms_andEmptyWithoutNotes() throws Exception {
        call(pip, get(url(log) + "/recap")).andExpect(status().isForbidden());
        call(stranger, get(url(log) + "/recap")).andExpect(status().isNotFound());
        call(gm, get(url(log) + "/recap"))
                .andExpect(jsonPath("$.draft").value(""))
                .andExpect(jsonPath("$.noteCount").value(0));
    }

    private void say(User user, String text) throws Exception {
        call(user, post("/api/v1/campaigns/" + campaign.getPublicId() + "/live/messages")
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\": \"" + text + "\"}"))
                .andExpect(status().isCreated());
    }

    private ResultActions chat(User user) throws Exception {
        return call(user, get(url(log) + "/messages"));
    }

    private static org.springframework.test.web.servlet.ResultMatcher texts(String... texts) {
        return jsonPath("$.messages[*].text", contains(texts));
    }

    private String url(GameSession entry) {
        return "/api/v1/campaigns/" + campaign.getPublicId() + "/sessions/" + entry.getPublicId();
    }

    private ResultActions call(User user, MockHttpServletRequestBuilder request) throws Exception {
        em.flush();
        return mvc.perform(request.header("Authorization", "Bearer " + jwtService.generateToken(user.getUsername())));
    }

    private GameSession entry(int number) {
        GameSession entry = new GameSession();
        entry.setCampaign(campaign);
        entry.setSessionNumber(number);
        entry.setTitle("Session " + number);
        entry.setVisibility(Visibility.PUBLIC);
        em.persist(entry);
        return entry;
    }

    private LiveSession live(GameSession entry, boolean ended) {
        LiveSession live = new LiveSession();
        live.setCampaign(campaign);
        live.setGameSession(entry);
        live.setStartedBy(gm);
        live.setEndedAt(ended ? LocalDateTime.now() : null);
        em.persist(live);
        return live;
    }

    private LiveMessage message(LiveSession live, User author, LiveMessageKind kind, LiveAudience audience, String text) {
        LiveMessage message = new LiveMessage();
        message.setLiveSession(live);
        message.setAuthor(author);
        message.setKind(kind);
        message.setAudience(audience);
        message.setText(text);
        em.persist(message);
        return message;
    }

    private User user(String name) {
        User user = new User();
        user.setUsername("chatlog_" + name + "_" + System.nanoTime());
        user.setEmail(user.getUsername() + "@example.test");
        user.setPasswordHash("x");
        user.setDisplayName(name);
        em.persist(user);
        return user;
    }

    private void member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        em.persist(member);
    }
}
