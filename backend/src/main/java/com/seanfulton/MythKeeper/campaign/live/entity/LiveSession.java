package com.seanfulton.MythKeeper.campaign.live.entity;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The table playing together right now; belongs to one session log entry. */
@Entity
@Table(name = "live_session")
@Getter
@Setter
@NoArgsConstructor
public class LiveSession extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    /** The session log entry this live session writes its notes into. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_session_id", nullable = false)
    private GameSession gameSession;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "started_by")
    private User startedBy;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    /** The map the players see; null when none is shown. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "active_map_id")
    private CampaignMap activeMap;

    /** Null while running. */
    private LocalDateTime endedAt;

    @PrePersist
    protected void onCreate() {
        startedAt = LocalDateTime.now();
    }

    public boolean isRunning() {
        return endedAt == null;
    }
}
