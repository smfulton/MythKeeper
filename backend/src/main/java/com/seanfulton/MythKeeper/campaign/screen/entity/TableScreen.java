package com.seanfulton.MythKeeper.campaign.screen.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A campaign's table screen and what the GMs have it show. There is none while it is switched off. */
@Entity
@Table(name = "table_screen")
@Getter
@Setter
@NoArgsConstructor
public class TableScreen {

    /**
     * Starts the name of a campaign's screens as a reader of live events: see {@link #readerOf}. Longer than a
     * username can be (100), since those may hold any character: nobody can sign up as a screen and listen in.
     */
    public static final String READER = "screen" + ":".repeat(100);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    /** Whoever has it may watch. Only GMs are told it. */
    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false)
    private boolean showInitiative = true;

    @Column(nullable = false)
    private boolean showDice = true;

    /** The map glides to whose turn it is. */
    @Column(nullable = false)
    private boolean followTurn = true;

    /** The campaign's name covers everything. */
    @Column(nullable = false)
    private boolean curtain;

    /** Shown over the map; null for none. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handout_id")
    private Handout handout;

    /** Its QR code covers everything, for people in the room who want to join; null for none. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invite_id")
    private CampaignInvite invite;

    /** Stands where a player's username would. */
    public static String readerOf(Campaign campaign) {
        return READER + campaign.getPublicId();
    }

    public static boolean isReader(String name) {
        return name.startsWith(READER);
    }
}
