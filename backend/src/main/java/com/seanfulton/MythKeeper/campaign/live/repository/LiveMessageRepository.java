package com.seanfulton.MythKeeper.campaign.live.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.user.entity.User;

public interface LiveMessageRepository extends JpaRepository<LiveMessage, Long> {

    /**
     * The newest messages the user may read, newest first: TABLE messages, anything they
     * wrote, whispers to them, and GM messages when they are a GM. Someone else's private
     * notes and whispers between others never match.
     */
    @Query("""
            select m
            from LiveMessage m
            left join fetch m.author
            left join fetch m.recipient
            where m.liveSession = :session
              and (m.audience = :table
                   or m.author = :user
                   or m.recipient = :user
                   or (:gm = true and m.audience = :gmAudience))
            order by m.id desc
            """)
    List<LiveMessage> findVisible(
            @Param("session") LiveSession session,
            @Param("user") User user,
            @Param("gm") boolean gm,
            @Param("table") LiveAudience table,
            @Param("gmAudience") LiveAudience gmAudience,
            Pageable page);
}
