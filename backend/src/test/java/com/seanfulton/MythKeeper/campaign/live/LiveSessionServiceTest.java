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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import org.springframework.context.ApplicationEventPublisher;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveStateResponse;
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
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.user.entity.User;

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
    private ApplicationEventPublisher events;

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
                memberRepository, maxRoller, events);

        gm = user(1L, "gwen");
        dm = user(2L, "dorian");
        pip = user(3L, "pip");
        wren = user(4L, "wren");

        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setOwner(gm);

        log = new GameSession();
        log.setId(50L);
        log.setCampaign(campaign);
        log.setSessionNumber(3);
        log.setTitle("Into the Mines");

        live = new LiveSession();
        live.setId(70L);
        live.setCampaign(campaign);
        live.setGameSession(log);

        lenient().doAnswer(inv -> deliveries.add(inv.getArgument(0))).when(events).publishEvent(any(Object.class));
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

        assertEquals(50L, state.session().gameSessionId());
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

        log.setSummary("x".repeat(20_000));
        assertThrows(BadRequestException.class, () -> service.post("/pubnote more", access(CampaignRole.PLAYER), pip));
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

        assertEquals(List.of(1L, 2L), messages.stream().map(LiveMessageResponse::id).toList());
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
        message.setLiveSession(live);
        message.setAuthor(pip);
        message.setKind(LiveMessageKind.CHAT);
        message.setAudience(LiveAudience.TABLE);
        message.setText("line " + id);
        return message;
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
