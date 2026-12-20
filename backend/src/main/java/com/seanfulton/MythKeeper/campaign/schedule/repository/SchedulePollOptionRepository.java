package com.seanfulton.MythKeeper.campaign.schedule.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.schedule.entity.*;

public interface SchedulePollOptionRepository extends JpaRepository<SchedulePollOption, Long> {

    List<SchedulePollOption> findByPollInOrderByStartsAtAsc(Collection<SchedulePoll> polls);

    Optional<SchedulePollOption> findByIdAndPoll(Long id, SchedulePoll poll);

    /** With everything under it, which the database deletes. In one statement: Hibernate would refuse while votes or answers are loaded. */
    @Modifying(flushAutomatically = true)
    @Query("delete from SchedulePollOption o where o in :options")
    void remove(@Param("options") Collection<SchedulePollOption> options);
}
