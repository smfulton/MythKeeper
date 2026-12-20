package com.seanfulton.MythKeeper.campaign.handout.entity;

import java.time.Instant;

import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** A player who was shown a handout. The database removes it when they leave the campaign. */
@Entity
@Table(name = "handout_reader")
@Getter
@NoArgsConstructor
public class HandoutReader {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handout_id", nullable = false)
    private Handout handout;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", referencedColumnName = "campaign_id", nullable = false)
    @JoinColumn(name = "user_id", referencedColumnName = "user_id", nullable = false)
    private CampaignMember member;

    @Column(nullable = false)
    private Instant shownAt;

    public HandoutReader(Handout handout, CampaignMember member, Instant shownAt) {
        this.handout = handout;
        this.member = member;
        this.shownAt = shownAt;
    }
}
