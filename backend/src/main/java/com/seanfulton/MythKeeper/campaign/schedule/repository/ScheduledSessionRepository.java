package com.seanfulton.MythKeeper.campaign.schedule.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.schedule.entity.*;

import jakarta.persistence.LockModeType;

public interface ScheduledSessionRepository extends JpaRepository<ScheduledSession, Long> {

    List<ScheduledSession> findByCampaignAndEndsAtAfterOrderByStartsAtAscIdAsc(Campaign campaign, Instant now);

    Optional<ScheduledSession> findByIdAndCampaignAndEndsAtAfter(Long id, Campaign campaign, Instant now);

    /** Locked, so that an answer and a change of the date take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ScheduledSession s where s.id = :id and s.campaign = :campaign and s.endsAt > :now")
    Optional<ScheduledSession> lockUpcoming(@Param("id") Long id, @Param("campaign") Campaign campaign, @Param("now") Instant now);

    /** With everything under it, which the database deletes. In one statement: Hibernate would refuse while votes or answers are loaded. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ScheduledSession s where s = :session")
    void remove(@Param("session") ScheduledSession session);

    /** Not those that have started: a reminder that comes too late says nothing. Nor in completed or archived campaigns. */
    @Query("""
            select s.id from ScheduledSession s
            where s.remindAt <= :now and s.startsAt > :now
              and s.campaign.status = com.seanfulton.MythKeeper.campaign.entity.CampaignStatus.ACTIVE
            order by s.startsAt
            """)
    List<Long> findIdsToRemind(@Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ScheduledSession s where s.id = :id and s.remindAt <= :now and s.startsAt > :now")
    Optional<ScheduledSession> lockToRemind(@Param("id") Long id, @Param("now") Instant now);

    long countByCampaignAndEndsAtAfter(Campaign campaign, Instant now);

    /** For the dashboard: not over yet, in any of these campaigns, soonest first. */
    @EntityGraph(attributePaths = "campaign")
    List<ScheduledSession> findTop5ByCampaignInAndEndsAtAfterOrderByStartsAtAscIdAsc(Collection<Campaign> campaigns, Instant now);
}
