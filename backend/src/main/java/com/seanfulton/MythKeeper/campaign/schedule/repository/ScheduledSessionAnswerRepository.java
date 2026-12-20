package com.seanfulton.MythKeeper.campaign.schedule.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.schedule.entity.*;
import com.seanfulton.MythKeeper.user.entity.User;

public interface ScheduledSessionAnswerRepository extends JpaRepository<ScheduledSessionAnswer, Long> {

    List<ScheduledSessionAnswer> findBySessionIn(Collection<ScheduledSession> sessions);

    List<ScheduledSessionAnswer> findBySessionInAndUser(Collection<ScheduledSession> sessions, User user);

    Optional<ScheduledSessionAnswer> findBySessionAndUser(ScheduledSession session, User user);

    @Modifying
    @Query("delete from ScheduledSessionAnswer a where a.session = :session")
    void deleteAllOf(@Param("session") ScheduledSession session);
}
