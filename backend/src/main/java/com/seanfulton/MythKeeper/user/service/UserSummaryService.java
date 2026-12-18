package com.seanfulton.MythKeeper.user.service;

import java.util.List;
import java.util.Set;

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
                .build();
    }
}
