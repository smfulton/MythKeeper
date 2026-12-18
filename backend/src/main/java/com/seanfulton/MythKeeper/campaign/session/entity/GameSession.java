package com.seanfulton.MythKeeper.campaign.session.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One played session in a campaign's log. Named GameSession to avoid clashing with HTTP sessions. */
@Entity
@Table(name = "game_session")
@Getter
@Setter
@NoArgsConstructor
public class GameSession extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(name = "session_number", nullable = false)
    private Integer sessionNumber;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "played_on")
    private LocalDate playedOn;

    /** Recap every member can read (subject to visibility). */
    @Column(columnDefinition = "TEXT")
    private String summary;

    /** Private notes for the OWNER and DMs only, whatever the visibility. */
    @Column(name = "gm_notes", columnDefinition = "TEXT")
    private String gmNotes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibility visibility = Visibility.PUBLIC;

    /** Null if the author's account was deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
