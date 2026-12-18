package com.seanfulton.MythKeeper.campaign.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
import com.seanfulton.MythKeeper.campaign.live.dto.MeasureRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.MeasureShape;
import com.seanfulton.MythKeeper.campaign.live.dto.PingRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.ViewRequest;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.live.service.LiveSignalService;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.exception.TooManyRequestsException;
import com.seanfulton.MythKeeper.user.entity.User;

@ExtendWith(MockitoExtension.class)
class LiveSignalServiceTest {

    @Mock private LiveSessionRepository sessionRepository;
    @Mock private CampaignMapRepository mapRepository;
    @Mock private CampaignMemberRepository memberRepository;
    @Mock private ApplicationEventPublisher events;

    private LiveSignalService service;
    private final List<LiveDelivery> deliveries = new ArrayList<>();

    private Campaign campaign;
    private CampaignMap shown;
    private CampaignMap other;
    private LiveSession session;
    private User gm;
    private User pip;

    @BeforeEach
    void setUp() {
        service = new LiveSignalService(sessionRepository, mapRepository, memberRepository, events);
        campaign = new Campaign();
        campaign.setId(10L);
        campaign.setPublicId("p" + campaign.getId());
        shown = map(5L);
        other = map(6L);
        session = new LiveSession();
        session.setCampaign(campaign);
        session.setActiveMap(shown);
        gm = user(1L, "gwen");
        pip = user(3L, "pip");

        lenient().when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.of(session));
        lenient().when(mapRepository.findByIdAndCampaign(6L, campaign)).thenReturn(Optional.of(other));
        lenient().when(mapRepository.findByIdAndCampaign(99L, campaign)).thenReturn(Optional.empty());
        lenient().doAnswer(inv -> deliveries.add(inv.getArgument(0))).when(events).publishEvent(any(Object.class));
        lenient().when(memberRepository.findByCampaignOrderByJoinedAtAsc(campaign)).thenReturn(List.of(
                member(gm, CampaignRole.OWNER), member(pip, CampaignRole.PLAYER)));
    }

    @Test
    void pingOnTheShownMap_goesToTheTable_withWhoSentIt() {
        service.ping(new PingRequest(5L, 0.25, 0.75), playerAccess(), pip);

        LiveDelivery delivery = deliveries.get(0);
        assertTrue(delivery.toTable());
        LiveEvent event = delivery.event();
        assertEquals(LiveEvent.Type.PING, event.type());
        assertEquals("p5", event.mapId());
        assertEquals(0.25, event.signal().x());
        assertEquals(0.75, event.signal().y());
        assertEquals("pip", event.signal().username());
        assertEquals("PIP", event.signal().name());
        assertNull(event.signal().zoom());
    }

    @Test
    void gmPingOnAnotherMap_goesOnlyToGms() {
        service.ping(new PingRequest(6L, 0.5, 0.5), gmAccess(), gm);

        LiveDelivery delivery = deliveries.get(0);
        assertFalse(delivery.toTable());
        assertEquals(Set.of("gwen"), delivery.usernames());
    }

    @Test
    void gmPingBetweenSessions_goesOnlyToGms() {
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        service.ping(new PingRequest(6L, 0.5, 0.5), gmAccess(), gm);
        assertEquals(Set.of("gwen"), deliveries.get(0).usernames());
    }

    @Test
    void playerCannotPingAMapThatIsNotShown_orWithNoSession() {
        assertThrows(NotFoundException.class, () -> service.ping(new PingRequest(6L, 0.5, 0.5), playerAccess(), pip));
        when(sessionRepository.findByCampaignAndEndedAtIsNull(campaign)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.ping(new PingRequest(5L, 0.5, 0.5), playerAccess(), pip));
        assertTrue(deliveries.isEmpty());
    }

    @Test
    void gmPingOnAMapFromElsewhere_isNotFound() {
        assertThrows(NotFoundException.class, () -> service.ping(new PingRequest(99L, 0.5, 0.5), gmAccess(), gm));
    }

    @Test
    void measure_reachesWhoAPingWould() {
        service.measure(new MeasureRequest(5L, MeasureShape.CONE, 0.25, 0.75, 0.5, 1.2), playerAccess(), pip);
        service.measure(new MeasureRequest(6L, MeasureShape.RULER, 0.0, 0.0, 1.0, 1.0), gmAccess(), gm);

        assertTrue(deliveries.get(0).toTable());
        assertEquals(LiveEvent.Type.MEASURE, deliveries.get(0).event().type());
        assertEquals(MeasureShape.CONE, deliveries.get(0).event().signal().shape());
        assertEquals(1.2, deliveries.get(0).event().signal().toY());
        assertEquals(Set.of("gwen"), deliveries.get(1).usernames());
        assertThrows(NotFoundException.class,
                () -> service.measure(new MeasureRequest(6L, MeasureShape.RULER, 0.0, 0.0, 1.0, 1.0), playerAccess(), pip));
    }

    @Test
    void pings_areRateLimitedPerUser() {
        for (int i = 0; i < 5; i++) {
            service.ping(new PingRequest(5L, 0.5, 0.5), playerAccess(), pip);
        }
        assertThrows(TooManyRequestsException.class, () -> service.ping(new PingRequest(5L, 0.5, 0.5), playerAccess(), pip));
        // Someone else is not held back.
        service.ping(new PingRequest(5L, 0.5, 0.5), gmAccess(), gm);
        assertEquals(6, deliveries.size());
    }

    @Test
    void view_goesToTheTable_withTheZoom() {
        service.view(new ViewRequest(5L, 0.4, 0.6, 2.5), gmAccess(), gm);

        LiveEvent event = deliveries.get(0).event();
        assertTrue(deliveries.get(0).toTable());
        assertEquals(LiveEvent.Type.VIEW, event.type());
        assertEquals(2.5, event.signal().zoom());
        assertEquals("GWEN", event.signal().name());
    }

    @Test
    void view_isGmOnly_andOnlyForTheShownMap() {
        assertThrows(ForbiddenException.class, () -> service.view(new ViewRequest(5L, 0.5, 0.5, 1.0), playerAccess(), pip));
        assertThrows(ConflictException.class, () -> service.view(new ViewRequest(6L, 0.5, 0.5, 1.0), gmAccess(), gm));
        session.setActiveMap(null);
        assertThrows(ConflictException.class, () -> service.view(new ViewRequest(5L, 0.5, 0.5, 1.0), gmAccess(), gm));
        assertTrue(deliveries.isEmpty());
    }

    private CampaignMap map(Long id) {
        CampaignMap map = new CampaignMap();
        map.setId(id);
        map.setPublicId("p" + map.getId());
        map.setCampaign(campaign);
        return map;
    }

    private CampaignAccess gmAccess() {
        return new CampaignAccess(campaign, CampaignRole.OWNER);
    }

    private CampaignAccess playerAccess() {
        return new CampaignAccess(campaign, CampaignRole.PLAYER);
    }

    private CampaignMember member(User user, CampaignRole role) {
        CampaignMember member = new CampaignMember();
        member.setCampaign(campaign);
        member.setUser(user);
        member.setRole(role);
        return member;
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDisplayName(username.toUpperCase());
        return user;
    }
}
