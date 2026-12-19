package com.seanfulton.MythKeeper.campaign.map.entity;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.location.entity.Location;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import org.hibernate.annotations.DynamicUpdate;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A map image for the tabletop. The picture itself is in storage under {@link #storageKey}. */
// Only changed columns are written, so renaming a map or setting its grid can't undo a turn or a
// token number that changed at the same moment.
@DynamicUpdate
@Entity
@Table(name = "campaign_map")
@Getter
@Setter
@NoArgsConstructor
public class CampaignMap extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 200, unique = true)
    private String storageKey;

    @Column(nullable = false, length = 30)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private Location location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    /** The next token numbers to hand out (P, N, E); reset when the map is cleared. */
    @Column(nullable = false)
    private int nextPcNumber = 1;

    @Column(nullable = false)
    private int nextNpcNumber = 1;

    @Column(nullable = false)
    private int nextEnemyNumber = 1;

    /** The round of the combat on this map; 0 when there is none. */
    @Column(nullable = false)
    private int combatRound;

    /** Whose turn it is. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "turn_token_id")
    private MapToken turnToken;

    /** The square grid, in pixels of the picture (see MapGrid); null when there is none. */
    private Double gridCell;

    @Column(name = "grid_offset_x", nullable = false)
    private double gridOffsetX;

    @Column(name = "grid_offset_y", nullable = false)
    private double gridOffsetY;

    @Column(nullable = false)
    private boolean gridVisible = true;

    @Column(nullable = false)
    private boolean gridSnap = true;

    @Column(nullable = false)
    private double gridDistance = 5;

    @Column(nullable = false, length = 10)
    private String gridUnit = "ft";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GridDiagonals gridDiagonals = GridDiagonals.EQUAL;

    /** Fog of war: players see only what is revealed. Off until a GM turns it on. */
    @Column(nullable = false)
    private boolean fogEnabled;

    /** The revealed cells (see FogMask); null when nothing is. */
    private byte[] fogRevealed;

    /** Grows with every change of the fog. */
    @Column(nullable = false)
    private long fogVersion;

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
