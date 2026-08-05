package com.seanfulton.MythKeeper.campaign.service;

import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CampaignService {

    private final CampaignRepository campaignRepository;
    private final CampaignMemberRepository campaignMemberRepository;

    public CampaignResponse createCampaign(
            CreateCampaignRequest request,
            User owner
    ) {
        Campaign campaign = new Campaign();

        campaign.setName(request.getName());
        campaign.setDescription(request.getDescription());
        campaign.setSystem(request.getSystem());
        campaign.setOwner(owner);

        Campaign savedCampaign = campaignRepository.save(campaign);

        return CampaignResponse.builder()
                .id(savedCampaign.getId())
                .name(savedCampaign.getName())
                .description(savedCampaign.getDescription())
                .system(savedCampaign.getSystem())
                .createdAt(savedCampaign.getCreatedAt())
                .build();
    }
}