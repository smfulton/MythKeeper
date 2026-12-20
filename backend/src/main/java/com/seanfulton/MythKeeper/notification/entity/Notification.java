package com.seanfulton.MythKeeper.notification.entity;

import java.time.Instant;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Points at what it is about and holds no text: see NotificationReader. The things it points at are plain
 * ids, so that deleting one needs nothing from here (the database deletes the notification with it).
 */
@Entity
@Table(name = "notification")
@Getter
@Setter
@NoArgsConstructor
public class Notification extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    /** Whose it is. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationKind kind;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant readAt;

    private Long scheduledSessionId;

    @Column(length = 150)
    private String cancelledTitle;

    private Instant cancelledStartsAt;

    private Long schedulePollId;

    private Long handoutId;

    private Long liveMessageId;

    private Long mapId;

    private Long tokenId;

    private Long memberId;

    /** Set while an email about it is still to be sent. */
    private Instant emailDueAt;

    private Instant emailedAt;

    @Column(nullable = false)
    private int emailAttempts;
}
