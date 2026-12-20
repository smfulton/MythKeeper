package com.seanfulton.MythKeeper.campaign.schedule.dto;

import java.util.List;

/** The sessions that aren't over yet, soonest first, and the open polls. The same for every member. */
public record ScheduleResponse(List<ScheduledSessionResponse> sessions, List<SchedulePollResponse> polls) {}
