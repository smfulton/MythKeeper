package com.seanfulton.MythKeeper.campaign.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.common.ratelimit.RateLimits;
import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveStateResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.SpeakAs;
import com.seanfulton.MythKeeper.campaign.live.dto.SpeakerOption;
import com.seanfulton.MythKeeper.campaign.live.entity.SpeakerKind;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.live.dto.StartLiveSessionRequest;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveMessageRepository;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSessionService;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.safety.service.XCardService;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.user.entity.User;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class LiveSessionServiceTest {

    @Mock
    private LiveSessionRepository sessionRepository;

    @Mock
    private LiveMessageRepository messageRepository;

    @Mock
    private GameSessionRepository gameSessionRepository;

    @Mock
    private CampaignMemberRepository memberRepository;

    @Mock
    private PlayerCharacterRepository characterRepository;

    @Mock
    private NpcRepository npcRepository;

    @Mock
    private com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository mapRepository;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private jakarta.persistence.EntityManager entityManager;

    private LiveSessionService service;

    private final List<LiveDelivery> deliveries = new ArrayList<>();

    private User gm;
    private User dm;
    private User pip;
    private User wren;
    private Campaign campaign;
    private GameSession log;
    private LiveSession live;

    @BeforeEach
    void setUp() {
        // Every die rolls its highest face, so totals are predictable.
        DiceRoller maxRoller = new DiceRoller(new Random() {
            @Override
            public int nextInt(int origin, int bound) {
                return bound - 1;
            }
        });
        service = new LiveSessionService(sessionRepository, messageRepository, gameSessionRepository,
                memberRepository, characterRepository, npcRepository, mapRepository, maxRoller, JsonMapper.builder().build(), events, entityManager,
                mock(XCardService.class), new RateLimits(new StandardEnvironment(), Clock.systemUTC()));

        gm = user(1L, "gwen");
        dm = user(2L, "dorian");
        pip = user(3L, "pip");
        wren = user(4L, "wren");

        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setPublicId("p" + campaign.getId());
        campaign.setOwner(gm);

        log = new GameSession();
        log.setId(50L);
        log.setPublicId("p" + log.getId());
        log.setCampaign(campaign);
        log.setSessionNumber(3);
        log.setTitle("Into the Mines");

        live = new LiveSession();
        live.setId(70L);
        live.setPublicId("p" + live.getId());
        live.setCampaign(campaign);
        live.setGameSession(log);

        lenient().doAnswer(inv -> {
            if (inv.getArgument(0) instanceof LiveDelivery delivery) {
                deliveries.add(delivery);
            }
            return null;
        }).when(events).publishEvent(any(Object.class));
        lenient().when(messageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(memberRepository.findByCampaignOrderByJoinedAtAsc(campaign)).thenReturn(List.of(
                member(gm, CampaignRole.OWNER), member(dm, CampaignRole.DM),
                member(pip, CampaignRole.PLAYER), member(wren, CampaignRole.PLAYER)));
    }

    // --- Starting and ending ---

    @Test
    void start_byPlayer_isForbidden() {
        assertThrows(ForbiddenException.class,
                () -> service.start(new StartLiveSessionRequest(null, null), access(CampaignRole.PLAYER), pip));
    }

    @Test
    void start_whileRunning_isConflict() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.of(live));

        assertThrows(ConflictException.class,
                () -> service.start(new StartLiveSessionRequest(null, null), access(CampaignRole.DM), dm));
    }

    @Test
    void start_withoutEntry_createsTheNextSessionLogEntry() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        when(gameSessionRepository.findMaxSessionNumber(campaign)).thenReturn(3);
        when(gameSessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LiveStateResponse state = service.start(new StartLiveSessionRequest(null, "  "), access(CampaignRole.OWNER), gm);

        assertEquals(4, state.session().sessionNumber());
        assertEquals("Session 4", state.session().sessionTitle());
        assertEquals(LiveEvent.Type.STARTED, deliveries.get(0).event().type());
        assertTrue(deliveries.get(0).toTable());
        assertEquals(LiveMessageKind.SYSTEM, state.messages().get(0).kind());
    }

    @Test
    void start_withEntryFromAnotherCampaign_isBadRequest() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        when(gameSessionRepository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class,
                () -> service.start(new StartLiveSessionRequest(99L, null), access(CampaignRole.OWNER), gm));
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void start_withGmOnlyEntry_isBadRequest() {
        log.setVisibility(com.seanfulton.MythKeeper.campaign.entity.Visibility.GM_ONLY);
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        when(gameSessionRepository.findByIdAndCampaign(50L, campaign)).thenReturn(Optional.of(log));

        assertThrows(BadRequestException.class,
                () -> service.start(new StartLiveSessionRequest(50L, null), access(CampaignRole.OWNER), gm));
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void start_withPublicEntry_continuesIt() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        when(gameSessionRepository.findByIdAndCampaign(50L, campaign)).thenReturn(Optional.of(log));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LiveStateResponse state = service.start(new StartLiveSessionRequest(50L, null), access(CampaignRole.DM), dm);

        assertEquals("p50", state.session().gameSessionId());
        assertEquals("Into the Mines", state.session().sessionTitle());
        verify(gameSessionRepository, never()).save(any());
    }

    @Test
    void end_byDm_marksEnded_andTellsTheTable() {
        running();

        service.end(access(CampaignRole.DM), dm);

        assertFalse(live.isRunning());
        assertTrue(deliveries.stream().anyMatch(d -> d.event().type() == LiveEvent.Type.ENDED && d.toTable()));
    }

    @Test
    void post_withNoLiveSession_isConflict() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());

        assertThrows(ConflictException.class, () -> service.post("hello", access(CampaignRole.PLAYER), pip));
    }

    // --- Chat and dice ---

    @Test
    void chat_goesToTheTable() {
        running();

        LiveMessageResponse message = service.post("  We should rest.  ", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveMessageKind.CHAT, message.kind());
        assertEquals("We should rest.", message.text());
        assertTrue(lastDelivery().toTable());
    }

    @Test
    void roll_rollsOnTheServer_withLabel() {
        running();

        LiveMessageResponse message = service.post("/roll 1d20+5 Perception", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveMessageKind.ROLL, message.kind());
        assertEquals(25, message.rollTotal());
        assertEquals("1d20+5", message.rollExpression());
        assertEquals("Perception", message.text());
        assertTrue(lastDelivery().toTable());
    }

    @Test
    void gmroll_byPlayer_reachesOnlyGmsAndTheRoller() {
        running();

        LiveMessageResponse message = service.post("/gmroll d20 Stealth", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveAudience.GM, message.audience());
        assertFalse(lastDelivery().toTable());
        assertEquals(Set.of("gwen", "dorian", "pip"), lastDelivery().usernames());
    }

    @Test
    void badDice_isBadRequest_andNothingIsSaved() {
        running();

        assertThrows(BadRequestException.class, () -> service.post("/roll 2d", access(CampaignRole.PLAYER), pip));
        verify(messageRepository, never()).save(any());
    }

    // --- Notes ---

    @Test
    void privateNote_reachesOnlyTheAuthor_notTheDm() {
        running();

        LiveMessageResponse message = service.post("/note I don't trust Halia", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveMessageKind.PRIVATE_NOTE, message.kind());
        assertEquals(LiveAudience.AUTHOR, message.audience());
        assertEquals(Set.of("pip"), lastDelivery().usernames());
        assertNull(log.getSummary());
        assertNull(log.getGmNotes());
    }

    @Test
    void publicNote_goesToTheTable_andIntoTheSessionSummary() {
        running();
        log.setSummary("Arrived in Phandalin.");

        service.post("/pubnote Bought rope", access(CampaignRole.PLAYER), pip);

        assertTrue(lastDelivery().toTable());
        assertEquals("Arrived in Phandalin.\nPIP: Bought rope", log.getSummary());
    }

    @Test
    void dmNote_byDm_isGmOnly_andGoesIntoTheSessionGmNotes() {
        running();

        LiveMessageResponse message = service.post("/dmnote Glasstaff knows they're coming", access(CampaignRole.DM), dm);

        assertEquals(LiveAudience.GM, message.audience());
        assertEquals(Set.of("gwen", "dorian"), lastDelivery().usernames());
        assertEquals("Glasstaff knows they're coming", log.getGmNotes());
    }

    @Test
    void dmNote_byPlayer_isForbidden() {
        running();

        assertThrows(ForbiddenException.class, () -> service.post("/dmnote sneaky", access(CampaignRole.PLAYER), pip));
        assertNull(log.getGmNotes());
    }

    @Test
    void emptyNote_unknownCommand_andFullSummary_areBadRequests() {
        running();

        assertThrows(BadRequestException.class, () -> service.post("/note", access(CampaignRole.PLAYER), pip));
        assertThrows(BadRequestException.class, () -> service.post("/dance", access(CampaignRole.PLAYER), pip));

        log.setSummary("x".repeat(50_000));
        assertThrows(BadRequestException.class, () -> service.post("/pubnote more", access(CampaignRole.PLAYER), pip));
    }

    // --- Dice 2.0 ---

    @Test
    void roll_severalExpressions_eachDrawn_noSingleTotal() {
        running();

        LiveMessageResponse message = service.post("/roll 1d20+5 3x1d6 Volley", access(CampaignRole.PLAYER), pip);

        assertEquals(4, message.rollDetail().rolls().size());
        assertEquals(25, message.rollDetail().rolls().get(0).total());
        assertEquals(6, message.rollDetail().rolls().get(3).total());
        assertEquals(20, message.rollDetail().rolls().get(0).terms().get(0).dice().get(0).value());
        assertNull(message.rollTotal());
        assertEquals("1d20+5 · 1d6 · 1d6 · 1d6", message.rollExpression());
        assertEquals("Volley", message.text());
    }

    @Test
    void selfroll_reachesOnlyTheRoller() {
        running();

        LiveMessageResponse message = service.post("/selfroll d20", access(CampaignRole.DM), dm);

        assertEquals(LiveAudience.AUTHOR, message.audience());
        assertEquals(Set.of("dorian"), lastDelivery().usernames());
    }

    @Test
    void chat_withInlineRolls_rollsThemInOrder() {
        running();

        LiveMessageResponse message = service.post("I swing [[1d20+5]] for [[1d8+3]]", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveMessageKind.CHAT, message.kind());
        assertEquals("I swing [[1d20+5]] for [[1d8+3]]", message.text());
        assertEquals(List.of(25, 11), message.rollDetail().rolls().stream().map(r -> r.total()).toList());
        assertTrue(lastDelivery().toTable());
    }

    @Test
    void chat_withoutRolls_hasNoDetail() {
        running();

        assertNull(service.post("hello", access(CampaignRole.PLAYER), pip).rollDetail());
    }

    @Test
    void publicNote_withInlineRolls_rollsThem_andTheSummaryGetsTheResults() {
        running();

        LiveMessageResponse message = service.post("/pubnote Climbed for [[1d20+5]], fell for [[2d6]]", access(CampaignRole.PLAYER), pip);

        assertEquals("Climbed for [[1d20+5]], fell for [[2d6]]", message.text());
        assertEquals(List.of(25, 12), message.rollDetail().rolls().stream().map(r -> r.total()).toList());
        assertEquals("PIP: Climbed for 25 (1d20+5), fell for 12 (2d6)", log.getSummary());
    }

    @Test
    void otherNotes_andWhispers_rollInlineToo() {
        running();

        LiveMessageResponse dmNote = service.post("/dmnote Ambush in [[1d4]] hours", access(CampaignRole.DM), dm);
        assertEquals(4, dmNote.rollTotal());
        assertEquals("Ambush in 4 (1d4) hours", log.getGmNotes());

        assertEquals(6, service.post("/note hid [[1d6]] gold", access(CampaignRole.PLAYER), pip).rollTotal());
        assertEquals(6, service.post("/w gm I take [[1d6]]", access(CampaignRole.PLAYER), pip).rollTotal());
    }

    @Test
    void badInlineDiceInANote_isBadRequest_andLeavesTheSummaryAlone() {
        running();

        assertThrows(BadRequestException.class, () -> service.post("/pubnote [[2d]]", access(CampaignRole.PLAYER), pip));
        assertNull(log.getSummary());
    }

    @Test
    void roll_withInlineRollsInTheLabel_rollsThemLast() {
        running();

        LiveMessageResponse message = service.post("/roll 1d20+5 Attack for [[1d8+3]]", access(CampaignRole.PLAYER), pip);
        assertEquals("Attack for [[1d8+3]]", message.text());
        assertEquals(List.of(25, 11), message.rollDetail().rolls().stream().map(r -> r.total()).toList());

        LiveMessageResponse bracketed = service.post("/roll [[1d20 + 5]] Attack", access(CampaignRole.PLAYER), pip);
        assertEquals("Attack", bracketed.text());
        assertEquals(25, bracketed.rollTotal());

        assertThrows(BadRequestException.class,
                () -> service.post("/roll 10x1d20 Attack [[1d8]]", access(CampaignRole.PLAYER), pip));
    }

    // --- Emotes and whispers ---

    @Test
    void emote_goesToTheTable() {
        running();

        LiveMessageResponse message = service.post("/me draws a sword", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveMessageKind.EMOTE, message.kind());
        assertEquals("draws a sword", message.text());
        assertTrue(lastDelivery().toTable());
        assertThrows(BadRequestException.class, () -> service.post("/me", access(CampaignRole.PLAYER), pip));
    }

    @Test
    void whisper_byFirstWordOfDisplayName_reachesOnlyTheTwo() {
        running();
        wren.setDisplayName("Wren the Bold");

        LiveMessageResponse message = service.post("/w Wren meet me outside", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveAudience.WHISPER, message.audience());
        assertEquals("wren", message.recipientUsername());
        assertEquals("meet me outside", message.text());
        assertEquals(Set.of("pip", "wren"), lastDelivery().usernames());
    }

    @Test
    void whisper_quotedName_andCharacterName() {
        running();
        wren.setDisplayName("Wren the Bold");
        when(characterRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of(character(9L, "Thorin Oakenshield", wren)));

        assertEquals("wren", service.post("/w \"Wren the Bold\" hi", access(CampaignRole.PLAYER), pip).recipientUsername());
        assertEquals("wren", service.post("/w Thorin hi", access(CampaignRole.PLAYER), pip).recipientUsername());
    }

    @Test
    void whisper_toGm_goesToTheGms() {
        running();

        LiveMessageResponse message = service.post("/w gm I pocket the gem", access(CampaignRole.PLAYER), pip);

        assertEquals(LiveAudience.GM, message.audience());
        assertEquals(Set.of("gwen", "dorian", "pip"), lastDelivery().usernames());
    }

    @Test
    void whisper_problems_areBadRequests() {
        running();
        gm.setDisplayName("Pat Gwen");
        dm.setDisplayName("Pat Dorian");

        assertThrows(BadRequestException.class, () -> service.post("/w nobody hi", access(CampaignRole.PLAYER), pip));
        assertThrows(BadRequestException.class, () -> service.post("/w pat hi", access(CampaignRole.PLAYER), pip));
        assertThrows(BadRequestException.class, () -> service.post("/w pip hi", access(CampaignRole.PLAYER), pip));
        assertThrows(BadRequestException.class, () -> service.post("/w wren", access(CampaignRole.PLAYER), pip));
        assertThrows(BadRequestException.class, () -> service.post("/w \"Wren hi", access(CampaignRole.PLAYER), pip));
    }

    // --- Speak as ---

    @Test
    void speakAs_ownCharacter() {
        running();
        when(characterRepository.findByPublicIdAndCampaign("p9", campaign)).thenReturn(Optional.of(character(9L, "Thorin", pip)));

        LiveMessageResponse message = service.post("/roll d20 Attack", new SpeakAs(SpeakerKind.CHARACTER, "p9"),
                access(CampaignRole.PLAYER), pip);

        assertEquals("Thorin", message.speakerName());
        assertEquals(SpeakerKind.CHARACTER, message.speakerKind());
        assertEquals("pip", message.authorUsername());
    }

    @Test
    void speakAs_someoneElsesCharacter_orAnNpc_isForbiddenForPlayers() {
        running();
        when(characterRepository.findByPublicIdAndCampaign("p9", campaign)).thenReturn(Optional.of(character(9L, "Thorin", wren)));

        assertThrows(ForbiddenException.class, () -> service.post("hi", new SpeakAs(SpeakerKind.CHARACTER, "p9"),
                access(CampaignRole.PLAYER), pip));
        assertThrows(ForbiddenException.class, () -> service.post("hi", new SpeakAs(SpeakerKind.NPC, "p5"),
                access(CampaignRole.PLAYER), pip));
        verify(messageRepository, never()).save(any());
    }

    @Test
    void speakAs_npc_byGm() {
        running();
        when(npcRepository.findByPublicIdAndCampaign("p5", campaign)).thenReturn(Optional.of(npc(5L, "Sildar")));

        LiveMessageResponse message = service.post("/me nods", new SpeakAs(SpeakerKind.NPC, "p5"), access(CampaignRole.DM), dm);

        assertEquals("Sildar", message.speakerName());
        assertEquals(SpeakerKind.NPC, message.speakerKind());
    }

    @Test
    void speakAs_isIgnoredForNotes() {
        running();

        // Character 9 isn't even looked up: notes are always from the user.
        LiveMessageResponse message = service.post("/note secret", new SpeakAs(SpeakerKind.CHARACTER, "p9"),
                access(CampaignRole.PLAYER), pip);
        assertNull(message.speakerName());
    }

    @Test
    void speakers_playerGetsSelfAndOwnCharacters_gmAlsoNpcs() {
        when(characterRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of(
                character(9L, "Thorin", pip), character(10L, "Elara", wren)));
        when(npcRepository.findByCampaignOrderByNameAsc(campaign)).thenReturn(List.of(npc(5L, "Sildar")));

        assertEquals(List.of(new SpeakerOption(SpeakerKind.USER, null, "PIP"), new SpeakerOption(SpeakerKind.CHARACTER, "p9", "Thorin")),
                service.getSpeakers(access(CampaignRole.PLAYER), pip));
        assertEquals(List.of(new SpeakerOption(SpeakerKind.USER, null, "DORIAN"), new SpeakerOption(SpeakerKind.NPC, "p5", "Sildar")),
                service.getSpeakers(access(CampaignRole.DM), dm));
    }

    // --- History ---

    @Test
    void history_asksForGmMessagesOnlyForGms() {
        running();
        when(messageRepository.findVisible(eq(live), any(), anyBoolean(), any(), any(), any())).thenReturn(List.of());

        service.getState(access(CampaignRole.PLAYER), pip);
        verify(messageRepository).findVisible(eq(live), eq(pip), eq(false), any(), any(), any());

        service.getState(access(CampaignRole.DM), dm);
        verify(messageRepository).findVisible(eq(live), eq(dm), eq(true), any(), any(), any());
    }

    @Test
    void history_returnsOldestFirst() {
        running();
        LiveMessage newer = chat(2L);
        LiveMessage older = chat(1L);
        when(messageRepository.findVisible(eq(live), any(), anyBoolean(), any(), any(), any()))
                .thenReturn(List.of(newer, older));

        List<LiveMessageResponse> messages = service.getState(access(CampaignRole.PLAYER), pip).messages();

        assertEquals(List.of("p1", "p2"), messages.stream().map(LiveMessageResponse::id).toList());
    }

    // --- The map shown to the table ---

    @Test
    void showMap_byGm_setsIt_tellsTheTable_andWritesAChatLine() {
        running();
        com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap cave = map(5L, "Cragmaw Cave");
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(cave));

        var response = service.showMap(5L, access(CampaignRole.DM), dm);

        assertEquals("p5", response.activeMap().id());
        assertEquals(1400, response.activeMap().width());
        assertEquals(cave, live.getActiveMap());
        LiveDelivery event = lastDelivery();
        assertTrue(event.toTable());
        assertEquals(LiveEvent.Type.MAP_CHANGED, event.event().type());
        assertEquals("Cragmaw Cave", event.event().session().activeMap().name());
        assertTrue(deliveries.stream().anyMatch(d -> d.event().message() != null
                && d.event().message().text().contains("showed the map Cragmaw Cave")));
    }

    @Test
    void showMap_sameMapAgain_sendsNothing() {
        running();
        com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap cave = map(5L, "Cragmaw Cave");
        live.setActiveMap(cave);
        when(mapRepository.findByIdAndCampaign(5L, campaign)).thenReturn(Optional.of(cave));

        service.showMap(5L, access(CampaignRole.OWNER), gm);

        assertTrue(deliveries.isEmpty());
    }

    @Test
    void showMap_null_putsItAway() {
        running();
        live.setActiveMap(map(5L, "Cragmaw Cave"));

        var response = service.showMap(null, access(CampaignRole.OWNER), gm);

        assertNull(response.activeMap());
        assertNull(live.getActiveMap());
        assertEquals(LiveEvent.Type.MAP_CHANGED, lastDelivery().event().type());
    }

    @Test
    void showMap_problems() {
        assertThrows(ForbiddenException.class, () -> service.showMap(5L, access(CampaignRole.PLAYER), pip));
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        assertThrows(ConflictException.class, () -> service.showMap(5L, access(CampaignRole.OWNER), gm));
        running();
        when(mapRepository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.showMap(99L, access(CampaignRole.OWNER), gm));
        assertTrue(deliveries.isEmpty());
    }

    @Test
    void isShownToTable_onlyTheActiveMap_ofARunningSession() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        assertFalse(service.isShownToTable(campaign, 5L));
        running();
        assertFalse(service.isShownToTable(campaign, 5L)); // nothing shown
        live.setActiveMap(map(5L, "Cave"));
        assertTrue(service.isShownToTable(campaign, 5L));
        assertFalse(service.isShownToTable(campaign, 6L));
    }

    @Test
    void mapChanged_tellsTheTable_onlyWhileShown() {
        running();
        com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap cave = map(5L, "Cave");
        service.mapChanged(cave);
        assertTrue(deliveries.isEmpty());

        live.setActiveMap(cave);
        cave.setGridCell(70.0);
        service.mapChanged(cave);
        assertEquals(LiveEvent.Type.MAP_CHANGED, lastDelivery().event().type());
        assertEquals(70.0, lastDelivery().event().session().activeMap().grid().cell());
    }

    @Test
    void mapDeleted_whileShown_clearsIt_andTellsTheTable() {
        running();
        com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap cave = map(5L, "Cave");
        live.setActiveMap(cave);

        service.mapDeleted(cave, gm);

        assertNull(live.getActiveMap());
        assertEquals(LiveEvent.Type.MAP_CHANGED, lastDelivery().event().type());
        assertNull(lastDelivery().event().session().activeMap());
    }

    @Test
    void mapDeleted_notShown_sendsNothing() {
        running();
        live.setActiveMap(map(6L, "Town"));

        service.mapDeleted(map(5L, "Cave"), gm);

        assertEquals(6L, live.getActiveMap().getId());
        assertTrue(deliveries.isEmpty());
    }

    private com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap map(Long id, String name) {
        var map = new com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap();
        map.setId(id);
        map.setPublicId("p" + map.getId());
        map.setCampaign(campaign);
        map.setName(name);
        map.setWidth(1400);
        map.setHeight(900);
        return map;
    }

    private void running() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.of(live));
    }

    private LiveDelivery lastDelivery() {
        return deliveries.get(deliveries.size() - 1);
    }

    private CampaignAccess access(CampaignRole role) {
        return new CampaignAccess(campaign, role);
    }

    private LiveMessage chat(Long id) {
        LiveMessage message = new LiveMessage();
        message.setId(id);
        message.setPublicId("p" + message.getId());
        message.setLiveSession(live);
        message.setAuthor(pip);
        message.setKind(LiveMessageKind.CHAT);
        message.setAudience(LiveAudience.TABLE);
        message.setText("line " + id);
        return message;
    }

    private PlayerCharacter character(Long id, String name, User owner) {
        PlayerCharacter character = new PlayerCharacter();
        character.setId(id);
        character.setPublicId("p" + character.getId());
        character.setCampaign(campaign);
        character.setName(name);
        character.setOwner(owner);
        return character;
    }

    private Npc npc(Long id, String name) {
        Npc npc = new Npc();
        npc.setId(id);
        npc.setPublicId("p" + npc.getId());
        npc.setCampaign(campaign);
        npc.setName(name);
        return npc;
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username.toUpperCase());
        return user;
    }

    private CampaignMember member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        return member;
    }
}
