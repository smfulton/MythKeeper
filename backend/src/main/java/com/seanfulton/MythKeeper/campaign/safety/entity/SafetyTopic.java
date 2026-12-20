package com.seanfulton.MythKeeper.campaign.safety.entity;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A line or a veil. Who added it, and when, is not stored: players are promised that nobody can find out.
 */
@Entity
@Table(name = "safety_topic")
@Getter
@Setter
@NoArgsConstructor
public class SafetyTopic extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SafetyKind kind;

    @Column(nullable = false, length = 200)
    private String text;
}
