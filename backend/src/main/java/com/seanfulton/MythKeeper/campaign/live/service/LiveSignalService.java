package com.seanfulton.MythKeeper.campaign.live.service;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveSignal;
import com.seanfulton.MythKeeper.campaign.live.dto.PingRequest;
import com.seanfulton.MythKeeper.campaign.live.dto.ViewRequest;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.common.exception.TooManyRequestsException;
import com.seanfulton.MythKeeper.user.entity.User;

/**
 * Pings and the GM's "look here": points on a map pushed to the table and never stored.
 *
 * A ping on the map the table sees goes to everyone. The GM may also ping a map only GMs are
 * looking at (a preview, or setting up between sessions): that goes to the GMs alone. Players
 * may ping only the shown map of the running session.
 */
@Service
public class LiveSignalService {

    /** Pings per user and campaign: a few per second, enough for a burst of "here, here!". */
    static final int PING_LIMIT = 5;

    static final long PING_WINDOW_MILLIS = 3_000;

    /** Views: following a GM who keeps pressing the button should not flood anyone. */
    static final int VIEW_LIMIT = 2;

    static final long VIEW_WINDOW_MILLIS = 1_000;

    private final LiveSessionRepository sessionRepository;

    private final CampaignMapRepository mapRepository;

    private final CampaignMemberRepository memberRepository;

    private final ApplicationEventPublisher events;

    private final RateLimiter pings;

    private final RateLimiter views;

    public LiveSignalService(
            LiveSessionRepository sessionRepository,
            CampaignMapRepository mapRepository,
            CampaignMemberRepository memberRepository,
            ApplicationEventPublisher events
    ) {
        this.sessionRepository = sessionRepository;
        this.mapRepository = mapRepository;
        this.memberRepository = memberRepository;
        this.events = events;
        this.pings = new RateLimiter(PING_LIMIT, PING_WINDOW_MILLIS, System::currentTimeMillis);
        this.views = new RateLimiter(VIEW_LIMIT, VIEW_WINDOW_MILLIS, System::currentTimeMillis);
    }

    // Read-only transactions: the broadcaster sends after a commit.
    @Transactional(readOnly = true)
    public void ping(PingRequest request, CampaignAccess access, User user) {
        Campaign campaign = access.campaign();
        boolean shown = shownMapId(campaign).map(id -> id.equals(request.mapId())).orElse(false);
        if (!shown) {
            // Players only ever learn of the shown map; anything else looks like it doesn't exist.
            if (!access.isOwnerOrDm()) {
                throw new NotFoundException("That map is not shown to the table");
            }
            requireMap(request.mapId(), campaign);
        }
        if (!pings.tryAcquire(campaign.getId() + ":" + user.getId())) {
            throw new TooManyRequestsException("Slow down: a few pings at a time");
        }

        LiveSignal signal = new LiveSignal(request.mapId(), request.x(), request.y(), null, user.getUsername(), name(user));
        LiveEvent event = LiveEvent.signal(LiveEvent.Type.PING, campaign.getId(), signal);
        events.publishEvent(shown ? LiveDelivery.toTable(event) : LiveDelivery.toUsers(event, gameMasters(campaign)));
    }

    /** "Look here": moves everyone's view of the shown map to the GM's. */
    @Transactional(readOnly = true)
    public void view(ViewRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        Long shownId = shownMapId(campaign)
                .orElseThrow(() -> new ConflictException("Show a map to the table first"));
        if (!shownId.equals(request.mapId())) {
            throw new ConflictException("Players can only be shown the map they see; show this map first");
        }
        if (!views.tryAcquire(campaign.getId() + ":" + user.getId())) {
            throw new TooManyRequestsException("Slow down");
        }

        LiveSignal signal = new LiveSignal(request.mapId(), request.x(), request.y(), request.zoom(), user.getUsername(), name(user));
        events.publishEvent(LiveDelivery.toTable(LiveEvent.signal(LiveEvent.Type.VIEW, campaign.getId(), signal)));
    }

    /** The map shown in the running session; empty when nothing is running or shown. */
    private Optional<Long> shownMapId(Campaign campaign) {
        return sessionRepository.findByCampaignAndEndedAtIsNull(campaign)
                .map(LiveSession::getActiveMap)
                .map(CampaignMap::getId);
    }

    private void requireMap(Long mapId, Campaign campaign) {
        if (mapRepository.findByIdAndCampaign(mapId, campaign).isEmpty()) {
            throw new NotFoundException("Map not found: " + mapId);
        }
    }

    private Set<String> gameMasters(Campaign campaign) {
        Set<String> usernames = new HashSet<>();
        for (CampaignMember member : memberRepository.findByCampaignOrderByJoinedAtAsc(campaign)) {
            if (Visibility.isGameMaster(member.getRole())) {
                usernames.add(member.getUser().getUsername());
            }
        }
        return usernames;
    }

    private static String name(User user) {
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }
}
