package com.seanfulton.MythKeeper.campaign.npc.entity;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A non-player character the GM tracks in a campaign. */
@Entity
@Table(name = "npc")
@Getter
@Setter
@NoArgsConstructor
public class Npc extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 100)
    private String name;

    /** What they are to the party, e.g. "Innkeeper of the Stonehill Inn". */
    @Column(length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NpcStatus status = NpcStatus.ALIVE;

    /** New tokens of this NPC start with it. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private CreatureSize creatureSize = CreatureSize.MEDIUM;

    /** Shown on its tokens; null for the plain circle. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    private TokenImage image;

    /** Where the NPC can usually be found; null if unknown or the location was deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private Location location;

    /** What the players know (subject to visibility). */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** Secrets for the OWNER and DMs only, whatever the visibility. */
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
