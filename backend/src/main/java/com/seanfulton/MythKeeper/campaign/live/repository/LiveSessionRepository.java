package com.seanfulton.MythKeeper.campaign.live.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;

public interface LiveSessionRepository extends JpaRepository<LiveSession, Long> {

    /** The running live session of a campaign, if any. */
    @EntityGraph(attributePaths = {"gameSession", "startedBy", "activeMap"})
    Optional<LiveSession> findByCampaignAndEndedAtIsNull(Campaign campaign);

    /** Every time a session log entry was played live, oldest first. */
    @EntityGraph(attributePaths = "startedBy")
    List<LiveSession> findByGameSessionOrderByIdAsc(GameSession gameSession);

    /** The session log entries of a campaign that were played live at least once. */
    @Query("select distinct s.gameSession.id from LiveSession s where s.campaign = :campaign")
    Set<Long> findPlayedGameSessionIds(@Param("campaign") Campaign campaign);

    boolean existsByGameSession(GameSession gameSession);
}
