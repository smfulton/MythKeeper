package com.seanfulton.MythKeeper.campaign.entity;

import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "campaign_invite")
@Getter
@Setter
@NoArgsConstructor
public class CampaignInvite extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "campaign_id",
            nullable = false
    )
    private Campaign campaign;

    @Column(
            name = "invite_code",
            nullable = false,
            unique = true,
            length = 32
    )
    private String inviteCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CampaignRole role = CampaignRole.PLAYER;

    /** Named to whoever opens the link; null for older invites and once the account is deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}