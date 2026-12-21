package com.seanfulton.MythKeeper.user.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.campaign.quest.repository.QuestRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.schedule.entity.Attendance;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSessionAnswer;
import com.seanfulton.MythKeeper.campaign.schedule.repository.SchedulePollRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionAnswerRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionRepository;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.user.dto.UserSummaryResponse;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/** Dashboard counts for the signed-in user, across every campaign they belong to. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserSummaryService {

    /** Roles that see GM_ONLY content; everyone else sees PUBLIC only. */
    private static final Set<CampaignRole> GM_ROLES = Set.of(CampaignRole.OWNER, CampaignRole.DM);

    private final CampaignMemberRepository memberRepository;

    private final PlayerCharacterRepository characterRepository;

    private final GameSessionRepository sessionRepository;

    private final QuestRepository questRepository;

    private final ScheduledSessionRepository scheduledSessionRepository;

    private final ScheduledSessionAnswerRepository answerRepository;

    private final SchedulePollRepository pollRepository;

    private final Clock clock;

    public UserSummaryResponse getSummary(User user) {
        List<Campaign> campaigns = memberRepository.findMembershipsForUser(user).stream()
                .map(CampaignMember::getCampaign)
                .toList();

        long characters = campaigns.isEmpty() ? 0 : characterRepository.countByOwnerAndCampaignIn(user, campaigns);

        return UserSummaryResponse.builder()
                .campaigns(campaigns.size())
                .characters(characters)
                .sessions(sessionRepository.countVisibleToUser(user, Visibility.PUBLIC, GM_ROLES))
                .activeQuests(questRepository.countVisibleToUserByStatus(
                        user, QuestStatus.ACTIVE, Visibility.PUBLIC, GM_ROLES))
                .charactersToPick(characterRepository.findCampaignsToPickIn(user).stream()
                        .map(campaign -> new UserSummaryResponse.CharacterPick(campaign.getPublicId(), campaign.getName()))
                        .toList())
                .nextSessions(nextSessions(active(campaigns), user))
                .pollsToAnswer(pollsToAnswer(active(campaigns), user))
                .build();
    }

    /** Completed and archived campaigns plan nothing. */
    private static List<Campaign> active(List<Campaign> campaigns) {
        return campaigns.stream().filter(campaign -> !campaign.getStatus().isReadOnly()).toList();
    }

    private List<UserSummaryResponse.NextSession> nextSessions(List<Campaign> campaigns, User user) {
        List<ScheduledSession> sessions = campaigns.isEmpty() ? List.of()
                : scheduledSessionRepository.findTop5ByCampaignInAndEndsAtAfterOrderByStartsAtAscIdAsc(campaigns, clock.instant());
        if (sessions.isEmpty()) {
            return List.of();
        }
        Map<Long, Attendance> mine = answerRepository.findBySessionInAndUser(sessions, user).stream()
                .collect(Collectors.toMap(answer -> answer.getSession().getId(), ScheduledSessionAnswer::getAnswer));
        return sessions.stream()
                .map(session -> new UserSummaryResponse.NextSession(
                        session.getPublicId(),
                        session.getCampaign().getPublicId(),
                        session.getCampaign().getName(),
                        session.getTitle(),
                        session.getStartsAt(),
                        session.durationMinutes(),
                        mine.get(session.getId())))
                .toList();
    }

    private List<UserSummaryResponse.PollToAnswer> pollsToAnswer(List<Campaign> campaigns, User user) {
        if (campaigns.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        return pollRepository.findToAnswer(campaigns, user, now).stream()
                .map(poll -> new UserSummaryResponse.PollToAnswer(
                        poll.getPublicId(), poll.getCampaign().getPublicId(), poll.getCampaign().getName(), poll.getTitle()))
                .toList();
    }
}
