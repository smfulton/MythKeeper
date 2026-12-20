package com.seanfulton.MythKeeper.notification.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.notification.entity.Notification;
import com.seanfulton.MythKeeper.notification.entity.NotificationKind;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @EntityGraph(attributePaths = "campaign")
    List<Notification> findTop100ByUserOrderByIdDesc(User user);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.user = :user and n.publicId in :ids and n.readAt is null")
    int markRead(@Param("user") User user, @Param("ids") Collection<String> ids, @Param("now") Instant now);

    @EntityGraph(attributePaths = "user")
    List<Notification> findByScheduledSessionId(Long sessionId);

    @EntityGraph(attributePaths = "user")
    List<Notification> findByHandoutId(Long handoutId);

    @EntityGraph(attributePaths = "user")
    List<Notification> findByCampaign_IdAndKind(Long campaignId, NotificationKind kind);

    @Query("select distinct n.user.id from Notification n where n.emailDueAt <= :now")
    List<Long> findUsersWithEmailDue(@Param("now") Instant now);

    /** Locked; leaves out any that another server is busy with ("-2": skip locked), so nothing is sent twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select n from Notification n where n.user.id = :userId and n.emailDueAt <= :now order by n.id")
    List<Notification> lockEmailDue(@Param("userId") Long userId, @Param("now") Instant now);

    @Query("select max(n.emailedAt) from Notification n where n.user.id = :userId")
    Optional<Instant> findLastEmailedAt(@Param("userId") Long userId);

    /** Old ones, and all but everyone's newest 100, which are the only ones shown. */
    @Modifying
    @Query(value = """
            delete from notification
            where created_at < :before
               or id in (select id from (select id, row_number() over (partition by user_id order by id desc) as place
                                         from notification) ranked
                         where place > 100)
            """, nativeQuery = true)
    int deleteOld(@Param("before") Instant before);
}
