package com.seanfulton.MythKeeper.campaign.schedule.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.schedule.entity.*;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.LockModeType;

public interface SchedulePollRepository extends JpaRepository<SchedulePoll, Long> {

    List<SchedulePoll> findByCampaignOrderByIdAsc(Campaign campaign);

    long countByCampaign(Campaign campaign);

    /** Locked, so that votes, changes and picking a date take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SchedulePoll p where p.id = :id and p.campaign = :campaign")
    Optional<SchedulePoll> lock(@Param("id") Long id, @Param("campaign") Campaign campaign);

    /** With everything under it, which the database deletes. In one statement: Hibernate would refuse while votes or answers are loaded. */
    @Modifying(flushAutomatically = true)
    @Query("delete from SchedulePoll p where p = :poll")
    void remove(@Param("poll") SchedulePoll poll);

    /** For the dashboard: polls with a date still to come that this user hasn't answered. */
    @Query("""
            select p from SchedulePoll p join fetch p.campaign
            where p.campaign in :campaigns and exists (
                select o.id from SchedulePollOption o
                where o.poll = p and o.startsAt > :now
                  and not exists (select v.id from SchedulePollVote v where v.option = o and v.user = :user))
            order by p.id
            """)
    List<SchedulePoll> findToAnswer(
            @Param("campaigns") Collection<Campaign> campaigns, @Param("user") User user, @Param("now") Instant now);
}
