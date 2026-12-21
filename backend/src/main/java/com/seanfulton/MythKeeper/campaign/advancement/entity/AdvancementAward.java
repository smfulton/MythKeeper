package com.seanfulton.MythKeeper.campaign.advancement.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** XP or levels a GM gave to some characters, with why. Every member reads them. */
@Entity
@Table(name = "advancement_award")
@Getter
@Setter
@NoArgsConstructor
public class AdvancementAward extends PublicEntity {

    public enum Kind { XP, LEVEL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private Kind kind;

    @Column(length = 500)
    private String reason;

    /** The GM's name as it was then. */
    @Column(name = "awarded_by", nullable = false, length = 100)
    private String awardedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "award", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("characterName ASC, id ASC")
    private List<AdvancementShare> shares = new ArrayList<>();
}
