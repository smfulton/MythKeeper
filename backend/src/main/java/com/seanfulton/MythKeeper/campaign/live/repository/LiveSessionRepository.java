package com.seanfulton.MythKeeper.campaign.live.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;

public interface LiveSessionRepository extends JpaRepository<LiveSession, Long> {

    /** The running live session of a campaign, if any. */
    @EntityGraph(attributePaths = {"gameSession", "startedBy", "activeMap"})
    Optional<LiveSession> findByCampaignAndEndedAtIsNull(Campaign campaign);
}
