package com.seanfulton.MythKeeper.campaign.schedule.entity;

import java.time.Instant;

import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One date of a poll. Its time never changes, so a vote always belongs to the date the voter saw. */
@Entity
@Table(name = "schedule_poll_option")
@Getter
@Setter
@NoArgsConstructor
public class SchedulePollOption extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "poll_id", nullable = false)
    private SchedulePoll poll;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;
}
