package com.seanfulton.MythKeeper.campaign.loot.entity;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A kind of money this campaign counts, named by its GMs. */
@Entity
@Table(name = "loot_currency")
@Getter
@Setter
@NoArgsConstructor
public class LootCurrency extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 30)
    private String name;
}
