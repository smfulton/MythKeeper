package com.seanfulton.MythKeeper.campaign.advancement.entity;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What one character got of an award. The character is null once deleted; its name stays. */
@Entity
@Table(name = "advancement_share")
@Getter
@Setter
@NoArgsConstructor
public class AdvancementShare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "award_id", nullable = false)
    private AdvancementAward award;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    private PlayerCharacter character;

    @Column(name = "character_name", nullable = false, length = 100)
    private String characterName;

    @Column(nullable = false)
    private long amount;
}
