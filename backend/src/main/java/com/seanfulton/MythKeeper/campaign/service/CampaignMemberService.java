package com.seanfulton.MythKeeper.campaign.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.campaign.dto.CampaignMemberResponse;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;


@Service
@RequiredArgsConstructor
public class CampaignMemberService {


    private final CampaignMemberRepository campaignMemberRepository;

    private final CampaignRepository campaignRepository;



    public List<CampaignMemberResponse> getMembers(
            Long campaignId,
            User user
    ) {

        Campaign campaign =
            campaignRepository
                .findById(campaignId)
                .orElseThrow(
                    () -> new CampaignNotFoundException(
                        campaignId
                    )
                );

        if (
            !campaignMemberRepository
                .existsByCampaignAndUser(
                    campaign,
                    user
                )
        ) {
            throw new ForbiddenException(
                "Not a campaign member"
            );
        }

        return campaignMemberRepository
                .findByCampaign(campaign)
                .stream()
                .map(member ->
                        CampaignMemberResponse.builder()
                                .username(
                                        member.getUser()
                                                .getUsername()
                                )
                                .displayName(
                                        member.getUser()
                                                .getDisplayName()
                                )
                                .role(
                                        member.getRole()
                                )
                                .joinedAt(
                                        member.getJoinedAt()
                                )
                                .build()
                )
                .toList();

    }

}