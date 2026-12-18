package com.seanfulton.MythKeeper.campaign.quest.entity;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A quest or plot thread the party can take on. */
@Entity
@Table(name = "quest")
@Getter
@Setter
@NoArgsConstructor
public class Quest extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestStatus status = QuestStatus.ACTIVE;

    @Column(length = 255)
    private String reward;

    /** What the players know (subject to visibility). */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** Secrets for the OWNER and DMs only, whatever the visibility. */
    @Column(name = "gm_notes", columnDefinition = "TEXT")
    private String gmNotes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibility visibility = Visibility.PUBLIC;

    /** The NPC who gave the quest; null if none or deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "giver_npc_id")
    private Npc giver;

    /** Where the quest leads; null if none or deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private Location location;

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
