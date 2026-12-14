package com.seanfulton.MythKeeper.campaign.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.dto.CampaignMemberResponse;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignMemberService {

    private final CampaignMemberRepository campaignMemberRepository;

    private final CampaignService campaignService;

    public List<CampaignMemberResponse> getMembers(Long campaignId, User user) {

        // Throws 404 / 403 if the campaign is missing or the user isn't a member.
        CampaignService.CampaignAccess access = campaignService.getAccess(campaignId, user);

        return campaignMemberRepository
                .findByCampaignOrderByJoinedAtAsc(access.campaign())
                .stream()
                .map(member -> CampaignMemberResponse.builder()
                        .username(member.getUser().getUsername())
                        .displayName(member.getUser().getDisplayName())
                        .role(member.getRole())
                        .joinedAt(member.getJoinedAt())
                        .build())
                .toList();
    }
}
