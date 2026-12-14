package com.seanfulton.MythKeeper.campaign.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.user.entity.User;

public interface CampaignMemberRepository
        extends JpaRepository<CampaignMember, CampaignMemberId> {

    List<CampaignMember> findByCampaign(
            Campaign campaign
    );

    boolean existsByCampaignAndUser(
            Campaign campaign,
            User user
    );

    Optional<CampaignMember> findByCampaignAndUser(
            Campaign campaign,
            User user
    );
}