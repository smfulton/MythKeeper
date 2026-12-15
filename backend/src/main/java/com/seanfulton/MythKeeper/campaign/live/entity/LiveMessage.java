package com.seanfulton.MythKeeper.campaign.live.entity;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "live_message")
@Getter
@Setter
@NoArgsConstructor
public class LiveMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "live_session_id", nullable = false)
    private LiveSession liveSession;

    /** Null for system messages, or if the author's account was deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LiveMessageKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LiveAudience audience;

    /** The chat line or note; for a roll, its label (e.g. "Perception"), may be null. */
    @Column(columnDefinition = "TEXT")
    private String text;

    @Column(length = 100)
    private String rollExpression;

    private Integer rollTotal;

    @Column(columnDefinition = "TEXT")
    private String rollBreakdown;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
