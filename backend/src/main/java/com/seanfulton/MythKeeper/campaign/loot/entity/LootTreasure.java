package com.seanfulton.MythKeeper.campaign.loot.entity;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Loot a GM has prepared. Players must not learn that it exists, nor its name. */
@Entity
@Table(name = "loot_treasure")
@Getter
@Setter
@NoArgsConstructor
public class LootTreasure extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 100)
    private String name;
}
