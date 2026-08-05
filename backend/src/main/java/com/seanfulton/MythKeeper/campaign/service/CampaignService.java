package com.seanfulton.MythKeeper.campaign.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.seanfulton.MythKeeper.campaign.dto.CampaignResponse;
import com.seanfulton.MythKeeper.campaign.dto.CreateCampaignRequest;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;


@Service
@RequiredArgsConstructor
public class CampaignService {


    private final CampaignRepository campaignRepository;



    public CampaignResponse createCampaign(
            CreateCampaignRequest request,
            User owner
    ) {

        Campaign campaign =
                new Campaign();


        campaign.setName(
                request.getName()
        );

        campaign.setDescription(
                request.getDescription()
        );

        campaign.setSystem(
                request.getSystem()
        );

        campaign.setOwner(
                owner
        );


        Campaign savedCampaign =
                campaignRepository.save(campaign);


        return mapToResponse(savedCampaign);

    }

    public List<CampaignResponse> getCampaignsForUser(
            User user
    ) {

        return campaignRepository
                .findByOwner(user)
                .stream()
                .map(this::mapToResponse)
                .toList();

    }

        public CampaignResponse getCampaignForUser(
                Long id,
                User user
        ) {

        Campaign campaign =
                campaignRepository
                        .findById(id)
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Campaign not found"
                                )
                        );


        if (!campaign.getOwner().getId()
                .equals(user.getId())) {

                throw new RuntimeException(
                        "Unauthorized"
                );

        }


        return mapToResponse(campaign);
        }

    private CampaignResponse mapToResponse(
            Campaign campaign
    ) {

        return CampaignResponse.builder()
                .id(campaign.getId())
                .name(campaign.getName())
                .description(campaign.getDescription())
                .system(campaign.getSystem())
                .createdAt(campaign.getCreatedAt())
                .build();

    }

}