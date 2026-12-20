package com.seanfulton.MythKeeper.campaign.live.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

public interface LiveMessageRepository extends JpaRepository<LiveMessage, Long> {

    /**
     * What the user may read: TABLE messages, anything they wrote, whispers to them, and GM
     * messages when they are a GM. Someone else's private notes and whispers between others
     * never match.
     */
    String READABLE = """
              and (m.audience = :table
                   or m.author = :user
                   or m.recipient = :user
                   or (:gm = true and m.audience = :gmAudience))
            """;

    /** The newest messages of a live session that the user may read, newest first. */
    @Query("""
            select m
            from LiveMessage m
            left join fetch m.author
            left join fetch m.recipient
            where m.liveSession = :session
            """ + READABLE + " order by m.id desc")
    List<LiveMessage> findVisible(
            @Param("session") LiveSession session,
            @Param("user") User user,
            @Param("gm") boolean gm,
            @Param("table") LiveAudience table,
            @Param("gmAudience") LiveAudience gmAudience,
            Pageable page);

    /**
     * The same for every live session of a session log entry, older than the given message
     * (Long.MAX_VALUE for the newest), newest first.
     */
    @Query("""
            select m
            from LiveMessage m
            join fetch m.liveSession live
            left join fetch m.author
            left join fetch m.recipient
            where live.gameSession = :log
              and m.id < :before
            """ + READABLE + " order by m.id desc")
    List<LiveMessage> findVisibleInLog(
            @Param("log") GameSession log,
            @Param("before") long before,
            @Param("user") User user,
            @Param("gm") boolean gm,
            @Param("table") LiveAudience table,
            @Param("gmAudience") LiveAudience gmAudience,
            Pageable page);

    /** With what decides who may read them. */
    @Query("""
            select m
            from LiveMessage m
            join fetch m.liveSession live
            join fetch live.gameSession
            left join fetch m.author
            where m.id in :ids
            """)
    List<LiveMessage> findWithLogByIdIn(@Param("ids") Collection<Long> ids);

    /** Every message of one kind and audience played under a session log entry, oldest first. */
    @Query("""
            select m
            from LiveMessage m
            join fetch m.liveSession live
            where live.gameSession = :log
              and m.kind = :kind
              and m.audience = :audience
            order by m.id
            """)
    List<LiveMessage> findInLog(
            @Param("log") GameSession log,
            @Param("kind") LiveMessageKind kind,
            @Param("audience") LiveAudience audience);
}
