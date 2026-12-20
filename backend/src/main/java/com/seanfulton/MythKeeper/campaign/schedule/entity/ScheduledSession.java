package com.seanfulton.MythKeeper.campaign.schedule.entity;

import java.time.Duration;
import java.time.Instant;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A game session that is planned. The log of played ones is GameSession. */
@Entity
@Table(name = "scheduled_session")
@Getter
@Setter
@NoArgsConstructor
public class ScheduledSession extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    /** An address or a link. */
    @Column(length = 300)
    private String place;

    @Column(length = 2000)
    private String notes;

    /** Goes up with every change: a calendar replaces the event it has when this is higher. */
    @Column(nullable = false)
    private int revision;

    /** When to remind the members; null once that is done, or if there is no time left for it. */
    @Column(name = "remind_at")
    private Instant remindAt;

    public int durationMinutes() {
        return (int) Duration.between(startsAt, endsAt).toMinutes();
    }
}
