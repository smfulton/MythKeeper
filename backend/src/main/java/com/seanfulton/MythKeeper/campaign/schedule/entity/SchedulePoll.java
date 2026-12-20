package com.seanfulton.MythKeeper.campaign.schedule.entity;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Asks the members which dates suit them. Picking a date turns it into a ScheduledSession and deletes it. */
@Entity
@Table(name = "schedule_poll")
@Getter
@Setter
@NoArgsConstructor
public class SchedulePoll extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(length = 300)
    private String place;

    @Column(length = 2000)
    private String notes;
}
