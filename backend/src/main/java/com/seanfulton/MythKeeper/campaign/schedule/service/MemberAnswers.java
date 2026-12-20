package com.seanfulton.MythKeeper.campaign.schedule.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.schedule.dto.MemberAnswerResponse;
import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;
import com.seanfulton.MythKeeper.user.entity.User;

/** Every member's answer to each thing that was asked (a session, or a date of a poll), also the missing ones. */
class MemberAnswers {

    private final List<CampaignMember> members;

    private final Map<Long, Map<Long, Attendance>> byAskedAndUser = new HashMap<>();

    <T> MemberAnswers(
            List<CampaignMember> members,
            List<T> answers,
            Function<T, Long> asked,
            Function<T, User> user,
            Function<T, Attendance> answer
    ) {
        this.members = members;
        answers.forEach(one -> byAskedAndUser
                .computeIfAbsent(asked.apply(one), id -> new HashMap<>())
                .put(user.apply(one).getId(), answer.apply(one)));
    }

    List<MemberAnswerResponse> to(Long asked) {
        Map<Long, Attendance> answers = byAskedAndUser.getOrDefault(asked, Map.of());
        return members.stream()
                .map(CampaignMember::getUser)
                .map(user -> new MemberAnswerResponse(user.getUsername(), user.getDisplayName(), answers.get(user.getId())))
                .toList();
    }
}
