package com.seanfulton.MythKeeper.campaign.safety.service;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.safety.repository.XCardRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.publicid.PublicIds;

import lombok.RequiredArgsConstructor;

/**
 * The X-card: someone wants to stop what is happening at the table, and the GMs learn only that.
 *
 * Tapping takes the campaign and not who taps, so nothing from here on can tell. There is no rate limit on
 * purpose: one per person would be a record of who tapped, and one per table would tell a second person that
 * someone else just did. Don't log here.
 */
@Service
@RequiredArgsConstructor
public class XCardService {

    private final XCardRepository repository;

    private final CampaignMemberRepository members;

    private final ApplicationEventPublisher events;

    /** Tells every GM, also one who tapped it, and keeps it for those who are offline until a GM closes it. */
    @Transactional
    public void tap(Campaign campaign) {
        String tap = PublicIds.newId();
        if (repository.tap(campaign.getId(), tap) == 0) {
            throw new ConflictException("No live session is running");
        }
        Set<String> gameMasters = members.findByCampaignOrderByJoinedAtAsc(campaign).stream()
                .filter(member -> Visibility.isGameMaster(member.getRole()))
                .map(member -> member.getUser().getUsername())
                .collect(Collectors.toSet());
        events.publishEvent(LiveDelivery.toUsers(LiveEvent.xCard(campaign.getPublicId(), tap), gameMasters));
    }

    /** A GM has seen it. One that came in since stays. */
    @Transactional
    public void close(String tap, CampaignAccess access) {
        access.requireOwnerOrDm();
        repository.close(access.campaign().getId(), tap);
    }

    /** The last tap no GM has closed yet; always empty for players. */
    @Transactional(readOnly = true)
    public Optional<String> openTap(CampaignAccess access) {
        return access.isOwnerOrDm() ? repository.findOpenTap(access.campaign().getId()) : Optional.empty();
    }
}
