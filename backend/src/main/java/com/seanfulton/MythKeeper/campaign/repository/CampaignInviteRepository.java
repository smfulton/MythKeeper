package com.seanfulton.MythKeeper.campaign.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;

public interface CampaignInviteRepository
        extends JpaRepository<CampaignInvite, Long> {

    Optional<CampaignInvite> findByInviteCode(
            String inviteCode
    );

    boolean existsByInviteCode(
            String inviteCode
    );
}