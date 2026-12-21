package com.seanfulton.MythKeeper.campaign.sessionzero;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What the table agrees on before play. Keyed by its campaign; made when a GM first writes it. */
@Entity
@Table(name = "session_zero")
@Getter
@Setter
@NoArgsConstructor
public class SessionZero {

    @Id
    @Column(name = "campaign_id")
    private Long campaignId;

    private String tone;

    private String houseRules;

    private String expectations;

    @Column(nullable = false)
    private int version = 1;

    @Column(nullable = false)
    private Instant updatedAt;

    /** The display name of who last changed it. */
    private String updatedBy;
}
