package com.seanfulton.MythKeeper.campaign.schedule.dto;

import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;

/** A null answer takes the vote back. */
public record PollVoteRequest(Attendance answer) {}
