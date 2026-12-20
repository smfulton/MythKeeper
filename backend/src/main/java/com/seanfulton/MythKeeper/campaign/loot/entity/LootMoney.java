package com.seanfulton.MythKeeper.campaign.loot.entity;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** How much of one currency one holder has: a character, a treasure, or (neither) the party's stash. */
@Entity
@Table(name = "loot_money")
@Getter
@Setter
@NoArgsConstructor
public class LootMoney {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_id", nullable = false)
    private LootCurrency currency;

    /** Who carries it; null for the stash or a treasure. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    private PlayerCharacter character;

    /** The treasure it is prepared in; then only GMs may know of it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "treasure_id")
    private LootTreasure treasure;

    @Column(nullable = false)
    private long amount;
}
