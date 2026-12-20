package com.seanfulton.MythKeeper.campaign.loot.entity;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An item, or several of the same. In the party's stash when nobody carries it and it isn't in a treasure. */
@Entity
@Table(name = "loot_item")
@Getter
@Setter
@NoArgsConstructor
public class LootItem extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    /** Who carries it; null for the stash or a treasure. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    private PlayerCharacter character;

    /** The treasure it is prepared in; then only GMs may know of it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "treasure_id")
    private LootTreasure treasure;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private long quantity;

    @Column(length = 1000)
    private String notes;

    /** For GMs only, also once the party has it. */
    @Column(name = "gm_notes", length = 1000)
    private String gmNotes;
}
