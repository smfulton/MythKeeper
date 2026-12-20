package com.seanfulton.MythKeeper.campaign.schedule.dto;

import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;

/** One for every member of the campaign, in the order they joined. The answer is null until they give one. */
public record MemberAnswerResponse(String username, String displayName, Attendance answer) {}
