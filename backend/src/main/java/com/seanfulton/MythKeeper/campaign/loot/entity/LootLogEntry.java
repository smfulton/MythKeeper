package com.seanfulton.MythKeeper.campaign.loot.entity;

import java.time.Instant;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One line of what happened to the loot. Every member reads it, so it never mentions a treasure. */
@Entity
@Table(name = "loot_log")
@Getter
@Setter
@NoArgsConstructor
public class LootLogEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 1000)
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
