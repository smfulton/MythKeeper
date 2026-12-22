package com.seanfulton.MythKeeper.campaign.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

@Entity
@NoArgsConstructor
@Table(name = "campaign")
@Getter
@Setter
public class Campaign extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 100)
    private String system;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    /** How many characters one player may have here. GMs can go over it by assigning. */
    @Column(name = "max_characters_per_player", nullable = false)
    private int maxCharactersPerPlayer = 1;

    /** How characters advance: with experience points, or by milestones (levels only). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Advancement advancement = Advancement.MILESTONES;

    /** Anything but ACTIVE makes it read-only. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private CampaignStatus status = CampaignStatus.ACTIVE;

    /** When it was last completed, archived or opened again; null if never. */
    @Column(name = "status_changed_at")
    private java.time.Instant statusChangedAt;

    /** While true, players can neither claim nor release characters. */
    @Column(name = "claims_locked", nullable = false)
    private boolean claimsLocked;

    /** When true, a claim waits until a GM approves it. */
    @Column(name = "claims_need_approval", nullable = false)
    private boolean claimsNeedApproval;

    @Column(name = "players_create_characters", nullable = false)
    private boolean playersCreateCharacters = true;

    /** Off for systems without an initiative order. */
    @Column(name = "initiative_enabled", nullable = false)
    private boolean initiativeEnabled = true;

    /** Players may draw on the map they see. */
    @Column(name = "players_draw", nullable = false)
    private boolean playersDraw = true;

    /** The ready-made one to look around in (see SampleCampaignService). A copy of it is a normal campaign. */
    @Column(nullable = false)
    private boolean sample;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}